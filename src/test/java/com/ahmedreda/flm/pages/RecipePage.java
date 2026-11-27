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
    // Page-ready controls: wait for both the table and the add-food input before using the recipe.
    private final By recipeContent = By.tagName("main");
    private final By ingredientTable = By.cssSelector("main table");
    private final By tableRows = By.cssSelector("main table tbody tr");
    private final By addIngredientInput = By.cssSelector("input[placeholder='Add Ingredient']");

    // A food row has an ingredient edit link; blank and totals rows do not.
    private final By ingredientLink = By.cssSelector("a[href^='/ingredients/'][href$='/edit']");
    private final By selectedUnit = By.cssSelector(".selected-unit");

    // Save applies pending recipe edits. Its disappearance is the existing page's saved-state signal.
    private final By saveButton = buttonWithText("Save");

    // Target only the subscription dialog, and close it using Continue Demo Recipe, never Subscribe.
    private final By demoPopup = By.cssSelector("[role='dialog'][aria-label='Subscription modal']");
    private final By continueDemoButton = buttonWithText("Continue Demo Recipe");

    // The third-food prompt can arrive during quantity editing or Save. Remember a verified occurrence.
    private boolean thirdPopupObserved;

    public RecipePage(WebDriver driver, TestConfig config) {
        super(driver, config);
    }

    // Dynamic locators use the source ID, so a quantity/delete action stays inside the correct food row.
    private String rowXPath(Ingredient food) {
        return "//tr[.//a[@href='/ingredients/" + food.id() + "/edit']]";
    }

    private By ingredientRow(Ingredient food) {
        return By.xpath(rowXPath(food));
    }

    private By quantityInput(Ingredient food) {
        return By.xpath(rowXPath(food) + "//input[starts-with(@id,'amount-input-')]");
    }

    private By rowMenu(Ingredient food) {
        return By.xpath(rowXPath(food)
            + "//td[contains(@class,'actions-cell')]//div[contains(@class,'dropdown-trigger')]");
    }

    private By deleteAction(Ingredient food) {
        return By.xpath(rowXPath(food) + "//a[contains(@class,'delete-btn')]");
    }

    private By exactSearchResult(Ingredient food) {
        String label = food.code() + " " + food.name();
        return By.xpath("//a[@role='button' and normalize-space(.)=" + xpathText(label) + "]");
    }

    public void open() {
        driver.get(config.recipeUrl());
        waitForRecipe();
        Assert.assertFalse(driver.findElement(recipeContent).getText().contains("[DEMO]"), "SAMPLE_RECIPE_REFUSED");
    }

    public void reload() {
        driver.navigate().refresh();
        waitForRecipe();
    }

    private void waitForRecipe() {
        waitForVisible(ingredientTable);
        waitForVisible(addIngredientInput);
        wait.until(browser -> browser.findElement(recipeContent).getText().contains(config.recipeName()));
    }

    public boolean popupVisible() {
        return isVisible(demoPopup);
    }

    public void closePopup() {
        clickWhenReady(continueDemoButton);
        wait.until(ExpectedConditions.invisibilityOfElementLocated(demoPopup));
    }

    /** A prompt already open on entry is not evidence that adding the third food caused it. */
    public void dismissStartupPopup() {
        if (popupVisible()) {
            closePopup();
        }
    }

    public void beginThresholdObservation() {
        thirdPopupObserved = false;
        Assert.assertEquals(ingredientCount(), 0, "EMPTY_RECIPE_REQUIRED_BEFORE_THRESHOLD_TEST");
    }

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

    /** Observe absence over a bounded window; no Thread.sleep and no claim of indefinite absence. */
    public void assertNoPopup() {
        try {
            new WebDriverWait(driver, config.negativeWindow()).until(browser -> popupVisible());
            throw new AssertionError("DEMO_POPUP_BEFORE_THIRD_INGREDIENT");
        } catch (TimeoutException expectedAbsence) {
            // A timeout here means the unwanted dialog never appeared during the observation window.
        }
    }

    private List<WebElement> ingredientRows() {
        List<WebElement> foods = new ArrayList<>();
        for (WebElement row : driver.findElements(tableRows)) {
            if (row.isDisplayed() && !row.findElements(ingredientLink).isEmpty()) {
                foods.add(row);
            }
        }
        return foods;
    }

    public int ingredientCount() {
        return ingredientRows().size();
    }

    /** Refuse unknown/duplicate foods before deletion. Account ownership is still a setup prerequisite. */
    public void verifyOwnedFixtureInventory() {
        Set<Long> seenIds = new HashSet<>();
        for (WebElement row : ingredientRows()) {
            String href = row.findElement(ingredientLink).getAttribute("href");
            long id = Long.parseLong(href.replaceAll(".*/ingredients/([0-9]+)/edit$", "$1"));
            if (!Ingredient.isKnownFixture(id) || !seenIds.add(id)) {
                throw new AssertionError("UNEXPECTED_OR_DUPLICATE_INGREDIENT_NO_AUTOMATIC_CLEANUP");
            }
        }
    }

    /** Add one exact food, set its quantity, save it, then check its amount/unit. */
    public void add(Ingredient food, int expectedCount) {
        findEmptySearchInput().sendKeys(food.query());
        selectVisibleSearchResult(food);
        wait.until(browser -> ingredientCount() == expectedCount);

        boolean allowDemoPopup = expectedCount == 3;
        if (allowDemoPopup) {
            closeExpectedPopupIfVisible();
        }
        enterAmount(food, food.amount(), allowDemoPopup);
        saveChanges(allowDemoPopup);
        if (allowDemoPopup) {
            closeExpectedPopupIfVisible();
        }
        assertLine(food, food.amount());
    }

    private WebElement findEmptySearchInput() {
        for (WebElement input : driver.findElements(addIngredientInput)) {
            if (input.isDisplayed() && input.getAttribute("value").isBlank()) {
                return input;
            }
        }
        throw new AssertionError("EMPTY_ADD_INGREDIENT_SEARCH_NOT_AVAILABLE");
    }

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

    private void enterAmount(Ingredient food, String amount, boolean allowDemoPopup) {
        try {
            replaceText(waitForVisible(quantityInput(food)), amount);
        } catch (ElementClickInterceptedException blockedClick) {
            if (!allowDemoPopup || !popupVisible()) {
                throw blockedClick;
            }
            // Retry only when the expected third-food dialog caused the obstruction.
            closeExpectedPopupIfVisible();
            replaceText(waitForVisible(quantityInput(food)), amount);
        }
    }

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

    private void closeExpectedPopupIfVisible() {
        if (popupVisible()) {
            assertExactPopup();
            closePopup();
        }
    }

    public void assertLine(Ingredient food, String expectedAmount) {
        // Numeric comparison accepts equivalent UI formatting, such as 100 and 100.00.
        wait.until(browser -> amountMatches(food, expectedAmount));
        String actualUnit = waitForVisible(ingredientRow(food)).findElement(selectedUnit).getText().strip();
        Assert.assertEquals(actualUnit, food.unit(), "INGREDIENT_UNIT_MISMATCH");
    }

    private boolean amountMatches(Ingredient food, String expectedAmount) {
        try {
            String actual = driver.findElement(quantityInput(food)).getAttribute("value");
            return new BigDecimal(actual).compareTo(new BigDecimal(expectedAmount)) == 0;
        } catch (NoSuchElementException | NumberFormatException pendingUpdate) {
            return false;
        }
    }

    public void assertThreeIngredientPopupAndClose() {
        Assert.assertEquals(ingredientCount(), 3, "THREE_INGREDIENT_PRECONDITION");
        if (!thirdPopupObserved) {
            assertExactPopup();
            closePopup();
        } else if (popupVisible()) {
            closeExpectedPopupIfVisible();
        }
        Assert.assertFalse(popupVisible(), "DEMO_POPUP_DID_NOT_CLOSE");
    }

    /** Continue Demo must keep editing usable, and saved values must survive a reload. */
    public void assertAllowedActionsAfterClosingPopup() {
        Assert.assertTrue(waitForVisible(quantityInput(Ingredient.ALMONDS)).isEnabled(), "QUANTITY_NOT_EDITABLE_AFTER_DEMO_PROMPT");
        Assert.assertTrue(hasUsableSearchInput(), "SEARCH_NOT_AVAILABLE_AFTER_DEMO_PROMPT");

        replaceText(waitForVisible(quantityInput(Ingredient.ALMONDS)), Ingredient.EDITED_ALMOND_AMOUNT);
        saveChanges(true);
        closeExpectedPopupIfVisible();
        reload();
        dismissStartupPopup();
        assertLine(Ingredient.ALMONDS, Ingredient.EDITED_ALMOND_AMOUNT);
        assertLine(Ingredient.WHEAT_FLOUR, Ingredient.WHEAT_FLOUR.amount());
        assertLine(Ingredient.WHOLE_MILK, Ingredient.WHOLE_MILK.amount());
    }

    private boolean hasUsableSearchInput() {
        for (WebElement input : driver.findElements(addIngredientInput)) {
            if (input.isDisplayed() && input.isEnabled() && input.getAttribute("value").isBlank()) {
                return true;
            }
        }
        return false;
    }

    /** Delete only our recognized fixture rows, in reverse addition order. Never delete the recipe. */
    public void cleanup() {
        dismissStartupPopup();
        verifyOwnedFixtureInventory();
        for (int index = Ingredient.FIXTURES.size() - 1; index >= 0; index--) {
            removeIfPresent(Ingredient.FIXTURES.get(index));
        }
        reload();
        dismissStartupPopup();
        wait.until(browser -> ingredientCount() == 0);
    }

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
