package com.ahmedreda.flm.reporting;

import java.util.ArrayList;
import java.util.List;

/** Summarizes required workflow phases without counting them as separate TestNG tests. */
public final class BusinessPhases {
    public record Result(String name, String status) {}
    private record Phase(String name, List<String> steps) {}

    private static final List<Phase> PHASES = List.of(
        new Phase("1. Login", List.of("start_fresh_browser", "open_sign_in_page", "login_credentials_from_environment_no_login_capture")),
        new Phase("2. Prepare the reusable recipe", List.of("open_one_reusable_owned_recipe", "check_recipe_inventory",
            "recover_only_recognized_leftovers_and_verify_empty_reload")),
        new Phase("3. Add and verify three ingredients", List.of("select_ingredient_1", "save_ingredient_1", "verify_ingredient_1",
            "select_ingredient_2", "save_ingredient_2", "verify_ingredient_2", "select_ingredient_3", "save_ingredient_3", "verify_ingredient_3")),
        new Phase("4. Verify the demo limit and Continue Demo", List.of("assert_no_demo_popup_at_1", "assert_no_demo_popup_at_2",
            "assert_exact_demo_popup_at_three_and_close_without_subscribing")),
        new Phase("5. Edit, save and reload", List.of("check_editing_after_demo_prompt", "edit_almond_quantity_and_save",
            "reload_and_verify_saved_quantities")),
        new Phase("6. Clean up the test ingredients", List.of("finally_remove_only_suite_ingredients_and_verify_empty_reload", "cleanup_verified"))
    );

    /** Utility class: summarize recorded steps without changing test execution. */
    private BusinessPhases() {}

    /** A phase passes only when all its required actions passed; unexecuted work is never passed. */
    public static List<Result> summarize(List<RunArtifacts.Step> recorded) {
        List<Result> results = new ArrayList<>();
        for (Phase phase : PHASES) {
            int passed = 0;
            boolean started = false;
            boolean failed = false;
            for (String key : phase.steps()) {
                for (RunArtifacts.Step step : recorded) {
                    if (step.name.equals(key)) {
                        started = true;
                        failed |= step.status.equals("FAIL");
                        if (step.status.equals("PASS")) passed++;
                        break;
                    }
                }
            }
            String status;
            if (failed) {
                status = "FAIL";
            } else if (passed == phase.steps().size()) {
                status = "PASS";
            } else if (started) {
                status = "INCOMPLETE";
            } else {
                status = "NOT RUN";
            }
            results.add(new Result(phase.name(), status));
        }
        return results;
    }
}
