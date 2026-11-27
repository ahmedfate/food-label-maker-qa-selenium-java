package com.ahmedreda.flm.pages;

import com.ahmedreda.flm.config.TestConfig;
import java.time.Duration;
import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

public abstract class BasePage {
    protected final WebDriver driver;
    protected final TestConfig config;
    protected final WebDriverWait wait;
    protected BasePage(WebDriver driver, TestConfig config) {
        this.driver = driver; this.config = config;
        this.wait = new WebDriverWait(driver, config.timeout());
        this.wait.pollingEvery(Duration.ofMillis(200));
        this.wait.ignoring(StaleElementReferenceException.class);
    }
    protected WebElement visible(By by) { return wait.until(ExpectedConditions.visibilityOfElementLocated(by)); }
    protected void click(By by) { wait.until(ExpectedConditions.elementToBeClickable(by)).click(); }
    protected boolean shown(By by) {
        try { return driver.findElements(by).stream().anyMatch(WebElement::isDisplayed); }
        catch (StaleElementReferenceException e) { return false; }
    }
    protected void fill(WebElement element, String value) {
        element.click(); element.sendKeys(Keys.chord(Keys.CONTROL, "a")); element.sendKeys(value); element.sendKeys(Keys.TAB);
    }
    protected static String literal(String text) {
        if (text.contains("'") || text.contains("\"")) throw new AssertionError("UNSUPPORTED_FIXTURE_TEXT");
        return "'" + text + "'";
    }
    protected static By button(String text) { return By.xpath("//button[normalize-space(.)=" + literal(text) + "]"); }
}
