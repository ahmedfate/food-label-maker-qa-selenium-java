package com.ahmedreda.flm.support;

import com.ahmedreda.flm.config.TestConfig;
import com.ahmedreda.flm.reporting.RunArtifacts;
import java.io.File;
import java.time.Duration;
import java.util.logging.Level;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.PageLoadStrategy;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeDriverService;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.logging.LogType;
import org.openqa.selenium.logging.LoggingPreferences;

/** Creates one isolated Chrome session per test. No saved personal browser profile is imported. */
public final class BrowserFactory {
    /** Utility class: create a browser through the static create method. */
    private BrowserFactory() {}

    /** Start Chrome with the supplied settings and connect it to this test recorder. */
    public static WebDriver create(TestConfig config, RunArtifacts artifacts) {
        ChromeOptions options = new ChromeOptions();
        if (config.headless()) {
            options.addArguments("--headless=new");
        }
        options.addArguments("--window-size=1440,1000");
        // Only filtered diagnostics are saved; raw browser/network logs are never written.
        LoggingPreferences logs = new LoggingPreferences();
        logs.enable(LogType.BROWSER, Level.ALL);
        logs.enable(LogType.PERFORMANCE, Level.ALL);
        options.setCapability("goog:loggingPrefs", logs);
        // Wait for DOM readiness, then let the Pages wait for their actual controls.
        // Unrelated slow images/analytics must not fail an otherwise usable sign-in form.
        options.setPageLoadStrategy(PageLoadStrategy.EAGER);

        // Optional paths help controlled local/CI environments; otherwise Selenium Manager resolves ChromeDriver.
        if (!config.env("FLM_CHROME_BINARY").isBlank()) {
            options.setBinary(config.env("FLM_CHROME_BINARY"));
        }
        ChromeDriverService.Builder service = new ChromeDriverService.Builder().withSilent(true);
        if (!config.env("FLM_DRIVER_PATH").isBlank()) {
            service.usingDriverExecutable(new File(config.env("FLM_DRIVER_PATH")));
        }

        WebDriver browser = new ChromeDriver(service.build(), options);
        browser.manage().timeouts().implicitlyWait(Duration.ZERO);
        browser.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(45));
        // Explicit wiring: this browser sends screenshots to this test's report/recorder.
        return artifacts.observe(browser);
    }
}
