package com.ahmedreda.flm.reporting;

import com.ahmedreda.flm.config.TestConfig;
import java.lang.reflect.Proxy;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.json.Json;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.Test;

/** Offline checks for report correctness and privacy; this suite never logs into the live site. */
public final class FrameworkChecks {
    /** A failed login must fail its phase while later, unexecuted phases stay NOT RUN. */
    @Test
    public void failedLoginDoesNotPassUnexecutedPhases() {
        List<RunArtifacts.Step> steps = List.of(step("start_fresh_browser", "PASS"), step("open_sign_in_page", "PASS"),
            step("login_credentials_from_environment_no_login_capture", "FAIL"));
        List<BusinessPhases.Result> phases = BusinessPhases.summarize(steps);
        Assert.assertEquals(phases.size(), 6);
        Assert.assertEquals(phases.get(0).status(), "FAIL");
        for (int index = 1; index < phases.size(); index++) Assert.assertEquals(phases.get(index).status(), "NOT RUN");
    }

    /** An interrupted ingredient phase is incomplete, and successful cleanup remains a separate result. */
    @Test
    public void partialWorkAndCleanupAreReportedHonestly() {
        List<RunArtifacts.Step> steps = List.of(step("select_ingredient_1", "PASS"), step("save_ingredient_1", "PASS"),
            step("verify_ingredient_1", "PASS"), step("assert_no_demo_popup_at_1", "FAIL"),
            step("finally_remove_only_suite_ingredients_and_verify_empty_reload", "PASS"), step("cleanup_verified", "PASS"));
        List<BusinessPhases.Result> phases = BusinessPhases.summarize(steps);
        Assert.assertEquals(phases.get(2).status(), "INCOMPLETE");
        Assert.assertEquals(phases.get(3).status(), "FAIL");
        Assert.assertEquals(phases.get(4).status(), "NOT RUN");
        Assert.assertEquals(phases.get(5).status(), "PASS");
    }

    /** Response status is useful; credentials in URL parameters, headers and bodies must never be saved. */
    @Test
    public void diagnosticNetworkMetadataExcludesPrivateData() {
        String secret = "SYNTHETIC_PRIVATE_VALUE";
        BrowserTrace trace = new BrowserTrace();
        Map<String, Object> response = Map.of("url", "https://app.foodlabelmaker.com/api/recipes/123?password=" + secret,
            "status", 503, "headers", Map.of("Authorization", secret, "Set-Cookie", secret), "body", secret);
        trace.acceptPerformance(new Json().toJson(Map.of("message", Map.of("method", "Network.responseReceived",
            "params", Map.of("type", "Fetch", "response", response)))), "verify_ingredient_1");
        trace.acceptPerformance(new Json().toJson(Map.of("message", Map.of("method", "Network.responseReceived",
            "params", Map.of("type", "Fetch", "response", Map.of("url", "https://app.foodlabelmaker.com/auth/token", "status", 200))))), "login");
        trace.acceptPerformance(secret, "malformed");
        String saved = trace.toJson();
        Assert.assertFalse(saved.contains(secret));
        Assert.assertFalse(saved.contains("Authorization"));
        Assert.assertFalse(saved.contains("Set-Cookie"));
        Assert.assertFalse(saved.contains("/auth/token"));
        // Compare parsed JSON because the serializer escapes forward slashes.
        Assert.assertEquals(BrowserTrace.safeRoute("https://elsewhere.invalid/private"), "omitted");
        Assert.assertEquals(BrowserTrace.safeRoute("https:/invalid"), "omitted");
        Assert.assertEquals(BrowserTrace.safeRoute("https://app.foodlabelmaker.com/recipes/review@example.invalid"), "/recipes/:parameter");
        Map<?, ?> data = new Json().toType(saved, Json.MAP_TYPE);
        List<?> responses = (List<?>) data.get("networkResponses");
        Assert.assertEquals(responses.size(), 1);
        Assert.assertEquals(((Map<?, ?>) responses.get(0)).get("route"), "/api/recipes/:parameter");
        Assert.assertFalse(data.toString().contains(secret));
    }

    /** Pausing credential capture must also suppress action diagnostics, DOM snapshots and screenshots. */
    @Test
    public void credentialCaptureSuppressesEvidence() throws ReflectiveOperationException {
        AtomicInteger imageOrDomCalls = new AtomicInteger();
        WebDriver fake = (WebDriver) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[] {WebDriver.class, JavascriptExecutor.class, TakesScreenshot.class}, (proxy, method, args) -> {
                if (method.getName().equals("getScreenshotAs") || method.getName().equals("executeScript")) imageOrDomCalls.incrementAndGet();
                if (method.getName().equals("toString")) return "SyntheticDriver";
                if (method.getName().equals("hashCode")) return System.identityHashCode(proxy);
                if (method.getName().equals("equals")) return proxy == args[0];
                return null;
            });
        PrintStream original = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(output));
            RunArtifacts artifacts = new RunArtifacts("frameworkPrivacyCheck");
            WebDriver observed = artifacts.observe(fake);
            artifacts.pauseCredentialCapture();
            artifacts.step("login_credentials_from_environment_no_login_capture");
            observed.get("https://app.foodlabelmaker.com/sign-in?private=SYNTHETIC_PRIVATE_VALUE");
            artifacts.recordFailure(new IllegalStateException("SYNTHETIC_PRIVATE_VALUE"));
            artifacts.step("authenticated_journey_failed");
            var field = RunArtifacts.class.getDeclaredField("trace");
            field.setAccessible(true);
            String saved = ((BrowserTrace) field.get(artifacts)).toJson();
            Assert.assertFalse(saved.contains("SYNTHETIC_PRIVATE_VALUE"));
            Assert.assertEquals(imageOrDomCalls.get(), 0);
            Map<?, ?> data = new Json().toType(saved, Json.MAP_TYPE);
            Assert.assertTrue(((List<?>) data.get("actions")).isEmpty());
            Assert.assertTrue(((List<?>) data.get("pageStates")).isEmpty());
        } finally {
            System.setOut(original);
        }
        Assert.assertFalse(output.toString(java.nio.charset.StandardCharsets.UTF_8).contains("SYNTHETIC_PRIVATE_VALUE"));
    }

    /** A raw Selenium error can contain typed input; only a safe summary may reach the report. */
    @Test
    public void safeFailuresDropMessagesAndCauses() {
        Throwable error = new IllegalStateException("SYNTHETIC_PRIVATE_VALUE", new RuntimeException("SYNTHETIC_PRIVATE_VALUE"));
        SafeFailure.SanitizedAssertion safe = new SafeFailure.SanitizedAssertion(error);
        Assert.assertFalse(safe.getMessage().contains("SYNTHETIC_PRIVATE_VALUE"));
        Assert.assertNull(safe.getCause());
    }

    /** Old credential files must not enable login when the process environment has no account values. */
    @Test
    public void oldCredentialBundlesAreNotLoaded() throws Exception {
        Path folder = Files.createTempDirectory("flm-environment-check-");
        Files.createDirectories(folder.resolve(".flm-private"));
        Files.writeString(folder.resolve(".flm-private/settings.enc"), "SYNTHETIC_PRIVATE_VALUE");
        Files.writeString(folder.resolve(".flm-private/settings.key"), "SYNTHETIC_PRIVATE_VALUE");
        Files.writeString(folder.resolve("flm.local.properties"), "FLM_EMAIL=review@example.invalid");
        String javaExecutable = Path.of(System.getProperty("java.home"), "bin", System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java").toString();
        ProcessBuilder child = new ProcessBuilder(javaExecutable, "-cp", System.getProperty("java.class.path"), FrameworkChecks.class.getName(), "environment-probe");
        child.directory(folder.toFile());
        child.environment().keySet().removeIf(name -> name.toUpperCase().startsWith("FLM_") || name.equals("CI"));
        child.redirectErrorStream(true);
        Process process = child.start();
        boolean ended = process.waitFor(20, java.util.concurrent.TimeUnit.SECONDS);
        if (!ended) process.destroyForcibly();
        Assert.assertTrue(ended, "ENVIRONMENT_PROBE_TIMEOUT");
        String output = new String(process.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        Assert.assertEquals(process.exitValue(), 0, "ENVIRONMENT_PROBE_FAILED");
        Assert.assertTrue(output.contains("ENVIRONMENT_ONLY_PASS"));
        Assert.assertFalse(output.contains("SYNTHETIC_PRIVATE_VALUE"));
        // Delete only the exact temporary files created by this check.
        Files.delete(folder.resolve(".flm-private/settings.enc"));
        Files.delete(folder.resolve(".flm-private/settings.key"));
        Files.delete(folder.resolve(".flm-private"));
        Files.delete(folder.resolve("flm.local.properties"));
        Files.delete(folder);
    }

    /** Child-process entry point for the environment-only configuration check. */
    public static void main(String[] args) {
        TestConfig config = new TestConfig();
        if (!config.env("FLM_EMAIL").isEmpty() || !config.env("FLM_PASSWORD").isEmpty()) throw new AssertionError("UNEXPECTED_FILE_CREDENTIALS");
        try {
            config.requireAuthenticatedRun();
            throw new AssertionError("EXPECTED_UNCONFIGURED_SKIP");
        } catch (SkipException expected) {
            System.out.println("ENVIRONMENT_ONLY_PASS");
        }
    }

    /** Build one completed action for a phase-summary check. */
    private static RunArtifacts.Step step(String name, String status) {
        RunArtifacts.Step step = new RunArtifacts.Step(name);
        step.end(status);
        return step;
    }
}
