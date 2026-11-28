package com.ahmedreda.flm.reporting;

import com.ahmedreda.flm.model.Ingredient;

/** Business language shared by the console, HTML report, and failure GIF captions. */
public final class BusinessSteps {
    private BusinessSteps() {
        // Utility class: use describe(stepKey); no instance is needed.
    }
    // The key stays stable in JSON; these two fields provide readable report text.
    public record Description(String title, String expected) {}
    public static Description describe(String key) {
        return switch (key) {
            case "start_fresh_browser" -> new Description(
                "Open a fresh Chrome browser",
                "Start an isolated browser without a previously saved login.");
            case "inspect_empty_public_sign_in_form" -> new Description(
                "Check the public sign-in page",
                "The password field masks input and the Sign In button is enabled. No login is attempted.");
            case "public_controls_passed_no_login_attempted" -> new Description(
                "Confirm the public page check passed",
                "This result covers the form controls only, not authentication.");
            case "login_credentials_from_environment_no_login_capture", "login_credentials_from_private_settings_no_login_capture" -> new Description(
                "Sign in to the test account",
                "Read the private encrypted bundle or environment settings and reach the recipe list. Credential entry is omitted from the recording.");
            case "open_one_reusable_owned_recipe" -> new Description(
                "Open the dedicated test recipe",
                "Check the recipe name, reject a demo sample, and refuse unknown or duplicate ingredients.");
            case "recover_only_recognized_leftovers_and_verify_empty_reload" -> new Description(
                "Prepare an empty recipe",
                "Remove only known test ingredients, save, reload, and confirm zero ingredients before measuring the demo limit.");
            case "add_ingredient_1_verify_quantity_and_unit" -> new Description(
                "Add whole-grain wheat flour: " + Ingredient.WHEAT_FLOUR.amount() + " " + Ingredient.WHEAT_FLOUR.unit(),
                "Select the exact ingredient, save the quantity, and verify the amount and gram unit.");
            case "add_ingredient_2_verify_quantity_and_unit" -> new Description(
                "Add whole milk: " + Ingredient.WHOLE_MILK.amount() + " " + Ingredient.WHOLE_MILK.unit(),
                "Select the exact milk result from the visible dropdown and verify the saved amount and gram unit.");
            case "add_ingredient_3_verify_quantity_and_unit" -> new Description(
                "Add almonds: " + Ingredient.ALMONDS.amount() + " " + Ingredient.ALMONDS.unit(),
                "Verify the third ingredient and handle the expected free-demo subscription prompt.");
            case "assert_no_demo_popup_at_1" -> new Description(
                "Check the demo prompt stays absent at one ingredient",
                "The subscription prompt must remain absent during the observation window.");
            case "assert_no_demo_popup_at_2" -> new Description(
                "Check the demo prompt stays absent at two ingredients",
                "The subscription prompt must remain absent during the observation window.");
            case "assert_exact_demo_popup_at_three_and_close_without_subscribing" -> new Description(
                "Verify the demo limit at three ingredients",
                "Check the exact prompt headline, then choose Continue Demo Recipe. Never subscribe.");
            case "verify_search_editing_and_saved_quantity_after_closing_popup" -> new Description(
                "Check editing still works after dismissing the prompt",
                "Save almonds at " + Ingredient.EDITED_ALMOND_AMOUNT + " g, reload, and verify all three foods retain their expected amounts.");
            case "finally_remove_only_suite_ingredients_and_verify_empty_reload" -> new Description(
                "Clean up the test ingredients",
                "Even after failure, remove only known fixture ingredients, save, reload, and verify an empty recipe.");
            case "cleanup_verified" -> new Description(
                "Confirm the recipe is empty again",
                "Cleanup passed after reloading; the recipe is ready for the next run.");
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
}
