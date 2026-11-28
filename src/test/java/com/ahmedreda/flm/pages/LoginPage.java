package com.ahmedreda.flm.pages;

import com.ahmedreda.flm.config.TestConfig;
import com.ahmedreda.flm.reporting.RunArtifacts;
import com.ahmedreda.flm.reporting.SafeFailure;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.Assert;

/** Sign-in form only. Recipe actions belong in RecipePage. */
public final class LoginPage extends BasePage {
    // Email input identified by its placeholder.
    private final By emailInput = By.cssSelector("input[placeholder='Enter Your Email']");
    // Password input identified by its placeholder.
    private final By passwordInput = By.cssSelector("input[placeholder='Enter Your Password']");

    // Match Sign In regardless of letter case; never select the unrelated Subscribe button.
    private final By signInButton = By.xpath(
        "//button[translate(normalize-space(.),'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz')='sign in']");

    private final RunArtifacts artifacts;

    /** Use the current browser, settings and report recorder. */
    public LoginPage(WebDriver driver, TestConfig config, RunArtifacts artifacts) {
        super(driver, config);
        this.artifacts = artifacts;
    }

    /** Open the sign-in page and wait for the email and password fields. */
    public void open() {
        driver.get(TestConfig.ORIGIN + "/sign-in");
        waitForVisible(emailInput);
        waitForVisible(passwordInput);
    }

    /** A public smoke check: inspect controls without entering credentials. */
    public void assertPublicControls() {
        Assert.assertEquals(waitForVisible(passwordInput).getAttribute("type"), "password", "PASSWORD_INPUT_TYPE");
        Assert.assertTrue(waitForVisible(signInButton).isEnabled(), "SIGN_IN_CONTROL_DISABLED");
    }

    /** Requires open(): sign in with the configured account and wait for the recipe list. */
    public void login() {
        try {
            // Pause capture before typing; keep it paused if sign-in fails.
            artifacts.pauseCredentialCapture();
            waitForVisible(emailInput).sendKeys(config.env("FLM_EMAIL"));
            waitForVisible(passwordInput).sendKeys(config.env("FLM_PASSWORD"));
            clickWhenReady(signInButton);

            // URL alone can change before a SPA removes the form. Check both before recording again.
            wait.until(ExpectedConditions.urlMatches("https://app\\.foodlabelmaker\\.com/recipes(?:[/?].*)?"));
            wait.until(ExpectedConditions.invisibilityOfElementLocated(passwordInput));
            artifacts.resumeAfterLogin();
        } catch (RuntimeException error) {
            // A sendKeys exception can include its input; keep only the safe exception type/location.
            throw new SafeFailure.SanitizedAssertion(error);
        }
    }
}
