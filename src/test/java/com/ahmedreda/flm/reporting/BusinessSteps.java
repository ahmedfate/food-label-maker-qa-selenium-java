package com.ahmedreda.flm.reporting;

import com.ahmedreda.flm.model.Ingredient;

/** Business language shared by the console, HTML report, and failure GIF captions. */
public final class BusinessSteps {
    /** Utility class: use describe to get the wording for a report step. */
    private BusinessSteps() {
        // Utility class: use describe(stepKey); no instance is needed.
    }
    // The key stays stable in JSON; these two fields provide readable report text.
    public record Description(String title, String expected) {}
    /** Return the action title and expected result for the supplied test step key. */
    public static Description describe(String key) {
        Description ingredientStep = describeIngredientStep(key);
        if (ingredientStep != null) {
            return ingredientStep;
        }
        return switch (key) {
            case "start_fresh_browser" -> new Description(
                "Open a fresh Chrome browser",
                "Start an isolated browser without a previously saved login.");
            case "open_sign_in_page" -> new Description(
                "Open the sign-in page",
                "The email and password fields are visible and ready for input.");
            case "inspect_empty_public_sign_in_form" -> new Description(
                "Check the public sign-in page",
                "The password field masks input and the Sign In button is enabled. No login is attempted.");
            case "public_controls_passed_no_login_attempted" -> new Description(
                "Confirm the public page check passed",
                "This result covers the form controls only, not authentication.");
            case "login_credentials_from_environment_no_login_capture", "login_credentials_from_private_settings_no_login_capture" -> new Description(
                "Sign in to the test account",
                "Use the configured test account and reach the recipe list. Credential entry is omitted from the recording.");
            case "open_one_reusable_owned_recipe" -> new Description(
                "Open the dedicated test recipe",
                "The configured recipe name, ingredient table and search field are visible. Sample recipes are rejected.");
            case "check_recipe_inventory" -> new Description(
                "Check the recipe before changing it",
                "Close any existing demo prompt. Continue only when there are no unknown or duplicate test foods.");
            case "recover_only_recognized_leftovers_and_verify_empty_reload" -> new Description(
                "Prepare an empty recipe",
                "Remove only known test ingredients, save, reload, and confirm zero ingredients before measuring the demo limit.");
            case "assert_no_demo_popup_at_1" -> new Description(
                "Check the demo prompt stays absent at one ingredient",
                "The subscription prompt must remain absent during the observation window.");
            case "assert_no_demo_popup_at_2" -> new Description(
                "Check the demo prompt stays absent at two ingredients",
                "The subscription prompt must remain absent during the observation window.");
            case "assert_exact_demo_popup_at_three_and_close_without_subscribing" -> new Description(
                "Confirm the demo prompt appeared at three ingredients and closed",
                "The exact demo headline was observed at count three and Continue Demo Recipe closed the dialog.");
            case "check_editing_after_demo_prompt" -> new Description(
                "Check that editing is still available",
                "The almond quantity field and an empty ingredient search field remain enabled after Continue Demo.");
            case "edit_almond_quantity_and_save" -> new Description(
                "Change almonds to " + Ingredient.EDITED_ALMOND_AMOUNT + " g and save",
                "Replace the initial " + Ingredient.ALMONDS.amount() + " g quantity and wait for Save to finish.");
            case "reload_and_verify_saved_quantities" -> new Description(
                "Reload the recipe and verify all saved quantities",
                "Flour remains " + Ingredient.WHEAT_FLOUR.amount() + " g, milk remains " + Ingredient.WHOLE_MILK.amount()
                    + " g and almonds remain " + Ingredient.EDITED_ALMOND_AMOUNT + " g after reload.");
            case "finally_remove_only_suite_ingredients_and_verify_empty_reload" -> new Description(
                "Clean up the test ingredients",
                "Even after failure, remove only known fixture ingredients, save, reload, and verify an empty recipe.");
            case "cleanup_verified" -> new Description(
                "Confirm the recipe is empty again",
                "Cleanup passed after reloading; the recipe is ready for the next run.");
            case "close_browser" -> new Description(
                "Close the test browser",
                "End this browser session after the checks and cleanup have finished.");
            case "browser_teardown_failed" -> new Description(
                "The browser could not close normally",
                "Keep this browser error together with any earlier test failure.");
            case "authenticated_journey_failed" -> new Description(
                "The recipe journey failed",
                "Preserve eligible failure evidence before cleanup changes the page.");
            case "public_smoke_failed" -> new Description(
                "The public page check failed",
                "Preserve the empty public form screenshot when available.");
            case "cleanup_failed_recipe_requires_inspection" -> new Description(
                "Cleanup failed: inspect before rerunning",
                "The recipe may contain leftover test ingredients. Inspect the cleanup evidence.");
            default -> new Description(key.replace('_', ' '), "See the preceding action and its result.");
        };
    }

    /** Describe food selection, saving or verification using the fixture values. */
    private static Description describeIngredientStep(String key) {
        for (int index = 0; index < Ingredient.FIXTURES.size(); index++) {
            Ingredient food = Ingredient.FIXTURES.get(index);
            int count = index + 1;
            if (key.equals("select_ingredient_" + count)) {
                return new Description("Search for and select ingredient " + count + ": " + food.name(),
                    "Search for '" + food.query() + "', select result " + food.code() + " - " + food.name()
                        + ", and confirm the recipe contains " + count + " ingredient(s).");
            }
            if (key.equals("save_ingredient_" + count)) {
                return new Description("Set ingredient " + count + " to " + food.amount() + " " + food.unit() + " and save",
                    "Enter the required quantity and save the recipe. The demo prompt is allowed only for the third ingredient.");
            }
            if (key.equals("verify_ingredient_" + count)) {
                return new Description("Verify ingredient " + count + " quantity and unit",
                    food.name() + " shows " + food.amount() + " " + food.unit() + " in its recipe row.");
            }
        }
        return null;
    }
}
