package com.ahmedreda.flm.reporting;

import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import org.openqa.selenium.*;
import org.openqa.selenium.remote.RemoteWebDriver;

/** Action-only trace: no credentials, cookies, DOM dumps, network bodies or console logs. */
public final class RunArtifacts {
    private final String test;
    private final List<String> events = new ArrayList<>();
    private boolean authenticated;
    private String environment = "{}";
    public RunArtifacts(String test) { this.test = test; }
    public void markAuthenticated() { authenticated = true; }
    public void describeBrowser(WebDriver driver) {
        Capabilities capabilities = ((RemoteWebDriver)driver).getCapabilities();
        String name = capabilities.getBrowserName().replaceAll("[^a-zA-Z0-9._ -]", "");
        String version = capabilities.getBrowserVersion().replaceAll("[^a-zA-Z0-9._ -]", "");
        String platform = capabilities.getPlatformName().toString().replaceAll("[^a-zA-Z0-9._ -]", "");
        environment = "{\"browser\":\"" + name + "\",\"version\":\"" + version + "\",\"platform\":\"" + platform + "\"}";
    }
    public void step(String fixedName) { events.add("{\"at\":\"" + Instant.now() + "\",\"step\":\"" + fixedName + "\"}"); }
    public void screenshotOnFailure(WebDriver driver, String fixedSuffix, boolean publicEmptyForm) {
        if (driver == null || (!authenticated && !publicEmptyForm)) return;
        try {
            Path dir = Path.of("target", "flm-report", "screenshots"); Files.createDirectories(dir);
            Files.write(dir.resolve(test + "-" + fixedSuffix + ".png"), ((TakesScreenshot)driver).getScreenshotAs(OutputType.BYTES));
        } catch (WebDriverException | IOException e) { step("failure_screenshot_unavailable"); }
    }
    public void finish() {
        try {
            Path dir = Path.of("target", "flm-report", "traces"); Files.createDirectories(dir);
            Files.writeString(dir.resolve(test + ".json"), "{\"kind\":\"sanitized-action-trace\",\"test\":\"" + test + "\",\"environment\":" + environment + ",\"events\":[" + String.join(",", events) + "]}\n");
        } catch (IOException e) { throw new AssertionError("ACTION_TRACE_WRITE_FAILED"); }
    }
}
