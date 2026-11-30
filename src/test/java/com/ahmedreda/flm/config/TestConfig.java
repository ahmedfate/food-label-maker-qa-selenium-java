package com.ahmedreda.flm.config;

import java.net.URI;
import java.time.Duration;
import org.testng.SkipException;

/** Read private account settings only from the current process environment. */
public final class TestConfig {
    public static final String ORIGIN = "https://app.foodlabelmaker.com";
    // Assessment wording: keep punctuation/capitalization unchanged in this exact-text check.
    public static final String POPUP = "You are using the free demo version, Subscribe to unlock your recipe and create many more!";

    /** Maximum wait for a control or saved value to become ready. */
    public Duration timeout() {
        return Duration.ofSeconds(number("FLM_TIMEOUT_SECONDS", 20));
    }

    /** How long to watch for an unwanted demo prompt at counts one and two. */
    public Duration negativeWindow() {
        return Duration.ofSeconds(number("FLM_NEGATIVE_WINDOW_SECONDS", 3));
    }

    /** Return true when Chrome should run without a visible window. */
    public boolean headless() {
        return !"false".equalsIgnoreCase(env("FLM_HEADLESS"));
    }

    /** Read one process environment variable; no credential files or fallback stores are loaded. */
    public String env(String key) {
        return System.getenv().getOrDefault(key, "");
    }

    /** Use the configured recipe name, or FLM Reuse when none was supplied. */
    public String recipeName() {
        String configuredName = env("FLM_RECIPE_NAME").strip();
        if (configuredName.isBlank()) {
            return "FLM Reuse";
        }
        return configuredName;
    }

    /** Read a wait setting in seconds and require a value between 1 and 120. */
    private int number(String key, int defaultValue) {
        String value = env(key);
        if (value.isBlank()) {
            return defaultValue;
        }
        try {
            int seconds = Integer.parseInt(value);
            if (seconds < 1 || seconds > 120) {
                throw new IllegalArgumentException();
            }
            return seconds;
        } catch (IllegalArgumentException invalidSetting) {
            // Do not echo environment values into errors.
            throw new AssertionError("INVALID_WAIT_CONFIGURATION");
        }
    }

    /** Before login, require an enabled journey, account credentials and a valid recipe URL. */
    public void requireAuthenticatedRun() {
        if (!"true".equalsIgnoreCase(env("FLM_RUN_AUTH"))) {
            if ("true".equalsIgnoreCase(env("CI"))) {
                throw new AssertionError("CI_AUTHENTICATED_RUN_REQUIRED");
            }
            throw new SkipException("AUTHENTICATED_JOURNEY_NOT_REQUESTED: public smoke is not login coverage.");
        }
        if (env("FLM_EMAIL").isBlank() || env("FLM_PASSWORD").isBlank()) {
            throw new AssertionError("DIRECT_LOGIN_ENVIRONMENT_VARIABLES_REQUIRED");
        }
        recipeUrl();
    }

    /** Require a plain HTTPS recipe-builder URL on the expected site before changing a recipe. */
    public String recipeUrl() {
        String value = env("FLM_RECIPE_URL");
        try {
            URI uri = URI.create(value);
            boolean correctSite = "https".equals(uri.getScheme()) && "app.foodlabelmaker.com".equals(uri.getHost());
            boolean plainUrl = uri.getPort() == -1 && uri.getUserInfo() == null
                && uri.getQuery() == null && uri.getFragment() == null;
            boolean builderPath = uri.getPath() != null && uri.getPath().matches("/recipes/[0-9]+/label/builder");
            if (!correctSite || !plainUrl || !builderPath) {
                throw new IllegalArgumentException();
            }
            return value;
        } catch (IllegalArgumentException invalidUrl) {
            throw new AssertionError("DEDICATED_RECIPE_URL_REQUIRED_SAMPLE_RECIPE_REFUSED");
        }
    }
}
