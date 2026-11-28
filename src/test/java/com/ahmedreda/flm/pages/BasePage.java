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

    /** Use the browser and wait settings provided by the test. */
    protected BasePage(WebDriver driver, TestConfig config) {
        this.driver = driver;
        this.config = config;
        wait = new WebDriverWait(driver, config.timeout());
        // Poll a condition instead of sleeping a fixed number of seconds.
        wait.pollingEvery(Duration.ofMillis(200));
        // Vue can replace a row while saving. Re-find it on the next wait poll.
        wait.ignoring(StaleElementReferenceException.class);
    }

    /** Wait for the supplied locator and return its visible element. */
    protected WebElement waitForVisible(By locator) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    /** Wait until the supplied control can be clicked, then click it. */
    protected void clickWhenReady(By locator) {
        wait.until(ExpectedConditions.elementToBeClickable(locator)).click();
    }

    /** Return true if any matching element is visible; ignore hidden copies. */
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

    /** Requires an editable field: replace its value and press Tab to apply the change. */
    protected void replaceText(WebElement field, String value) {
        field.click();
        // Send selection, value and Tab together so the page never recalculates an empty quantity.
        field.sendKeys(Keys.chord(Keys.CONTROL, "a"), value, Keys.TAB);
    }

    /** Wrap a quote-free fixture label for use in an XPath locator. */
    protected static String xpathText(String text) {
        if (text.contains("'") || text.contains("\"")) {
            throw new AssertionError("UNSUPPORTED_FIXTURE_TEXT");
        }
        return "'" + text + "'";
    }

    /** Find a button by its exact visible label. */
    protected static By buttonWithText(String text) {
        return By.xpath("//button[normalize-space(.)=" + xpathText(text) + "]");
    }
}
