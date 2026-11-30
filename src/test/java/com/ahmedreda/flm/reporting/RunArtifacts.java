package com.ahmedreda.flm.reporting;

import com.ahmedreda.flm.config.TestConfig;
import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.openqa.selenium.json.Json;
import java.util.UUID;
import org.openqa.selenium.Capabilities;
import org.openqa.selenium.HasCapabilities;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.support.events.EventFiringDecorator;
import org.openqa.selenium.support.events.WebDriverListener;
import org.testng.ITestResult;
import org.testng.Reporter;

/**
 * Evidence for ONE test: business steps, safe errors, PNGs and browser GIFs.
 * The test passes this object to BrowserFactory/LoginPage explicitly; there is no global recorder.
 * HtmlReport reads the lists attached to the TestNG result after the test finishes.
 */
public final class RunArtifacts {
    private static final Path REPORT_FOLDER = Path.of("target", "flm-report");
    private static final long FRAME_INTERVAL_NANOS = 800_000_000L;

    public record Attachment(String title, String path, String kind) {}

    /** A step ends when the next starts, or is marked failed by the test's catch block. */
    public static final class Step {
        public final String name;
        public final Instant started = Instant.now();
        public String status = "RUNNING";
        public long durationMs;

        /** Start timing this report step. */
        Step(String name) {
            this.name = name;
        }

        /** Store the final step status and elapsed time. */
        void end(String result) {
            status = result;
            durationMs = Duration.between(started, Instant.now()).toMillis();
        }
    }

    private final String testName;
    private final String runId = UUID.randomUUID().toString();
    private final List<String> events = new ArrayList<>();
    private final List<Step> steps = new ArrayList<>();
    private final List<Attachment> attachments = new ArrayList<>();
    private final FailureGif gif = new FailureGif();
    private final BrowserTrace trace = new BrowserTrace();
    private final ITestResult testResult = Reporter.getCurrentTestResult();
    private final boolean recordingEnabled = !"false".equalsIgnoreCase(new TestConfig().env("FLM_FAILURE_GIF"));

    private Step currentStep;
    private WebDriver rawBrowser;
    private boolean capturePaused;
    private boolean authenticated;
    private long lastFrameNanos;
    private String environment = "{}";

    /** Create one step list and evidence list for this TestNG result. */
    public RunArtifacts(String testName) {
        this.testName = testName;
        if (testResult != null) {
            testResult.setAttribute("flm.steps", steps);
            testResult.setAttribute("flm.attachments", attachments);
        }
    }

    /** Connect this browser to screenshot capture while keeping the original driver for images. */
    public WebDriver observe(WebDriver browser) {
        rawBrowser = browser;
        if (recordingEnabled) gif.start(browser);
        WebDriverListener listener = new WebDriverListener() {
            /** Time actions without reading their arguments. */
            @Override
            public void beforeAnyCall(Object target, Method method, Object[] args) {
                if (!capturePaused) trace.beforeAction(method.getName());
            }

            /** Record safe action metadata and sample a browser frame. */
            @Override
            public void afterAnyCall(Object target, Method method, Object[] args, Object result) {
                if (!capturePaused) trace.afterAction(method.getName(), stepName(), true);
                captureAfterBrowserAction(method.getName());
            }

            /** Keep only the action name and outcome when a browser command fails. */
            @Override
            public void onError(Object target, Method method, Object[] args, InvocationTargetException error) {
                if (!capturePaused) trace.afterAction(method.getName(), stepName(), false);
            }
        };
        return new EventFiringDecorator<WebDriver>(listener).decorate(browser);
    }

    /** Sample browser actions without reading their arguments or capturing credential entry. */
    private void captureAfterBrowserAction(String methodName) {
        // Never inspect command arguments: sendKeys can contain secrets.
        if (capturePaused || methodName.equals("quit") || methodName.equals("close")) {
            return;
        }
        long now = System.nanoTime();
        if (now - lastFrameNanos < FRAME_INTERVAL_NANOS) {
            return;
        }
        lastFrameNanos = now;
        String caption = "Open Chrome";
        if (currentStep != null) {
            caption = BusinessSteps.describe(currentStep.name).title();
        }
        captureFrame(caption);
    }

    /** Pause all image capture before entering account credentials. */
    public void pauseCredentialCapture() {
        capturePaused = true;
    }

    /** Resume capture after the sign-in form has disappeared. */
    public void resumeAfterLogin() {
        capturePaused = false;
    }

    /** Allow authenticated-page evidence after login has succeeded. */
    public void markAuthenticated() {
        trace.discardAuthenticationLogs(rawBrowser);
        authenticated = true;
    }

    /** A stable report key identifies the current action without account data. */
    private String stepName() {
        return currentStep == null ? "browser_start" : currentStep.name;
    }

    /** Capture diagnostics only after login or during the empty public-form test. */
    private void captureDiagnostics() {
        if (!capturePaused && (authenticated || testName.equals("shouldShowSignInForm"))) {
            trace.capture(rawBrowser, stepName());
        }
    }

    /** Capture the validated recipe after login and the ingredient inventory check. */
    public void startVisualEvidence(WebDriver browser) {
        if (!authenticated || !recordingEnabled) {
            return;
        }
        if (rawBrowser == null) {
            gif.start(browser);
        }
        captureFrame("Open the validated test recipe");
    }

    /** Capture a safe frame when recording is enabled; missing evidence must not fail a check. */
    private void captureFrame(String caption) {
        if (capturePaused || !recordingEnabled) {
            return;
        }
        try {
            gif.capture(caption);
        } catch (IOException | WebDriverException unavailableImage) {
            // Missing evidence must not replace the business check's result.
            System.out.println("[EVIDENCE] Browser snapshot unavailable");
        }
    }

    /** Record the browser name, version and platform without account details. */
    public void describeBrowser(WebDriver browser) {
        Capabilities capabilities = ((HasCapabilities) browser).getCapabilities();
        String name = safeEnvironmentText(capabilities.getBrowserName());
        String version = safeEnvironmentText(capabilities.getBrowserVersion());
        String platform = safeEnvironmentText(capabilities.getPlatformName().toString());
        environment = "{\"browser\":\"" + name + "\",\"version\":\"" + version + "\",\"platform\":\"" + platform + "\"}";
    }

    /** Keep only safe characters in browser metadata. */
    private String safeEnvironmentText(String value) {
        return value.replaceAll("[^a-zA-Z0-9._ -]", "");
    }

    /** Finish the previous action and start a named row in the console, report and timeline. */
    public void step(String name) {
        if (currentStep != null) {
            captureFrame(BusinessSteps.describe(currentStep.name).title());
        }
        completeCurrentStep();
        currentStep = new Step(name);
        steps.add(currentStep);
        if (name.contains("failed")) {
            currentStep.end("FAIL");
        } else if (name.endsWith("unavailable")) {
            currentStep.end("INFO");
        }
        events.add("{\"at\":\"" + Instant.now() + "\",\"step\":\"" + name + "\"}");
        System.out.println("[STEP] " + BusinessSteps.describe(name).title());
    }

    /** Mark a still-running step as passed when its actions finish. */
    private void completeCurrentStep() {
        if (currentStep != null && currentStep.status.equals("RUNNING")) {
            if (!currentStep.name.equals("close_browser")) captureDiagnostics();
            currentStep.end("PASS");
        }
    }

    /** Mark the current action as failed before starting failure handling. */
    public void failStep() {
        if (currentStep != null && currentStep.status.equals("RUNNING")) {
            currentStep.end("FAIL");
        }
    }

    /** Fail the current step and store a safe error summary. */
    public void recordFailure(Throwable error) {
        failStep();
        String safeDetails = SafeFailure.describe(error);
        if (testResult != null) {
            testResult.setAttribute("flm.failure", safeDetails);
        }
        events.add("{\"at\":\"" + Instant.now() + "\",\"failure\":\"" + safeDetails + "\"}");
        System.out.println("[FAILURE] " + safeDetails);
    }

    /** Save failure evidence before cleanup; never capture a filled sign-in form. */
    public void screenshotOnFailure(WebDriver browser, String label, boolean emptyPublicForm) {
        if (browser != null && (authenticated || emptyPublicForm)) {
            captureDiagnostics();
            saveScreenshot(browser, label);
            captureFrame("FAILURE: " + label);
            saveGif(label, "Failure replay: " + label);
        }
        // Preserve this state before cleanup changes the recipe, even if images are unavailable.
        writeTraceFile(artifactFilename(label, "json"), "Diagnostic trace before cleanup");
    }

    /** Save the current browser image and link it to this test result. */
    private void saveScreenshot(WebDriver browser, String label) {
        try {
            Path folder = REPORT_FOLDER.resolve("screenshots");
            Files.createDirectories(folder);
            String filename = artifactFilename(label, "png");
            byte[] image = ((TakesScreenshot) browser).getScreenshotAs(OutputType.BYTES);
            Files.write(folder.resolve(filename), image);
            attachments.add(new Attachment("Failure screenshot: " + label, "screenshots/" + filename, "png"));
        } catch (IOException | WebDriverException unavailableImage) {
            System.out.println("[EVIDENCE] Failure screenshot unavailable");
        }
    }

    /** Write the captured frames and add their replay link to the report. */
    private void saveGif(String label, String title) {
        if (!recordingEnabled) {
            return;
        }
        try {
            Path folder = REPORT_FOLDER.resolve("gifs");
            Files.createDirectories(folder);
            String filename = artifactFilename(label, "gif");
            if (gif.write(folder.resolve(filename))) {
                attachments.add(new Attachment(title, "gifs/" + filename, "gif"));
            }
        } catch (IOException unavailableGif) {
            System.out.println("[EVIDENCE] Browser recording unavailable");
        }
    }

    /** Build a unique evidence filename for this test run. */
    private String artifactFilename(String label, String extension) {
        // A unique run ID prevents a new report from linking to an older failure's image.
        return testName + "-" + runId + "-" + label + "." + extension;
    }

    /** Check whether a replay has already been attached to this result. */
    private boolean hasGifAttachment() {
        for (Attachment attachment : attachments) {
            if (attachment.kind().equals("gif")) {
                return true;
            }
        }
        return false;
    }

    /** Finish the last step, save the replay and timeline, then release captured frames. */
    public void finish() {
        completeCurrentStep();
        if (!hasGifAttachment()) {
            saveGif("browser-run", "Browser recording: actual test run");
        }
        gif.clear();
        writeActionTimeline();
    }

    /** Serialize step results and filtered browser evidence; never include command arguments. */
    private String traceJson() {
        List<Map<String, Object>> results = new ArrayList<>();
        for (Step step : steps) {
            results.add(Map.of("key", step.name, "status", step.status, "durationMs", step.durationMs));
        }
        return "{\"kind\":\"selenium-diagnostic-trace\",\"test\":\"" + testName
            + "\",\"environment\":" + environment + ",\"events\":[" + String.join(",", events)
            + "],\"steps\":" + new Json().toJson(results) + ",\"diagnostics\":" + trace.toJson() + "}\n";
    }

    /** Save a separate failure trace before cleanup can change the page. */
    private void writeTraceFile(String filename, String title) {
        try {
            Path folder = REPORT_FOLDER.resolve("traces");
            Files.createDirectories(folder);
            Files.writeString(folder.resolve(filename), traceJson());
            attachments.add(new Attachment(title, "traces/" + filename, "trace"));
        } catch (IOException error) {
            throw new AssertionError("ACTION_TRACE_WRITE_FAILED");
        }
    }

    /** Write step events and safe browser metadata as JSON. */
    private void writeActionTimeline() {
        try {
            Path folder = REPORT_FOLDER.resolve("traces");
            Files.createDirectories(folder);
            Files.writeString(folder.resolve(testName + ".json"), traceJson());
            attachments.add(new Attachment("Selenium diagnostic trace (JSON)", "traces/" + testName + ".json", "trace"));
        } catch (IOException unavailableFile) {
            throw new AssertionError("ACTION_TRACE_WRITE_FAILED");
        }
    }
}
