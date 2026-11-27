package com.ahmedreda.flm.support;

import com.ahmedreda.flm.config.TestConfig;
import java.io.File;
import java.time.Duration;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeDriverService;
import org.openqa.selenium.chrome.ChromeOptions;

public final class BrowserFactory {
    private BrowserFactory() {}
    public static WebDriver create(TestConfig config) {
        ChromeOptions options = new ChromeOptions();
        if (config.headless()) options.addArguments("--headless=new");
        options.addArguments("--window-size=1440,1000");
        if (!config.env("FLM_CHROME_BINARY").isBlank()) options.setBinary(config.env("FLM_CHROME_BINARY"));
        ChromeDriverService.Builder service = new ChromeDriverService.Builder().withSilent(true);
        if (!config.env("FLM_DRIVER_PATH").isBlank()) service.usingDriverExecutable(new File(config.env("FLM_DRIVER_PATH")));
        WebDriver driver = new ChromeDriver(service.build(), options);
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(45));
        return com.ahmedreda.flm.reporting.RunArtifacts.observe(driver);
    }
}
