package com.ahmedreda.flm.pages;

import com.ahmedreda.flm.config.TestConfig;
import com.ahmedreda.flm.model.Ingredient;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.openqa.selenium.By;
import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.Keys;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;

/**
 * Controls and checks for the desktop Recipe Builder.
 * Public methods describe business actions. Private helpers handle repeated Selenium details.
 * Update a locator here when the application UI changes; tests should not contain XPath/CSS.
 */
public final class RecipePage extends BasePage {
    // Recipe heading and main page content.
    private final By recipeContent = By.tagName("main");
    // Ingredient table used to check that the recipe is ready.
    private final By ingredientTable = By.cssSelector("main table");
    // Table rows; ingredientRows removes blanks and totals.
    private final By tableRows = By.cssSelector("main table tbody tr");
    // Search field used to add the next food.
    private final By addIngredientInput = By.cssSelector("input[placeholder='Add Ingredient']");

    // Source ingredient link used to identify a food row.
    private final By ingredientLink = By.cssSelector("a[href^='/ingredients/'][href$='/edit']");
    // Unit label displayed inside a food row.
    private final By selectedUnit = By.cssSelector(".selected-unit");

    // Save is visible while recipe edits are pending.
    private final By saveButton = buttonWithText("Save");

    // Subscription dialog shown at the free-demo limit.
    private final By demoPopup = By.cssSelector("[role='dialog'][aria-label='Subscription modal']");
    // Continue editing the demo recipe without subscribing.
    private final By continueDemoButton = buttonWithText("Continue Demo Recipe");

    // The third-food prompt can arrive during quantity editing or Save. Remember a verified occurrence.
    private boolean thirdPopupObserved;

    /** Use the current browser and recipe settings. */
    public RecipePage(WebDriver driver, TestConfig config) {
        super(driver, config);
    }

    /** Build the row path for the supplied food source ID. */
    private String rowXPath(Ingredient food) {
        return "//tr[.//a[@href='/ingredients/" + food.id() + "/edit']]";
    }

    /** Find the recipe row belonging to this food. */
    private By ingredientRow(Ingredient food) {
        return By.xpath(rowXPath(food));
    }

    /** Find the quantity field inside this food row. */
    private By quantityInput(Ingredient food) {
        return By.xpath(rowXPath(food) + "//input[starts-with(@id,'amount-input-')]");
    }

    /** Find the actions menu inside this food row. */
    private By rowMenu(Ingredient food) {
        return By.xpath(rowXPath(food)
            + "//td[contains(@class,'actions-cell')]//div[contains(@class,'dropdown-trigger')]");
    }

    /** Find Delete inside this food row; open its menu before clicking. */
    private By deleteAction(Ingredient food) {
        return By.xpath(rowXPath(food) + "//a[contains(@class,'delete-btn')]");
    }

    /** Find the dropdown result matching this food code and full name. */
    private By exactSearchResult(Ingredient food) {
        String label = food.code() + " " + food.name();
        return By.xpath("//a[@role='button' and normalize-space(.)=" + xpathText(label) + "]");
    }

    /** Open the configured recipe and wait for its name and controls; reject sample recipes. */
    public void open() {
        driver.get(config.recipeUrl());
        waitForRecipe();
        Assert.assertFalse(driver.findElement(recipeContent).getText().contains("[DEMO]"), "SAMPLE_RECIPE_REFUSED");
    }

    /** Reload the current recipe and wait for its controls again. */
    public void reload() {
        driver.navigate().refresh();
        waitForRecipe();
    }

    /** Wait for the ingredient table, search field and configured recipe name. */
    private void waitForRecipe() {
        waitForVisible(ingredientTable);
        waitForVisible(addIngredientInput);
        wait.until(browser -> browser.findElement(recipeContent).getText().contains(config.recipeName()));
    }

    /** Check whether the subscription dialog is visible. */
    public boolean popupVisible() {
        return isVisible(demoPopup);
    }

    /** Requires a visible dialog: choose Continue Demo Recipe and wait for it to close. */
    public void closePopup() {
        clickWhenReady(continueDemoButton);
        wait.until(ExpectedConditions.invisibilityOfElementLocated(demoPopup));
    }

    /** Close a dialog already present before the ingredient-count checks. */
    public void dismissStartupPopup() {
        if (popupVisible()) {
            closePopup();
        }
    }

    /** Require zero ingredients and reset the remembered third-ingredient prompt. */
    public void startDemoLimitCheck() {
        thirdPopupObserved = false;
        Assert.assertEquals(ingredientCount(), 0, "EMPTY_RECIPE_REQUIRED_BEFORE_THRESHOLD_TEST");
    }

    /** Check the visible dialog headline and remember that the expected prompt appeared. */
    public void assertExactPopup() {
        WebElement dialog = waitForVisible(demoPopup);
        By headline = By.xpath(".//*[normalize-space(.)=" + xpathText(TestConfig.POPUP) + "]");
        for (WebElement text : dialog.findElements(headline)) {
            if (text.isDisplayed()) {
                Assert.assertEquals(text.getText().strip(), TestConfig.POPUP, "DEMO_POPUP_HEADLINE_MISMATCH");
                thirdPopupObserved = true;
                return;
            }
        }
        throw new AssertionError("DEMO_POPUP_HEADLINE_MISMATCH");
    }

    /** Watch for the configured short window and fail if the demo prompt appears. */
    public void assertDemoPromptStaysHidden() {
        try {
            new WebDriverWait(driver, config.negativeWindow()).until(browser -> popupVisible());
            throw new AssertionError("DEMO_POPUP_BEFORE_THIRD_INGREDIENT");
        } catch (TimeoutException expectedAbsence) {
            // A timeout here means the unwanted dialog never appeared during the observation window.
        }
    }

    /** Return visible food rows, excluding empty rows and totals. */
    private List<WebElement> ingredientRows() {
        List<WebElement> foods = new ArrayList<>();
        for (WebElement row : driver.findElements(tableRows)) {
            if (row.isDisplayed() && !row.findElements(ingredientLink).isEmpty()) {
                foods.add(row);
            }
        }
        return foods;
    }

    /** Count the current visible food rows. */
    public int ingredientCount() {
        return ingredientRows().size();
    }

    /** Require only known test foods with no duplicates before cleanup. Use an owned test recipe. */
    public void assertOnlyKnownTestIngredients() {
        Set<Long> seenIds = new HashSet<>();
        for (WebElement row : ingredientRows()) {
            String href = row.findElement(ingredientLink).getAttribute("href");
            long id = Long.parseLong(href.replaceAll(".*/ingredients/([0-9]+)/edit$", "$1"));
            if (!Ingredient.isKnownFixture(id) || !seenIds.add(id)) {
                throw new AssertionError("UNEXPECTED_OR_DUPLICATE_INGREDIENT_NO_AUTOMATIC_CLEANUP");
            }
        }
    }

    /** Requires an open recipe: search for this food and choose its exact result. */
    public void selectIngredient(Ingredient food, int expectedCount) {
        findEmptySearchInput().sendKeys(food.query());
        selectVisibleSearchResult(food);
        wait.until(browser -> ingredientCount() == expectedCount);
    }

    /** Requires a selected food: enter its quantity and save; allow the demo prompt only at count three. */
    public void setQuantityAndSave(Ingredient food, boolean allowDemoPopup) {
        if (allowDemoPopup) {
            closeExpectedPopupIfVisible();
        }
        enterAmount(food, food.amount(), allowDemoPopup);
        saveChanges(allowDemoPopup);
        if (allowDemoPopup) {
            closeExpectedPopupIfVisible();
        }
    }

    /** Return the visible empty search field used to add the next food. */
    private WebElement findEmptySearchInput() {
        for (WebElement input : driver.findElements(addIngredientInput)) {
            if (input.isDisplayed() && input.getAttribute("value").isBlank()) {
                return input;
            }
        }
        throw new AssertionError("EMPTY_ADD_INGREDIENT_SEARCH_NOT_AVAILABLE");
    }

    /** Wait for one visible, enabled result matching the food and click it. */
    private void selectVisibleSearchResult(Ingredient food) {
        By resultLocator = exactSearchResult(food);
        WebElement result = wait.until(browser -> {
            WebElement visibleMatch = null;
            for (WebElement candidate : browser.findElements(resultLocator)) {
                // Previous rows retain hidden dropdowns. Never select the first DOM match blindly.
                if (!candidate.isDisplayed() || !candidate.isEnabled()) {
                    continue;
                }
                if (visibleMatch != null) {
                    throw new AssertionError("AMBIGUOUS_VISIBLE_INGREDIENT_RESULT");
                }
                visibleMatch = candidate;
            }
            return visibleMatch; // null tells WebDriverWait to poll again.
        });
        result.click();
    }

    /** Wait for a focused quantity field and confirm the edit before Save can be clicked. */
    private void enterAmount(Ingredient food, String amount, boolean allowDemoPopup) {
        wait.until(browser -> {
            if (allowDemoPopup) {
                closeExpectedPopupIfVisible();
            }
            WebElement field = browser.findElement(quantityInput(food));
            if (!field.isDisplayed() || !field.isEnabled()) {
                return false;
            }
            try {
                field.click();
                // A rerender or arriving demo dialog can steal focus after the click.
                // Never send Ctrl+A to the page when the intended input is not active.
                if (!field.equals(browser.switchTo().activeElement())) {
                    return false;
                }
                field.sendKeys(Keys.chord(Keys.CONTROL, "a"), amount, Keys.TAB);
                return amountMatches(food, amount);
            } catch (ElementClickInterceptedException blockedClick) {
                if (!allowDemoPopup || !popupVisible()) {
                    throw blockedClick;
                }
                closeExpectedPopupIfVisible();
                return false;
            }
        });
    }

    /** Save pending edits and wait for Save to disappear; handle the demo dialog when allowed. */
    private void saveChanges(boolean allowDemoPopup) {
        wait.until(browser -> isVisible(saveButton) || (allowDemoPopup && popupVisible()));
        if (allowDemoPopup) {
            closeExpectedPopupIfVisible();
        }
        if (isVisible(saveButton)) {
            try {
                clickWhenReady(saveButton);
            } catch (ElementClickInterceptedException blockedClick) {
                if (!allowDemoPopup || !popupVisible()) {
                    throw blockedClick;
                }
                closeExpectedPopupIfVisible();
                clickWhenReady(saveButton);
            }
        }
        wait.until(ExpectedConditions.invisibilityOfElementLocated(saveButton));
    }

    /** If a dialog is visible, verify its exact text before closing it. */
    private void closeExpectedPopupIfVisible() {
        if (popupVisible()) {
            assertExactPopup();
            closePopup();
        }
    }

    /** Check this food row against the supplied quantity and its expected unit. */
    public void assertIngredientQuantityAndUnit(Ingredient food, String expectedAmount) {
        // Numeric comparison accepts equivalent UI formatting, such as 100 and 100.00.
        wait.until(browser -> amountMatches(food, expectedAmount));
        String actualUnit = waitForVisible(ingredientRow(food)).findElement(selectedUnit).getText().strip();
        Assert.assertEquals(actualUnit, food.unit(), "INGREDIENT_UNIT_MISMATCH");
    }

    /** Compare quantities as numbers; return false while the row is still updating. */
    private boolean amountMatches(Ingredient food, String expectedAmount) {
        try {
            String actual = driver.findElement(quantityInput(food)).getAttribute("value");
            return new BigDecimal(actual).compareTo(new BigDecimal(expectedAmount)) == 0;
        } catch (NoSuchElementException | NumberFormatException pendingUpdate) {
            return false;
        }
    }

    /** Require three ingredients and confirm that the demo prompt was observed and closed. */
    public void assertDemoPromptWasShownAndClosed() {
        Assert.assertEquals(ingredientCount(), 3, "THREE_INGREDIENT_PRECONDITION");
        if (!thirdPopupObserved) {
            assertExactPopup();
            closePopup();
        } else if (popupVisible()) {
            closeExpectedPopupIfVisible();
        }
        Assert.assertFalse(popupVisible(), "DEMO_POPUP_DID_NOT_CLOSE");
    }

    /** Requires a closed demo prompt: check that quantity and search controls remain enabled. */
    public void assertEditingAvailable() {
        Assert.assertTrue(waitForVisible(quantityInput(Ingredient.ALMONDS)).isEnabled(), "QUANTITY_NOT_EDITABLE_AFTER_DEMO_PROMPT");
        Assert.assertTrue(hasUsableSearchInput(), "SEARCH_NOT_AVAILABLE_AFTER_DEMO_PROMPT");
    }

    /** Change almonds to the configured edit quantity and save the recipe. */
    public void editAlmondQuantityAndSave() {
        replaceText(waitForVisible(quantityInput(Ingredient.ALMONDS)), Ingredient.EDITED_ALMOND_AMOUNT);
        saveChanges(true);
        closeExpectedPopupIfVisible();
    }

    /** Reload the recipe and verify that all three saved quantities are correct. */
    public void reloadAndVerifySavedQuantities() {
        reload();
        dismissStartupPopup();
        assertIngredientQuantityAndUnit(Ingredient.ALMONDS, Ingredient.EDITED_ALMOND_AMOUNT);
        assertIngredientQuantityAndUnit(Ingredient.WHEAT_FLOUR, Ingredient.WHEAT_FLOUR.amount());
        assertIngredientQuantityAndUnit(Ingredient.WHOLE_MILK, Ingredient.WHOLE_MILK.amount());
    }

    /** Check for an empty search field that is visible and enabled. */
    private boolean hasUsableSearchInput() {
        for (WebElement input : driver.findElements(addIngredientInput)) {
            if (input.isDisplayed() && input.isEnabled() && input.getAttribute("value").isBlank()) {
                return true;
            }
        }
        return false;
    }

    /** Remove only known test foods, save, reload and require an empty recipe. */
    public void cleanup() {
        dismissStartupPopup();
        assertOnlyKnownTestIngredients();
        for (int index = Ingredient.FIXTURES.size() - 1; index >= 0; index--) {
            removeIfPresent(Ingredient.FIXTURES.get(index));
        }
        reload();
        dismissStartupPopup();
        wait.until(browser -> ingredientCount() == 0);
    }

    /** If this food exists, open its row menu, delete it and save the change. */
    private void removeIfPresent(Ingredient food) {
        if (driver.findElements(ingredientRow(food)).isEmpty()) {
            return;
        }
        try {
            clickWhenReady(rowMenu(food));
        } catch (ElementClickInterceptedException blockedClick) {
            if (!popupVisible()) {
                throw blockedClick;
            }
            closePopup();
            clickWhenReady(rowMenu(food));
        }
        clickWhenReady(deleteAction(food));
        wait.until(browser -> browser.findElements(ingredientRow(food)).isEmpty());
        saveChanges(true);
        dismissStartupPopup();
    }
}
