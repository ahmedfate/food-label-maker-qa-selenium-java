package com.ahmedreda.flm.config;

import java.net.URI;
import java.time.Duration;
import org.testng.SkipException;

/** Edit non-secret defaults here. All private values are read only from process environment variables. */
public final class TestConfig {
    public static final String ORIGIN = "https://app.foodlabelmaker.com";
    // Assessment wording: keep punctuation/capitalization unchanged in this exact-text check.
    public static final String POPUP = "You are using the free demo version, Subscribe to unlock your recipe and create many more!";

    /** Maximum wait for a positive condition such as a visible control or saved quantity. */
    public Duration timeout() {
        return Duration.ofSeconds(number("FLM_TIMEOUT_SECONDS", 20));
    }

    /** Short observation period for an unwanted prompt at ingredient counts one/two. */
    public Duration negativeWindow() {
        return Duration.ofSeconds(number("FLM_NEGATIVE_WINDOW_SECONDS", 3));
    }

    public boolean headless() {
        return !"false".equalsIgnoreCase(env("FLM_HEADLESS"));
    }

    public String env(String key) {
        return System.getenv().getOrDefault(key, "");
    }

    public String recipeName() {
        String configuredName = env("FLM_RECIPE_NAME").strip();
        if (configuredName.isBlank()) {
            return "FLM Reuse";
        }
        return configuredName;
    }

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

    /** Refuse other sites, extra parameters and non-recipe paths before any recipe mutation. */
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
