package com.ahmedreda.flm.reporting;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import org.testng.*;
import org.testng.xml.XmlSuite;
import com.ahmedreda.flm.config.TestConfig;

public final class HtmlReport implements IReporter {
    private String html(String text) { return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;"); }
    @Override public void generateReport(List<XmlSuite> xml, List<ISuite> suites, String outputDirectory) {
        int passed = 0, failed = 0, skipped = 0;
        StringBuilder cards = new StringBuilder();
        for (ISuite suite : suites) for (ISuiteResult result : suite.getResults().values()) {
            ITestContext context = result.getTestContext();
            List<ITestResult> results = new ArrayList<>();
            results.addAll(context.getPassedTests().getAllResults());
            results.addAll(context.getFailedTests().getAllResults());
            results.addAll(context.getSkippedTests().getAllResults());
            results.sort(Comparator.comparingLong(ITestResult::getStartMillis));
            for (ITestResult r : results) {
                String status = r.getStatus() == ITestResult.SUCCESS ? "PASS" : r.getStatus() == ITestResult.SKIP ? "SKIP" : "FAIL";
                if (status.equals("PASS")) passed++; else if (status.equals("SKIP")) skipped++; else failed++;
                String scope = r.getMethod().getMethodName().equals("publicSignInControls") ? "Public page only; no login attempted" : "Authenticated recipe journey";
                cards.append("<section><header><h2>").append(html(r.getMethod().getMethodName())).append("</h2><b class='").append(status).append("'>").append(status).append("</b></header><p>").append(scope).append(" &middot; ").append(Math.max(0, r.getEndMillis()-r.getStartMillis())).append(" ms</p>");
                Object recorded = r.getAttribute("flm.steps");
                if (recorded instanceof List<?> steps && !steps.isEmpty()) {
                    cards.append("<table><thead><tr><th>Step</th><th>Result</th><th>Duration</th></tr></thead><tbody>");
                    for (Object item : steps) if (item instanceof RunArtifacts.Step step) {
                        cards.append("<tr><td>").append(html(step.name.replace('_', ' '))).append("</td><td><b class='").append(step.status).append("'>").append(step.status).append("</b></td><td>").append(step.durationMs).append(" ms</td></tr>");
                    }
                    cards.append("</tbody></table>");
                } else {
                    String reason = status.equals("SKIP") && r.getThrowable() instanceof SkipException && r.getThrowable().getMessage() != null && r.getThrowable().getMessage().startsWith("AUTHENTICATED_JOURNEY_NOT_REQUESTED")
                        ? "Not executed: FLM_RUN_AUTH is not true. Direct-login credentials and a dedicated recipe URL are required."
                        : status.equals("SKIP") ? "Not executed. Review test selection, dependencies and configuration."
                        : "No action steps recorded; the failure may have occurred before the browser journey started.";
                    cards.append("<p class='notice'>").append(reason).append("</p>");
                }
                if (status.equals("FAIL")) cards.append("<p class='notice'>See the failed step and sanitized action trace. Raw exceptions are omitted to avoid exposing credentials.</p>");
                cards.append("</section>");
            }
        }
        try {
            Path dir = Path.of("target", "flm-report"); Files.createDirectories(dir);
            Path report = dir.resolve("index.html").toAbsolutePath();
            String page = """
                <!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
                <title>FLM test report</title><style>
                body{font:16px/1.6 system-ui;background:#f3f5f7;color:#203047;max-width:1100px;margin:40px auto;padding:0 24px}
                h1{margin-bottom:0}h2{font-size:19px;margin:0}p{color:#526177}section{background:white;border:1px solid #dce2e9;border-radius:12px;padding:24px;margin:20px 0}
                header{display:flex;justify-content:space-between;gap:16px;align-items:center}.summary{font-size:22px;padding:20px;background:#203047;color:white;border-radius:12px}
                table{border-collapse:collapse;width:100%%}td,th{padding:12px;text-align:left;border-bottom:1px solid #e5e9ef}th{color:#526177;font-size:13px}
                b.PASS{color:#137447;background:#e1f6eb}b.FAIL{color:#b42318;background:#fee9e7}b.SKIP,b.INFO{color:#8a5700;background:#fff2d4}b{padding:3px 9px;border-radius:5px;font-size:13px}
                .notice{padding:12px;background:#fff8e8;border-left:3px solid #bd871b}a{color:#165da8}@media(max-width:600px){section{padding:14px}td,th{padding:8px}header{align-items:start;flex-wrap:wrap}}
                </style></head><body><h1>Food Label Maker</h1><p>Selenium + TestNG &middot; Generated %s</p>
                <div class="summary">%d passed &nbsp; / &nbsp; %d failed &nbsp; / &nbsp; %d skipped</div>
                <p>A public-page pass does not validate login or the recipe journey. Each step covers the actions up to the next step; skipped tests have no executed steps.</p>
                %s
                <p><a href="traces/">Action traces</a> &middot; Eligible failure screenshots are saved under screenshots/.</p></body></html>
                """.formatted(Instant.now(), passed, failed, skipped, cards);
            Files.writeString(report, page);
            Files.writeString(dir.resolve("run-summary.json"), "{\"framework\":\"Selenium WebDriver with Java + TestNG\",\"passed\":" + passed + ",\"failed\":" + failed + ",\"skipped\":" + skipped + "}\n");
            System.out.println("[REPORT] " + report.toUri());
            if (!"true".equalsIgnoreCase(System.getenv("CI")) && !"false".equalsIgnoreCase(new TestConfig().env("FLM_OPEN_REPORT"))) {
                try {
                    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) Desktop.getDesktop().browse(report.toUri());
                    else System.out.println("[REPORT] Open the HTML file above to view results.");
                } catch (Exception e) { System.out.println("[REPORT] Automatic opening unavailable; open the HTML file above."); }
            }
        } catch (IOException e) { throw new AssertionError("HTML_REPORT_WRITE_FAILED"); }
    }
}
