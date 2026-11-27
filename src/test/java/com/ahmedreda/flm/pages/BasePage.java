package com.ahmedreda.flm.pages;

import com.ahmedreda.flm.config.TestConfig;
import java.time.Duration;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/** Common browser actions. Each Page Object describes its own controls and business rules. */
public abstract class BasePage {
    protected final WebDriver driver;
    protected final TestConfig config;
    protected final WebDriverWait wait;

    protected BasePage(WebDriver driver, TestConfig config) {
        this.driver = driver;
        this.config = config;
        wait = new WebDriverWait(driver, config.timeout());
        // Poll a condition instead of sleeping a fixed number of seconds.
        wait.pollingEvery(Duration.ofMillis(200));
        // Vue can replace a row while saving. Re-find it on the next wait poll.
        wait.ignoring(StaleElementReferenceException.class);
    }

    protected WebElement waitForVisible(By locator) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    protected void clickWhenReady(By locator) {
        wait.until(ExpectedConditions.elementToBeClickable(locator)).click();
    }

    /** Check all matches: the page can keep hidden copies of a control in the DOM. */
    protected boolean isVisible(By locator) {
        try {
            for (WebElement element : driver.findElements(locator)) {
                if (element.isDisplayed()) {
                    return true;
                }
            }
            return false;
        } catch (StaleElementReferenceException changedPage) {
            return false;
        }
    }

    /** Select the old value, type its replacement, then leave the field to trigger the page update. */
    protected void replaceText(WebElement field, String value) {
        field.click();
        // One Selenium command keeps the recorder from pausing between selection and replacement.
        // Leaving the number field temporarily empty can trigger a recalculation back to zero.
        field.sendKeys(Keys.chord(Keys.CONTROL, "a"), value, Keys.TAB);
    }

    /** Our fixed fixture labels contain no quotes; reject unsupported text instead of building broken XPath. */
    protected static String xpathText(String text) {
        if (text.contains("'") || text.contains("\"")) {
            throw new AssertionError("UNSUPPORTED_FIXTURE_TEXT");
        }
        return "'" + text + "'";
    }

    protected static By buttonWithText(String text) {
        return By.xpath("//button[normalize-space(.)=" + xpathText(text) + "]");
    }
}
