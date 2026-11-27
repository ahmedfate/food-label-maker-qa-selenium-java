package com.ahmedreda.flm.config;

import java.net.URI;
import java.time.Duration;
import org.testng.SkipException;

public final class TestConfig {
    // The assessment requires credentials in the process environment, never in repository files.
    public static final String ORIGIN = "https://app.foodlabelmaker.com";
    public static final String POPUP = "You are using the free demo version, Subscribe to unlock your recipe and create many more!";
    public Duration timeout() { return Duration.ofSeconds(number("FLM_TIMEOUT_SECONDS", 20)); }
    public Duration negativeWindow() { return Duration.ofSeconds(number("FLM_NEGATIVE_WINDOW_SECONDS", 3)); }
    public boolean headless() { return !"false".equalsIgnoreCase(env("FLM_HEADLESS")); }
    public String env(String key) {
        return System.getenv().getOrDefault(key, "");
    }
    public String recipeName() { return env("FLM_RECIPE_NAME").isBlank() ? "FLM Reuse" : env("FLM_RECIPE_NAME").strip(); }
    private int number(String key, int fallback) {
        String value = env(key);
        if (value.isBlank()) return fallback;
        try { int n = Integer.parseInt(value); if (n < 1 || n > 120) throw new IllegalArgumentException(); return n; }
        catch (IllegalArgumentException e) { throw new AssertionError("INVALID_WAIT_CONFIGURATION"); }
    }
    public void requireAuthenticatedRun() {
        if (!"true".equalsIgnoreCase(env("FLM_RUN_AUTH"))) {
            if ("true".equalsIgnoreCase(env("CI"))) throw new AssertionError("CI_AUTHENTICATED_RUN_REQUIRED");
            throw new SkipException("AUTHENTICATED_JOURNEY_NOT_REQUESTED: direct-login credentials/session unavailable; public smoke is not login coverage.");
        }
        if (env("FLM_EMAIL").isBlank() || env("FLM_PASSWORD").isBlank()) throw new AssertionError("DIRECT_LOGIN_ENVIRONMENT_VARIABLES_REQUIRED");
        recipeUrl();
    }
    public String recipeUrl() {
        String value = env("FLM_RECIPE_URL");
        try {
            URI uri = URI.create(value);
            if (!"https".equals(uri.getScheme()) || !"app.foodlabelmaker.com".equals(uri.getHost())
                || uri.getPort() != -1 || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null
                || !uri.getPath().matches("/recipes/[0-9]+/label/builder")) throw new IllegalArgumentException();
            return value;
        } catch (IllegalArgumentException e) { throw new AssertionError("DEDICATED_RECIPE_URL_REQUIRED_SAMPLE_RECIPE_REFUSED"); }
    }
}
