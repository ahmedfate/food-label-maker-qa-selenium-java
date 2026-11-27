package com.ahmedreda.flm.reporting;

import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import org.openqa.selenium.*;
import org.openqa.selenium.support.events.EventFiringDecorator;
import org.openqa.selenium.support.events.WebDriverListener;
import java.lang.reflect.Method;
import org.testng.Reporter;
import org.testng.ITestResult;

/** Action trace and eligible visual evidence. Credential entry, cookies, DOM and network bodies are not captured. */
public final class RunArtifacts {
    private static final ThreadLocal<RunArtifacts> ACTIVE = new ThreadLocal<>();
    private boolean paused;
    private WebDriver rawBrowser;
    private long lastFrameNanos;
    private final boolean recordingEnabled = !"false".equalsIgnoreCase(new com.ahmedreda.flm.config.TestConfig().env("FLM_FAILURE_GIF"));
    private final String test;
    private final List<String> events = new ArrayList<>();
    public record Attachment(String title, String path, String kind) {}
    private final List<Attachment> attachments = new ArrayList<>();
    private final FailureGif gif = new FailureGif();
    private final String runId = UUID.randomUUID().toString();
    public static final class Step {
        public final String name;
        public final Instant started = Instant.now();
        public String status = "RUNNING";
        public long durationMs;
        Step(String name) { this.name = name; }
        void end(String result) { status = result; durationMs = java.time.Duration.between(started, Instant.now()).toMillis(); }
    }
    private final List<Step> steps = new ArrayList<>();
    private Step current;
    private boolean authenticated;
    private String environment = "{}";
    public RunArtifacts(String test) {
        this.test = test;
        ACTIVE.set(this);
        ITestResult result = Reporter.getCurrentTestResult();
        if (result != null) { result.setAttribute("flm.steps", steps); result.setAttribute("flm.attachments", attachments); }
    }
    public void markAuthenticated() { authenticated = true; }
    /** Capture actual browser states after Selenium commands, on the same thread as WebDriver. */
    public static WebDriver observe(WebDriver raw) {
        RunArtifacts active = ACTIVE.get();
        if (active == null || !active.recordingEnabled) return raw;
        active.rawBrowser = raw; active.gif.start(raw);
        return new EventFiringDecorator<WebDriver>(new WebDriverListener() {
            @Override public void afterAnyCall(Object target, Method method, Object[] args, Object result) {
                if (active.paused || method.getName().equals("quit") || method.getName().equals("close")) return;
                long now = System.nanoTime();
                if (now - active.lastFrameNanos < 800_000_000L) return;
                active.lastFrameNanos = now;
                active.captureFrame(active.current == null ? "Open Chrome" : BusinessSteps.describe(active.current.name).title());
            }
        }).decorate(raw);
    }
    /** Stop screenshots BEFORE entering the email/password; resume only after successful sign-in. */
    public static void pauseCredentialCapture() { if (ACTIVE.get() != null) ACTIVE.get().paused = true; }
    public static void resumeAfterLogin() { if (ACTIVE.get() != null) ACTIVE.get().paused = false; }
    /** Call only after login AND recipe preflight; never record the credential form. */
    public void startVisualEvidence(WebDriver driver) {
        if (!authenticated || !recordingEnabled) return;
        if (rawBrowser == null) gif.start(driver);
        captureFrame("Open the validated test recipe");
    }
    private void captureFrame(String label) {
        if (paused || !recordingEnabled) return;
        try { gif.capture(label); }
        catch (IOException | WebDriverException e) {
            // Evidence is best effort: never replace a business assertion with a recording error.
            System.out.println("[EVIDENCE] Step snapshot unavailable");
        }
    }
    public void describeBrowser(WebDriver driver) {
        Capabilities capabilities = ((HasCapabilities)driver).getCapabilities();
        String name = capabilities.getBrowserName().replaceAll("[^a-zA-Z0-9._ -]", "");
        String version = capabilities.getBrowserVersion().replaceAll("[^a-zA-Z0-9._ -]", "");
        String platform = capabilities.getPlatformName().toString().replaceAll("[^a-zA-Z0-9._ -]", "");
        environment = "{\"browser\":\"" + name + "\",\"version\":\"" + version + "\",\"platform\":\"" + platform + "\"}";
    }
    public void step(String fixedName) {
        if (current != null) captureFrame(BusinessSteps.describe(current.name).title());
        completeStep();
        current = new Step(fixedName); steps.add(current);
        if (fixedName.contains("failed")) current.end("FAIL");
        else if (fixedName.endsWith("unavailable")) current.end("INFO");
        events.add("{\"at\":\"" + Instant.now() + "\",\"step\":\"" + fixedName + "\"}");
        System.out.println("[STEP] " + BusinessSteps.describe(fixedName).title());
    }
    private void completeStep() {
        if (current != null && current.status.equals("RUNNING")) current.end("PASS");
    }
    public void failStep() {
        if (current != null && current.status.equals("RUNNING")) current.end("FAIL");
    }
    public void recordFailure(Throwable error) {
        failStep();
        String safe = SafeFailure.describe(error);
        ITestResult result = Reporter.getCurrentTestResult();
        if (result != null) result.setAttribute("flm.failure", safe);
        events.add("{\"at\":\"" + Instant.now() + "\",\"failure\":\"" + safe + "\"}");
        System.out.println("[FAILURE] " + safe);
    }
    public void screenshotOnFailure(WebDriver driver, String fixedSuffix, boolean publicEmptyForm) {
        if (driver == null || (!authenticated && !publicEmptyForm)) return;
        try {
            Path dir = Path.of("target", "flm-report", "screenshots"); Files.createDirectories(dir);
            String name = test + "-" + runId + "-" + fixedSuffix + ".png";
            Files.write(dir.resolve(name), ((TakesScreenshot)driver).getScreenshotAs(OutputType.BYTES));
            attachments.add(new Attachment("Failure screenshot: " + fixedSuffix, "screenshots/" + name, "png"));
        } catch (WebDriverException | IOException e) { System.out.println("[EVIDENCE] Failure screenshot unavailable"); }
        // Save before cleanup so that the final frame shows the problem, not an empty recipe.
        captureFrame("FAILURE: " + fixedSuffix);
        try {
            Path dir = Path.of("target", "flm-report", "gifs"); Files.createDirectories(dir);
            String name = test + "-" + runId + "-" + fixedSuffix + ".gif";
            if (gif.write(dir.resolve(name))) attachments.add(new Attachment("Failure replay: " + fixedSuffix, "gifs/" + name, "gif"));
        } catch (IOException e) { System.out.println("[EVIDENCE] Failure GIF unavailable"); }
    }
    public void finish() {
        completeStep();
        // Keep the actual run replay on success too, so a user can inspect what happened without forcing a failure.
        if (recordingEnabled && attachments.stream().noneMatch(a -> a.kind().equals("gif"))) {
            try {
                Path dir = Path.of("target", "flm-report", "gifs"); Files.createDirectories(dir);
                String name = test + "-" + runId + "-browser-run.gif";
                if (gif.write(dir.resolve(name))) attachments.add(new Attachment("Browser recording: actual test run", "gifs/" + name, "gif"));
            } catch (IOException e) { System.out.println("[EVIDENCE] Browser recording unavailable"); }
        }
        gif.clear();
        ACTIVE.remove();
        try {
            Path dir = Path.of("target", "flm-report", "traces"); Files.createDirectories(dir);
            Files.writeString(dir.resolve(test + ".json"), "{\"kind\":\"sanitized-action-trace\",\"test\":\"" + test + "\",\"environment\":" + environment + ",\"events\":[" + String.join(",", events) + "]}\n");
        } catch (IOException e) { throw new AssertionError("ACTION_TRACE_WRITE_FAILED"); }
    }
}
