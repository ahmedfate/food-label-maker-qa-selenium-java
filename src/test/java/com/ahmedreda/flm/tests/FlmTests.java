package com.ahmedreda.flm.tests;

import com.ahmedreda.flm.config.TestConfig;
import com.ahmedreda.flm.model.Ingredient;
import com.ahmedreda.flm.pages.*;
import com.ahmedreda.flm.reporting.RunArtifacts;
import com.ahmedreda.flm.support.BrowserFactory;
import org.openqa.selenium.WebDriver;
import org.testng.annotations.Test;
import org.testng.annotations.Listeners;
import com.ahmedreda.flm.reporting.HtmlReport;

@Listeners(HtmlReport.class)
/**
 * Business scenario: a free-demo recipe accepts one/two ingredients without a prompt;
 * adding the third shows the subscription prompt. Continue Demo must leave editing usable.
 * We reuse ONE owned recipe and remove our own ingredients at the end, even on failure.
 * Run this class or testng.xml. Private setup: process environment; results: target/flm-report/index.html.
 */
public final class FlmTests {
    private final TestConfig config = new TestConfig();

    /** Independent smoke check: prove that the public form works, without submitting credentials. */
    @Test public void publicSignInControls() {
        RunArtifacts artifacts = new RunArtifacts("publicSignInControls");
        WebDriver driver = null;
        try {
            artifacts.step("start_fresh_browser"); driver = BrowserFactory.create(config); artifacts.describeBrowser(driver);
            artifacts.step("inspect_empty_public_sign_in_form");
            LoginPage login = new LoginPage(driver, config); login.open(); login.assertPublicControls();
            artifacts.step("public_controls_passed_no_login_attempted");
        } catch (RuntimeException | AssertionError e) {
            artifacts.recordFailure(e);
            artifacts.step("public_smoke_failed"); artifacts.screenshotOnFailure(driver, "failure", true);
            throw new AssertionError("PUBLIC_SIGN_IN_SMOKE_FAILED_SEE_ACTION_TRACE");
        } finally { try { if (driver != null) driver.quit(); } catch (RuntimeException e) { artifacts.step("browser_teardown_failed"); } finally { artifacts.finish(); } }
    }

    @Test public void authenticatedDemoJourney() {
        // Fail fast on missing private settings; an explicitly disabled journey is skipped honestly.
        config.requireAuthenticatedRun();
        RunArtifacts artifacts = new RunArtifacts("authenticatedDemoJourney");
        WebDriver driver = null;
        RecipePage recipe = null;
        boolean safeToClean = false;
        AssertionError failure = null;
        try {
            artifacts.step("start_fresh_browser"); driver = BrowserFactory.create(config); artifacts.describeBrowser(driver);
            artifacts.step("login_credentials_from_environment_no_login_capture");
            // Never capture the populated login form or copy the password into logs, exceptions or source code.
            new LoginPage(driver, config).login(); artifacts.markAuthenticated();
            artifacts.step("open_one_reusable_owned_recipe");
            recipe = new RecipePage(driver, config); recipe.open(); recipe.dismissStartupPopup();
            recipe.verifyOwnedFixtureInventory(); safeToClean = true;
            // Continue recording the validated recipe; an empty login form can be shown, but credential entry is excluded.
            artifacts.startVisualEvidence(driver);
            artifacts.step("recover_only_recognized_leftovers_and_verify_empty_reload"); recipe.cleanup();
            recipe.beginThresholdObservation();
            // The business limit depends on the count: flour -> 1, milk -> 2, almonds -> 3.
            // Quantities are fixed fixtures so that saved values can be checked deterministically.
            for (int i = 0; i < Ingredient.FIXTURES.size(); i++) {
                artifacts.step("add_ingredient_" + (i+1) + "_verify_quantity_and_unit");
                recipe.add(Ingredient.FIXTURES.get(i), i+1);
                if (i < 2) { artifacts.step("assert_no_demo_popup_at_" + (i+1)); recipe.assertNoPopup(); }
            }
            artifacts.step("assert_exact_demo_popup_at_three_and_close_without_subscribing");
            recipe.assertThreeIngredientPopupAndClose();
            artifacts.step("verify_search_editing_and_saved_quantity_after_closing_popup");
            // Closing the prompt is not enough: editing must still work AND survive a page reload.
            recipe.assertAllowedActionsAfterClosingPopup();
        } catch (RuntimeException | AssertionError e) {
            artifacts.recordFailure(e);
            artifacts.step("authenticated_journey_failed"); artifacts.screenshotOnFailure(driver, "before-cleanup", false);
            // No original exception/cause is propagated, including authentication sendKeys failures.
            failure = new AssertionError("AUTHENTICATED_JOURNEY_FAILED_SEE_SANITIZED_ACTION_TRACE");
        } finally {
            // Cleanup is attempted only after preflight proved every existing ingredient is ours.
            // A cleanup failure fails the test: do not hide leftovers behind a green result.
            if (safeToClean && recipe != null) {
                try { artifacts.step("finally_remove_only_suite_ingredients_and_verify_empty_reload"); recipe.cleanup(); artifacts.step("cleanup_verified"); }
                catch (RuntimeException | AssertionError e) {
                    artifacts.recordFailure(e);
                    artifacts.step("cleanup_failed_recipe_requires_inspection"); artifacts.screenshotOnFailure(driver, "cleanup-failure", false);
                    AssertionError cleanup = new AssertionError("CLEANUP_FAILED_NEXT_RUN_PRECONDITION_NOT_ESTABLISHED");
                    if (failure == null) failure = cleanup; else failure.addSuppressed(cleanup);
                }
            }
            try { if (driver != null) driver.quit(); }
            catch (RuntimeException e) { artifacts.step("browser_teardown_failed"); if (failure == null) failure = new AssertionError("BROWSER_TEARDOWN_FAILED"); }
            finally { artifacts.finish(); }
        }
        if (failure != null) throw failure;
    }
}
