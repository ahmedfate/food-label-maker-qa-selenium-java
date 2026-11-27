package com.ahmedreda.flm.pages;

import com.ahmedreda.flm.config.TestConfig;
import com.ahmedreda.flm.model.Ingredient;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import org.openqa.selenium.*;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;

/** The live desktop table layout, observed on the owned FLM Reuse recipe. */
public final class RecipePage extends BasePage {
    private final By table = By.cssSelector("main table");
    private final By save = button("Save");
    private final By popup = By.cssSelector("[role='dialog'][aria-label='Subscription modal']");
    private final By continueDemo = button("Continue Demo Recipe");
    private boolean thirdPopupObserved;

    public RecipePage(WebDriver driver, TestConfig config) { super(driver, config); }
    private By row(Ingredient item) { return By.xpath("//tr[.//a[@href='/ingredients/" + item.id() + "/edit']]"); }
    private By quantity(Ingredient item) { return By.xpath("//tr[.//a[@href='/ingredients/" + item.id() + "/edit']]//input[starts-with(@id,'amount-input-')]"); }
    public void open() {
        driver.get(config.recipeUrl()); visible(table);
        visible(By.xpath("//input[@placeholder='Add Ingredient']"));
        wait.until(d -> d.findElement(By.tagName("main")).getText().contains(config.recipeName()));
        Assert.assertFalse(driver.findElement(By.tagName("main")).getText().contains("[DEMO]"), "SAMPLE_RECIPE_REFUSED");
    }
    public void reload() { driver.navigate().refresh(); visible(table); visible(By.cssSelector("input[placeholder='Add Ingredient']")); wait.until(d -> d.findElement(By.tagName("main")).getText().contains(config.recipeName())); }
    public boolean popupVisible() { return shown(popup); }
    public void closePopup() { click(continueDemo); wait.until(ExpectedConditions.invisibilityOfElementLocated(popup)); }
    public void dismissStartupPopup() { if (popupVisible()) closePopup(); }
    /** Count from zero; leftover ingredients would make the third-ingredient business rule meaningless. */
    public void beginThresholdObservation() { thirdPopupObserved = false; Assert.assertEquals(ingredientCount(), 0, "EMPTY_RECIPE_REQUIRED_BEFORE_THRESHOLD_TEST"); }

    public void assertExactPopup() {
        WebElement modal = visible(popup);
        By headline = By.xpath(".//*[normalize-space(.)=" + literal(TestConfig.POPUP) + "]");
        WebElement text = modal.findElements(headline).stream().filter(WebElement::isDisplayed).findFirst()
            .orElseThrow(() -> new AssertionError("DEMO_POPUP_HEADLINE_MISMATCH"));
        Assert.assertEquals(text.getText().strip(), TestConfig.POPUP, "DEMO_POPUP_HEADLINE_MISMATCH");
        thirdPopupObserved = true;
    }
    public void assertNoPopup() {
        // A bounded negative observation window; this polls the condition, never sleeps blindly.
        try {
            new WebDriverWait(driver, config.negativeWindow()).until(d -> popupVisible());
            throw new AssertionError("DEMO_POPUP_BEFORE_THIRD_INGREDIENT");
        } catch (TimeoutException expectedAbsence) { /* The popup stayed absent throughout the window. */ }
    }
    private List<WebElement> ingredientRows() {
        return driver.findElements(By.cssSelector("main table tbody tr")).stream()
            .filter(r -> r.isDisplayed() && !r.findElements(By.cssSelector("a[href^='/ingredients/'][href$='/edit']")).isEmpty())
            .collect(Collectors.toList());
    }
    public int ingredientCount() { return ingredientRows().size(); }
    /** Reject unknown/duplicate ingredients before any deletion. Ownership is still a user setup prerequisite. */
    public void verifyOwnedFixtureInventory() {
        Set<Long> allowed = Ingredient.FIXTURES.stream().map(Ingredient::id).collect(Collectors.toSet());
        Set<Long> seen = new HashSet<>();
        for (WebElement r : ingredientRows()) {
            String href = r.findElement(By.cssSelector("a[href^='/ingredients/'][href$='/edit']")).getAttribute("href");
            long id = Long.parseLong(href.replaceAll(".*/ingredients/([0-9]+)/edit$", "$1"));
            if (!allowed.contains(id) || !seen.add(id)) throw new AssertionError("UNEXPECTED_OR_DUPLICATE_INGREDIENT_NO_AUTOMATIC_CLEANUP");
        }
    }
    /** The third ingredient can open the prompt during Save; dismiss it without selecting Subscribe. */
    private void saveChanges(boolean allowThirdPopup) {
        wait.until(d -> shown(save) || (allowThirdPopup && popupVisible()));
        if (allowThirdPopup && popupVisible()) { assertExactPopup(); closePopup(); }
        if (shown(save)) {
            try { click(save); }
            catch (ElementClickInterceptedException e) {
                if (!allowThirdPopup || !popupVisible()) throw e;
                assertExactPopup(); closePopup(); click(save);
            }
        }
        wait.until(ExpectedConditions.invisibilityOfElementLocated(save));
    }
    private void handlePopupAtThree() {
        if (popupVisible()) { assertExactPopup(); closePopup(); }
    }
    /** Search the exact food, add it once, save grams, then verify the displayed quantity/unit. */
    public void add(Ingredient item, int expectedCount) {
        WebElement search = driver.findElements(By.cssSelector("input[placeholder='Add Ingredient']")).stream()
            .filter(WebElement::isDisplayed).filter(e -> e.getAttribute("value").isBlank()).findFirst()
            .orElseThrow(() -> new AssertionError("EMPTY_ADD_INGREDIENT_SEARCH_NOT_AVAILABLE"));
        search.sendKeys(item.query());
        By exactResult = By.xpath("//a[@role='button' and normalize-space(.)=" + literal(item.code() + " " + item.name()) + "]");
        // Each ingredient row retains a search dropdown in the DOM. Ignore hidden copies.
        WebElement result = wait.until(d -> {
            List<WebElement> matches = d.findElements(exactResult).stream()
                .filter(WebElement::isDisplayed).filter(WebElement::isEnabled).toList();
            if (matches.size() > 1) throw new AssertionError("AMBIGUOUS_VISIBLE_INGREDIENT_RESULT");
            return matches.isEmpty() ? null : matches.get(0);
        });
        result.click();
        wait.until(d -> ingredientCount() == expectedCount);
        boolean third = expectedCount == 3;
        if (third) handlePopupAtThree();
        try { fill(visible(quantity(item)), item.amount()); }
        catch (ElementClickInterceptedException e) {
            if (!third || !popupVisible()) throw e;
            handlePopupAtThree(); fill(visible(quantity(item)), item.amount());
        }
        saveChanges(third);
        if (third) handlePopupAtThree();
        assertLine(item, item.amount());
    }
    public void assertLine(Ingredient item, String amount) {
        wait.until(d -> {
            try { return new BigDecimal(d.findElement(quantity(item)).getAttribute("value")).compareTo(new BigDecimal(amount)) == 0; }
            catch (NoSuchElementException | NumberFormatException e) { return false; }
        });
        Assert.assertEquals(visible(row(item)).findElement(By.cssSelector(".selected-unit")).getText().strip(), item.unit(), "INGREDIENT_UNIT_MISMATCH");
    }
    public void assertThreeIngredientPopupAndClose() {
        Assert.assertEquals(ingredientCount(), 3, "THREE_INGREDIENT_PRECONDITION");
        if (!thirdPopupObserved) { assertExactPopup(); closePopup(); }
        else if (popupVisible()) { assertExactPopup(); closePopup(); }
        Assert.assertFalse(popupVisible(), "DEMO_POPUP_DID_NOT_CLOSE");
    }
    /** Prove the demo remains editable: almonds 25 -> 26 g, save/reload, and recheck all amounts. */
    public void assertAllowedActionsAfterClosingPopup() {
        Ingredient almonds = Ingredient.FIXTURES.get(2);
        Assert.assertTrue(visible(quantity(almonds)).isEnabled(), "QUANTITY_NOT_EDITABLE_AFTER_DEMO_PROMPT");
        Assert.assertTrue(driver.findElements(By.cssSelector("input[placeholder='Add Ingredient']")).stream()
            .anyMatch(e -> e.isDisplayed() && e.isEnabled() && e.getAttribute("value").isBlank()), "SEARCH_NOT_AVAILABLE_AFTER_DEMO_PROMPT");
        fill(visible(quantity(almonds)), "26");
        saveChanges(true);
        handlePopupAtThree();
        reload(); dismissStartupPopup();
        assertLine(almonds, "26");
        assertLine(Ingredient.FIXTURES.get(0), "100"); assertLine(Ingredient.FIXTURES.get(1), "50");
    }
    /** Remove only recognized fixture rows; never delete the recipe or touch unknown ingredients. */
    public void cleanup() {
        dismissStartupPopup();
        verifyOwnedFixtureInventory();
        List<Ingredient> reverse = new ArrayList<>(Ingredient.FIXTURES);
        Collections.reverse(reverse);
        for (Ingredient item : reverse) {
            if (driver.findElements(row(item)).isEmpty()) continue;
            By menu = By.xpath("//tr[.//a[@href='/ingredients/" + item.id() + "/edit']]//td[contains(@class,'actions-cell')]//div[contains(@class,'dropdown-trigger')]");
            try { click(menu); }
            catch (ElementClickInterceptedException e) { if (!popupVisible()) throw e; closePopup(); click(menu); }
            By delete = By.xpath("//tr[.//a[@href='/ingredients/" + item.id() + "/edit']]//a[contains(@class,'delete-btn')]");
            click(delete);
            wait.until(d -> d.findElements(row(item)).isEmpty());
            saveChanges(true);
            dismissStartupPopup();
        }
        reload(); dismissStartupPopup();
        wait.until(d -> ingredientCount() == 0);
    }
}
