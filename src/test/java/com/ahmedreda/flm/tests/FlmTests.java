package com.ahmedreda.flm.tests;

import com.ahmedreda.flm.config.TestConfig;
import com.ahmedreda.flm.model.Ingredient;
import com.ahmedreda.flm.pages.LoginPage;
import com.ahmedreda.flm.pages.RecipePage;
import com.ahmedreda.flm.reporting.HtmlReport;
import com.ahmedreda.flm.reporting.RunArtifacts;
import com.ahmedreda.flm.support.BrowserFactory;
import org.openqa.selenium.WebDriver;
import org.testng.annotations.Listeners;
import org.testng.annotations.Test;

/**
 * Two scenarios: check the empty sign-in form, and verify the free-demo recipe workflow.
 * Free-demo rule: no subscription prompt at one/two foods; a prompt at three foods.
 * Continue Demo must allow editing. Reuse one owned recipe and remove our foods afterward.
 * Credentials come from process environment variables; reports go to target/flm-report/index.html.
 */
@Listeners(HtmlReport.class)
public final class FlmTests {
    private final TestConfig config = new TestConfig();

    /** Check the empty sign-in form: the password is masked and Sign In is enabled. */
    @Test(description = "Public sign-in page: required controls are available")
    public void shouldShowSignInForm() {
        RunArtifacts artifacts = new RunArtifacts("shouldShowSignInForm");
        WebDriver browser = null;
        AssertionError failure = null;

        try {
            artifacts.step("start_fresh_browser");
            browser = BrowserFactory.create(config, artifacts);
            artifacts.describeBrowser(browser);

            // Open the page, then check the empty form without signing in.
            LoginPage loginPage = new LoginPage(browser, config, artifacts);
            artifacts.step("open_sign_in_page");
            loginPage.open();
            artifacts.step("inspect_empty_public_sign_in_form");
            loginPage.assertPublicControls();
            artifacts.step("public_controls_passed_no_login_attempted");
        } catch (RuntimeException | AssertionError error) {
            failure = reportFailure(error, browser, artifacts, "public_smoke_failed", "failure", true);
        } finally {
            failure = closeBrowser(browser, artifacts, failure);
            artifacts.finish();
        }

        if (failure != null) {
            throw failure;
        }
    }

    /** Sign in, verify the three-ingredient demo prompt, edit a quantity, then remove the test foods. */
    @Test(description = "Free-demo recipe: ingredient limit, editing and cleanup")
    public void shouldShowDemoPromptAndAllowEditing() {
        // An explicitly enabled journey must fail if the private account settings are missing.
        config.requireAuthenticatedRun();
        RunArtifacts artifacts = new RunArtifacts("shouldShowDemoPromptAndAllowEditing");
        WebDriver browser = null;
        RecipePage recipe = null;
        boolean safeToClean = false;
        AssertionError failure = null;

        try {
            // Open a fresh browser and the sign-in page.
            artifacts.step("start_fresh_browser");
            browser = BrowserFactory.create(config, artifacts);
            artifacts.describeBrowser(browser);
            LoginPage loginPage = new LoginPage(browser, config, artifacts);
            artifacts.step("open_sign_in_page");
            loginPage.open();

            // Sign in with the private account. Credential entry is not recorded.
            artifacts.step("login_credentials_from_environment_no_login_capture");
            loginPage.login();
            artifacts.markAuthenticated();

            // Open the dedicated recipe and check its existing ingredients.
            artifacts.step("open_one_reusable_owned_recipe");
            recipe = new RecipePage(browser, config);
            recipe.open();
            artifacts.step("check_recipe_inventory");
            recipe.dismissStartupPopup();
            recipe.assertOnlyKnownTestIngredients();
            safeToClean = true;
            artifacts.startVisualEvidence(browser);

            // Remove known leftovers so the scenario starts with zero ingredients.
            artifacts.step("recover_only_recognized_leftovers_and_verify_empty_reload");
            recipe.cleanup();
            recipe.startDemoLimitCheck();

            // Add the three foods and check the prompt after each addition.
            addIngredientsAndCheckDemoPrompt(recipe, artifacts);

            // Confirm the three-ingredient demo prompt was shown and closed.
            artifacts.step("assert_exact_demo_popup_at_three_and_close_without_subscribing");
            recipe.assertDemoPromptWasShownAndClosed();
            // Check editing, change almonds, then reload to verify the saved quantities.
            artifacts.step("check_editing_after_demo_prompt");
            recipe.assertEditingAvailable();
            artifacts.step("edit_almond_quantity_and_save");
            recipe.editAlmondQuantityAndSave();
            artifacts.step("reload_and_verify_saved_quantities");
            recipe.reloadAndVerifySavedQuantities();
        } catch (RuntimeException | AssertionError error) {
            // Save the failure screenshot/replay BEFORE cleanup changes the page.
            failure = reportFailure(error, browser, artifacts, "authenticated_journey_failed", "before-cleanup", false);
        } finally {
            // Remove the test ingredients even if a scenario check failed.
            if (safeToClean) {
                failure = cleanRecipe(recipe, browser, artifacts, failure);
            }
            failure = closeBrowser(browser, artifacts, failure);
            artifacts.finish();
        }

        if (failure != null) {
            throw failure;
        }
    }

    /** Requires an empty recipe: select, save and verify each food in order. */
    private void addIngredientsAndCheckDemoPrompt(RecipePage recipe, RunArtifacts artifacts) {
        for (int index = 0; index < Ingredient.FIXTURES.size(); index++) {
            int count = index + 1;
            Ingredient food = Ingredient.FIXTURES.get(index);
            // Search for this food and choose the exact result.
            artifacts.step("select_ingredient_" + count);
            recipe.selectIngredient(food, count);

            // Enter the required quantity and save the recipe.
            artifacts.step("save_ingredient_" + count);
            recipe.setQuantityAndSave(food, count == 3);

            // Check the saved quantity and gram unit.
            artifacts.step("verify_ingredient_" + count);
            recipe.assertIngredientQuantityAndUnit(food, food.amount());
            if (count < 3) {
                artifacts.step("assert_no_demo_popup_at_" + count);
                recipe.assertDemoPromptStaysHidden();
            }
        }
    }

    /** Cleanup failure must fail the run too; preserve an earlier failure instead of hiding it. */
    private AssertionError cleanRecipe(RecipePage recipe, WebDriver browser, RunArtifacts artifacts, AssertionError earlierFailure) {
        try {
            artifacts.step("finally_remove_only_suite_ingredients_and_verify_empty_reload");
            recipe.cleanup();
            artifacts.step("cleanup_verified");
            return earlierFailure;
        } catch (RuntimeException | AssertionError error) {
            AssertionError cleanupFailure = reportFailure(
                error, browser, artifacts, "cleanup_failed_recipe_requires_inspection", "cleanup-failure", false);
            return keepBothFailures(earlierFailure, cleanupFailure);
        }
    }

    /** Close this browser and keep any earlier failure. */
    private AssertionError closeBrowser(WebDriver browser, RunArtifacts artifacts, AssertionError earlierFailure) {
        if (browser == null) {
            return earlierFailure;
        }
        try {
            artifacts.step("close_browser");
            browser.quit();
            return earlierFailure;
        } catch (RuntimeException error) {
            artifacts.recordFailure(error);
            artifacts.step("browser_teardown_failed");
            return keepBothFailures(earlierFailure, new AssertionError("BROWSER_TEARDOWN_FAILED"));
        }
    }

    /** Never rethrow the raw Selenium error: sendKeys messages may contain private input. */
    private AssertionError reportFailure(Throwable error, WebDriver browser, RunArtifacts artifacts,
                                         String failedStep, String screenshotName, boolean emptyPublicForm) {
        artifacts.recordFailure(error);
        artifacts.step(failedStep);
        artifacts.screenshotOnFailure(browser, screenshotName, emptyPublicForm);
        return new AssertionError("TEST_FAILED_SEE_SANITIZED_REPORT: " + failedStep);
    }

    /** Keep the first failure and attach any later cleanup or browser error. */
    private AssertionError keepBothFailures(AssertionError earlier, AssertionError later) {
        if (earlier == null) {
            return later;
        }
        earlier.addSuppressed(later);
        return earlier;
    }
}
