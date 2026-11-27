package com.ahmedreda.flm.pages;

import com.ahmedreda.flm.config.TestConfig;
import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.Assert;

public final class LoginPage extends BasePage {
    private final By email = By.cssSelector("input[placeholder='Enter Your Email']");
    private final By password = By.cssSelector("input[placeholder='Enter Your Password']");
    private final By signIn = By.xpath("//button[translate(normalize-space(.),'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz')='sign in']");
    public LoginPage(WebDriver driver, TestConfig config) { super(driver, config); }
    public void open() { driver.get(TestConfig.ORIGIN + "/sign-in"); visible(email); visible(password); }
    public void assertPublicControls() {
        Assert.assertEquals(visible(password).getAttribute("type"), "password", "PASSWORD_INPUT_TYPE");
        Assert.assertTrue(visible(signIn).isEnabled(), "SIGN_IN_CONTROL_DISABLED");
    }
    public void login() {
        try {
            open();
            // The recording shows the empty sign-in form, then pauses throughout credential entry/submission.
            com.ahmedreda.flm.reporting.RunArtifacts.pauseCredentialCapture();
            visible(email).sendKeys(config.env("FLM_EMAIL")); visible(password).sendKeys(config.env("FLM_PASSWORD"));
            click(signIn);
            wait.until(ExpectedConditions.urlMatches("https://app\\.foodlabelmaker\\.com/recipes(?:[/?].*)?"));
            wait.until(ExpectedConditions.invisibilityOfElementLocated(password));
            com.ahmedreda.flm.reporting.RunArtifacts.resumeAfterLogin();
        } catch (RuntimeException e) {
            // Never attach the raw WebDriver exception: it may contain sendKeys input.
            throw new AssertionError("AUTHENTICATION_FAILED_NO_LOGIN_ARTIFACTS_CAPTURED");
        }
    }
}
