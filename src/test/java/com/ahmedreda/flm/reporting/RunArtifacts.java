package com.ahmedreda.flm.reporting;

import com.ahmedreda.flm.config.TestConfig;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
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

        Step(String name) {
            this.name = name;
        }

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
    private final ITestResult testResult = Reporter.getCurrentTestResult();
    private final boolean recordingEnabled = !"false".equalsIgnoreCase(new TestConfig().env("FLM_FAILURE_GIF"));

    private Step currentStep;
    private WebDriver rawBrowser;
    private boolean capturePaused;
    private boolean authenticated;
    private long lastFrameNanos;
    private String environment = "{}";

    public RunArtifacts(String testName) {
        this.testName = testName;
        if (testResult != null) {
            testResult.setAttribute("flm.steps", steps);
            testResult.setAttribute("flm.attachments", attachments);
        }
    }

    /** Wrap the driver with screenshot notifications; use the ORIGINAL driver for screenshots to avoid recursion. */
    public WebDriver observe(WebDriver browser) {
        if (!recordingEnabled) {
            return browser;
        }
        rawBrowser = browser;
        gif.start(browser);
        WebDriverListener listener = new WebDriverListener() {
            @Override
            public void afterAnyCall(Object target, Method method, Object[] args, Object result) {
                captureAfterBrowserAction(method.getName());
            }
        };
        return new EventFiringDecorator<WebDriver>(listener).decorate(browser);
    }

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

    public void pauseCredentialCapture() {
        capturePaused = true;
    }

    public void resumeAfterLogin() {
        capturePaused = false;
    }

    public void markAuthenticated() {
        authenticated = true;
    }

    /** Add a recipe-ready frame after successful login and inventory preflight. */
    public void startVisualEvidence(WebDriver browser) {
        if (!authenticated || !recordingEnabled) {
            return;
        }
        if (rawBrowser == null) {
            gif.start(browser);
        }
        captureFrame("Open the validated test recipe");
    }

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

    public void describeBrowser(WebDriver browser) {
        Capabilities capabilities = ((HasCapabilities) browser).getCapabilities();
        String name = safeEnvironmentText(capabilities.getBrowserName());
        String version = safeEnvironmentText(capabilities.getBrowserVersion());
        String platform = safeEnvironmentText(capabilities.getPlatformName().toString());
        environment = "{\"browser\":\"" + name + "\",\"version\":\"" + version + "\",\"platform\":\"" + platform + "\"}";
    }

    private String safeEnvironmentText(String value) {
        return value.replaceAll("[^a-zA-Z0-9._ -]", "");
    }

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

    private void completeCurrentStep() {
        if (currentStep != null && currentStep.status.equals("RUNNING")) {
            currentStep.end("PASS");
        }
    }

    public void failStep() {
        if (currentStep != null && currentStep.status.equals("RUNNING")) {
            currentStep.end("FAIL");
        }
    }

    public void recordFailure(Throwable error) {
        failStep();
        String safeDetails = SafeFailure.describe(error);
        if (testResult != null) {
            testResult.setAttribute("flm.failure", safeDetails);
        }
        events.add("{\"at\":\"" + Instant.now() + "\",\"failure\":\"" + safeDetails + "\"}");
        System.out.println("[FAILURE] " + safeDetails);
    }

    /** Called before cleanup. A populated login form is never eligible for a screenshot. */
    public void screenshotOnFailure(WebDriver browser, String label, boolean emptyPublicForm) {
        if (browser == null || (!authenticated && !emptyPublicForm)) {
            return;
        }
        saveScreenshot(browser, label);
        captureFrame("FAILURE: " + label);
        saveGif(label, "Failure replay: " + label);
    }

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

    private String artifactFilename(String label, String extension) {
        // A unique run ID prevents a new report from linking to an older failure's image.
        return testName + "-" + runId + "-" + label + "." + extension;
    }

    private boolean hasGifAttachment() {
        for (Attachment attachment : attachments) {
            if (attachment.kind().equals("gif")) {
                return true;
            }
        }
        return false;
    }

    /** Finish reporting after browser teardown; GIF encoding only needs frames already held in memory. */
    public void finish() {
        completeCurrentStep();
        if (!hasGifAttachment()) {
            saveGif("browser-run", "Browser recording: actual test run");
        }
        gif.clear();
        writeActionTimeline();
    }

    private void writeActionTimeline() {
        try {
            Path folder = REPORT_FOLDER.resolve("traces");
            Files.createDirectories(folder);
            String json = "{\"kind\":\"sanitized-action-trace\",\"test\":\"" + testName
                + "\",\"environment\":" + environment + ",\"events\":[" + String.join(",", events) + "]}\n";
            Files.writeString(folder.resolve(testName + ".json"), json);
        } catch (IOException unavailableFile) {
            throw new AssertionError("ACTION_TRACE_WRITE_FAILED");
        }
    }
}
