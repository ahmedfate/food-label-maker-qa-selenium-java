package com.ahmedreda.flm.reporting;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.json.Json;
import org.openqa.selenium.logging.LogEntry;
import org.openqa.selenium.logging.LogType;

/** Safe Selenium diagnostics: actions, page structure, response status and console severity counts. */
public final class BrowserTrace {
    private static final int MAX_ENTRIES = 2000;
    private static final Set<String> ACTIONS = Set.of("get", "refresh", "click", "sendKeys", "clear", "back", "forward");
    private static final Set<String> ROUTE_WORDS = Set.of("api", "v1", "v2", "recipes", "recipe", "ingredients", "ingredient",
        "label", "builder", "edit", "save", "update", "search", "calculate", "nutrition", "nutrients", "allergens", "units", "foods", "custom");
    private final List<Map<String, Object>> actions = new ArrayList<>();
    private final List<Map<String, Object>> states = new ArrayList<>();
    private final List<Map<String, Object>> responses = new ArrayList<>();
    private final List<Map<String, Object>> console = new ArrayList<>();
    private long actionStarted;

    /** Start timing supported actions; arguments, locators and typed values are never inspected. */
    public void beforeAction(String method) {
        if (ACTIONS.contains(method)) actionStarted = System.nanoTime();
    }

    /** Record the action name, outcome and elapsed time without its arguments. */
    public void afterAction(String method, String step, boolean success) {
        if (!ACTIONS.contains(method)) return;
        add(actions, Map.of("at", Instant.now().toString(), "step", step, "action", method,
            "outcome", success ? "PASS" : "FAIL", "durationMs", Math.max(0, (System.nanoTime() - actionStarted) / 1_000_000)));
    }

    /** Discard all logs collected during authentication before allowing diagnostic capture. */
    public void discardAuthenticationLogs(WebDriver browser) {
        if (browser == null) return;
        for (String type : List.of(LogType.PERFORMANCE, LogType.BROWSER)) {
            try { browser.manage().logs().get(type); } catch (RuntimeException ignored) { /* Logs may be unavailable. */ }
        }
    }

    /** Capture structure only: no page text, HTML, input values, account names or attributes. */
    public void capture(WebDriver browser, String step) {
        if (browser == null) return;
        try {
            Object structure = ((JavascriptExecutor) browser).executeScript("""
                const visible = e => !!(e.getClientRects().length && getComputedStyle(e).visibility !== 'hidden');
                return {readyState: document.readyState,
                  tables: document.querySelectorAll('main table').length,
                  foodRows: [...document.querySelectorAll('main table tbody tr')].filter(r => visible(r) && r.querySelector("a[href^='/ingredients/'][href$='/edit']")).length,
                  dialogs: [...document.querySelectorAll('[role=dialog]')].filter(visible).length,
                  controls: [...document.querySelectorAll('input,button,select,textarea')].slice(0,80).map(e => ({
                    tag: e.tagName.toLowerCase(), visible: visible(e), enabled: !e.disabled,
                    type: ['text','number','email','password','button','submit','search','checkbox','radio'].includes(e.type) ? e.type : 'other'}))};
                """);
            add(states, Map.of("at", Instant.now().toString(), "step", step, "route", safeRoute(browser.getCurrentUrl()), "structure", structure));
        } catch (RuntimeException unavailableState) {
            add(states, Map.of("at", Instant.now().toString(), "step", step, "unavailable", true));
        }
        try {
            for (LogEntry entry : browser.manage().logs().get(LogType.PERFORMANCE)) {
                acceptPerformance(entry.getMessage(), step);
            }
        } catch (RuntimeException unavailableLogs) { /* Page checks remain authoritative. */ }
        try {
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (LogEntry entry : browser.manage().logs().get(LogType.BROWSER)) {
                String level = entry.getLevel().intValue() >= 1000 ? "SEVERE" : entry.getLevel().intValue() >= 900 ? "WARNING" : "OTHER";
                counts.merge(level, 1, Integer::sum); // Raw console messages are deliberately not read.
            }
            if (!counts.isEmpty()) add(console, Map.of("at", Instant.now().toString(), "step", step, "severityCounts", counts));
        } catch (RuntimeException unavailableLogs) { /* Raw errors must never enter the trace. */ }
    }

    /** Keep only response metadata on application routes; ignore auth, headers, bodies and queries. */
    void acceptPerformance(String message, String step) {
        try {
            Map<?, ?> envelope = new Json().toType(message, Json.MAP_TYPE);
            if (!(envelope.get("message") instanceof Map<?, ?> event) || !"Network.responseReceived".equals(event.get("method"))) return;
            if (!(event.get("params") instanceof Map<?, ?> params) || !(params.get("response") instanceof Map<?, ?> response)) return;
            String type = String.valueOf(params.get("type"));
            if (!Set.of("XHR", "Fetch", "Document").contains(type)) return;
            String route = safeRoute(String.valueOf(response.get("url")));
            if (route.equals("omitted") || !(response.get("status") instanceof Number status)) return;
            int code = status.intValue();
            if (code < 0 || code > 599) return;
            add(responses, Map.of("at", Instant.now().toString(), "step", step, "route", route, "status", code, "resourceType", type));
        } catch (RuntimeException malformedLog) { /* Never echo a malformed or private log entry. */ }
    }

    /** Preserve known route words only, replacing IDs, emails and other parameters with placeholders. */
    static String safeRoute(String url) {
        try {
            URI uri = URI.create(url);
            if (!"https".equals(uri.getScheme()) || uri.getHost() == null || !Set.of("app.foodlabelmaker.com", "api.foodlabelmaker.com").contains(uri.getHost())
                    || uri.getUserInfo() != null || uri.getPath() == null) return "omitted";
            String path = uri.getPath();
            if (path.toLowerCase().matches(".*(?:auth|login|sign-in|signin|password|token|session|account|profile|oauth|users).*")) return "omitted";
            StringBuilder route = new StringBuilder();
            for (String segment : path.split("/")) {
                if (!segment.isBlank()) route.append('/').append(ROUTE_WORDS.contains(segment) ? segment : ":parameter");
            }
            return route.length() == 0 ? "/" : route.toString();
        } catch (IllegalArgumentException error) {
            return "omitted";
        }
    }

    /** The trace is Selenium JSON, not a Playwright Trace Viewer archive or a full DOM/network dump. */
    public String toJson() {
        return new Json().toJson(Map.of("format", "selenium-diagnostics-v1", "actions", actions, "pageStates", states,
            "networkResponses", responses, "console", console,
            "privacy", "No credentials, typed values, page text, HTML, headers, bodies, queries or raw console messages."));
    }

    /** Bound diagnostic memory use during long runs. */
    private static void add(List<Map<String, Object>> entries, Map<String, Object> value) {
        if (entries.size() < MAX_ENTRIES) entries.add(value);
    }
}
