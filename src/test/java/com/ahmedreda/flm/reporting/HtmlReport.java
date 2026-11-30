package com.ahmedreda.flm.reporting;

import com.ahmedreda.flm.config.TestConfig;
import java.awt.Desktop;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.testng.IReporter;
import org.testng.ISuite;
import org.testng.ISuiteResult;
import org.testng.ITestContext;
import org.testng.ITestResult;
import org.testng.SkipException;
import org.testng.xml.XmlSuite;

/**
 * Turns TestNG results into the final report. It does not perform browser actions.
 * Edit HTML/CSS in src/test/resources/report-template.html; edit business wording in BusinessSteps.
 */
public final class HtmlReport implements IReporter {
    /** Collect the completed tests and write their summary, steps and evidence. */
    @Override
    public void generateReport(List<XmlSuite> xmlSuites, List<ISuite> suites, String outputDirectory) {
        int passed = 0;
        int failed = 0;
        int skipped = 0;
        StringBuilder cards = new StringBuilder();

        for (ITestResult result : collectResults(suites)) {
            String status = statusOf(result);
            if (status.equals("PASS")) {
                passed++;
            } else if (status.equals("SKIP")) {
                skipped++;
            } else {
                failed++;
            }
            cards.append(testCard(result, status));
        }
        writeReport(cards.toString(), passed, failed, skipped);
    }

    /** Collect passed, failed and skipped tests in execution order. */
    private List<ITestResult> collectResults(List<ISuite> suites) {
        List<ITestResult> results = new ArrayList<>();
        for (ISuite suite : suites) {
            for (ISuiteResult suiteResult : suite.getResults().values()) {
                ITestContext context = suiteResult.getTestContext();
                results.addAll(context.getPassedTests().getAllResults());
                results.addAll(context.getFailedTests().getAllResults());
                results.addAll(context.getSkippedTests().getAllResults());
            }
        }
        results.sort(Comparator.comparingLong(ITestResult::getStartMillis));
        return results;
    }

    /** Convert a TestNG status to PASS, FAIL or SKIP. */
    private String statusOf(ITestResult result) {
        if (result.getStatus() == ITestResult.SUCCESS) {
            return "PASS";
        }
        if (result.getStatus() == ITestResult.SKIP) {
            return "SKIP";
        }
        return "FAIL";
    }

    /** Build one scenario section using its TestNG description and result. */
    private String testCard(ITestResult result, String status) {
        String method = result.getMethod().getMethodName();
        String title = result.getMethod().getDescription();
        if (title == null || title.isBlank()) {
            title = method;
        }
        String scope = "Test execution";
        if (method.equals("shouldShowSignInForm")) {
            scope = "Public page only; no login attempted";
        } else if (method.equals("shouldShowDemoPromptAndAllowEditing")) {
            scope = "Authenticated recipe journey";
        }
        long duration = Math.max(0, result.getEndMillis() - result.getStartMillis());
        StringBuilder card = new StringBuilder();
        card.append("<section><header><h2>").append(escape(title)).append("</h2>")
            .append(statusBadge(status)).append("</header><p>")
            .append(escape(scope)).append(" &middot; ").append(duration).append(" ms</p>");
        if (method.equals("shouldShowDemoPromptAndAllowEditing")) card.append(phasesTable(result));
        card.append(stepsTable(result));
        if (status.equals("FAIL")) {
            card.append(failureNote(result));
        }
        card.append(evidenceAttachments(result, status));
        card.append("</section>");
        return card.toString();
    }

    /** Keep six workflow phases separate from the actual TestNG test count. */
    private String phasesTable(ITestResult result) {
        List<RunArtifacts.Step> steps = new ArrayList<>();
        if (result.getAttribute("flm.steps") instanceof List<?> recorded) {
            for (Object item : recorded) if (item instanceof RunArtifacts.Step step) steps.add(step);
        }
        StringBuilder html = new StringBuilder("<h3>Required workflow phases</h3><p>These are phases of one journey, not additional TestNG tests. NOT RUN means no phase actions ran; INCOMPLETE means the phase stopped before all checks finished.</p><table class='phase-summary'><thead><tr><th>Phase</th><th>Result</th></tr></thead><tbody>");
        for (BusinessPhases.Result phase : BusinessPhases.summarize(steps)) {
            html.append("<tr><td>").append(escape(phase.name())).append("</td><td>").append(statusBadge(phase.status())).append("</td></tr>");
        }
        return html.append("</tbody></table><h3>Executed actions</h3>").toString();
    }

    /** Show each recorded action as a numbered row with its expectation and result. */
    private String stepsTable(ITestResult result) {
        Object recorded = result.getAttribute("flm.steps");
        if (!(recorded instanceof List<?> steps) || steps.isEmpty()) {
            return "<p class='notice'>" + emptyStepsReason(result) + "</p>";
        }
        StringBuilder table = new StringBuilder(
            "<table class='action-steps'><thead><tr><th>#</th><th>Action and expected result</th><th>Result</th><th>Duration</th></tr></thead><tbody>");
        int number = 1;
        for (Object item : steps) {
            if (item instanceof RunArtifacts.Step step) {
                BusinessSteps.Description text = BusinessSteps.describe(step.name);
                table.append("<tr><td>").append(number++).append("</td><td><strong>").append(escape(text.title()))
                    .append("</strong><br><small>").append(escape(text.expected()))
                    .append("</small></td><td>").append(statusBadge(step.status))
                    .append("</td><td>").append(step.durationMs).append(" ms</td></tr>");
            }
        }
        return table.append("</tbody></table>").toString();
    }

    /** Explain why a test has no recorded browser actions. */
    private String emptyStepsReason(ITestResult result) {
        Throwable error = result.getThrowable();
        if (result.getStatus() == ITestResult.SKIP) {
            if (error instanceof SkipException && error.getMessage() != null
                    && error.getMessage().startsWith("AUTHENTICATED_JOURNEY_NOT_REQUESTED")) {
                return "Not executed: no authenticated run was enabled. Supply FLM_EMAIL, FLM_PASSWORD and FLM_RECIPE_URL as process environment variables, and set FLM_RUN_AUTH=true. An explicit FLM_RUN_AUTH=false selects public-only coverage.";
            }
            return "Not executed. Review test selection, dependencies and configuration.";
        }
        return "No action steps recorded; execution may have stopped before the browser journey started.";
    }

    /** Show a safe failure summary without the original error message. */
    private String failureNote(ITestResult result) {
        Object recorded = result.getAttribute("flm.failure");
        String details;
        if (recorded instanceof String safeDetails) {
            details = safeDetails;
        } else {
            details = SafeFailure.describe(result.getThrowable());
        }
        return "<p class='notice'>" + escape(details)
            + ". See the failed step and evidence. Exception messages and raw causes are excluded.</p>";
    }

    /** Add this scenario recording and failure images when available. */
    private String evidenceAttachments(ITestResult result, String status) {
        Object recorded = result.getAttribute("flm.attachments");
        if (!(recorded instanceof List<?> evidence) || evidence.isEmpty()) {
            if (status.equals("FAIL")) {
                return "<p>No visual evidence was available. Credential entry is excluded; a closed browser can also prevent screenshots.</p>";
            }
            return "";
        }
        StringBuilder html = new StringBuilder("<h3>Browser recording and evidence</h3>");
        html.append("<p>Real browser screenshots sampled during Selenium interactions; playback uses 0.8 seconds per frame. ")
            .append("Credential entry is omitted. Passing runs include a replay too. Failure PNG/GIF attachments are saved before cleanup.</p>");
        for (Object item : evidence) {
            if (item instanceof RunArtifacts.Attachment attachment) {
                html.append(attachmentCard(attachment));
            }
        }
        return html.toString();
    }

    /** Build the image, download link and replay controls for one attachment. */
    private String attachmentCard(RunArtifacts.Attachment attachment) {
        String path = escape(attachment.path());
        String title = escape(attachment.title());
        if (attachment.kind().equals("trace")) {
            return "<p><a href='" + path + "' download>" + title + "</a> - filtered Selenium JSON; not a Playwright archive.</p>";
        }
        StringBuilder card = new StringBuilder("<details open><summary>" + title + "</summary>");
        if (attachment.kind().equals("gif")) {
            card.append("<button type='button' onclick='pauseReplay(this)'>Pause</button> ")
                .append("<button type='button' onclick='playReplay(this)'>Replay</button>");
        }
        return card.append(" <a href='").append(path).append("' download>Download</a><br>")
            .append("<img class='evidence' src='").append(path).append("' data-src='")
            .append(path).append("' alt='").append(title).append("'></details>").toString();
    }

    /** Format one result label for the report. */
    private String statusBadge(String status) {
        return "<b class='" + escape(status.replace(' ', '_')) + "'>" + escape(status) + "</b>";
    }

    /** Escape dynamic text before inserting it into HTML. */
    private String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;")
            .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    /** Fill the HTML template, write the result counts and optionally open the report. */
    private void writeReport(String cards, int passed, int failed, int skipped) {
        try {
            Path folder = Path.of("target", "flm-report");
            Files.createDirectories(folder);
            Path report = folder.resolve("index.html").toAbsolutePath();
            String page = loadTemplate()
                .replace("{{generatedAt}}", Instant.now().toString())
                .replace("{{passed}}", Integer.toString(passed))
                .replace("{{failed}}", Integer.toString(failed))
                .replace("{{skipped}}", Integer.toString(skipped))
                .replace("{{testCards}}", cards);
            Files.writeString(report, page);
            String summary = "{\"framework\":\"Selenium WebDriver with Java + TestNG\",\"passed\":" + passed
                + ",\"failed\":" + failed + ",\"skipped\":" + skipped + "}\n";
            Files.writeString(folder.resolve("run-summary.json"), summary);
            System.out.println("[REPORT] " + report.toUri());
            openReportIfRequested(report);
        } catch (IOException unavailableFile) {
            throw new AssertionError("HTML_REPORT_WRITE_FAILED");
        }
    }

    /** Read the report layout from the test resources folder. */
    private String loadTemplate() throws IOException {
        try (InputStream input = getClass().getResourceAsStream("/report-template.html")) {
            if (input == null) {
                throw new IOException("REPORT_TEMPLATE_MISSING");
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** Open the report after a local run unless automatic opening was disabled. */
    private void openReportIfRequested(Path report) {
        TestConfig config = new TestConfig();
        if ("true".equalsIgnoreCase(config.env("CI")) || "false".equalsIgnoreCase(config.env("FLM_OPEN_REPORT"))) {
            return;
        }
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(report.toUri());
            } else {
                System.out.println("[REPORT] Open the HTML file above to view results.");
            }
        } catch (Exception unavailableBrowser) {
            System.out.println("[REPORT] Automatic opening unavailable; open the HTML file above.");
        }
    }
}
