package com.ahmedreda.flm.reporting;

import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import org.testng.*;
import org.testng.xml.XmlSuite;

public final class HtmlReport implements IReporter {
    private String html(String text) { return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;"); }
    @Override public void generateReport(List<XmlSuite> xml, List<ISuite> suites, String outputDirectory) {
        int passed = 0, failed = 0, skipped = 0;
        StringBuilder rows = new StringBuilder();
        for (ISuite suite : suites) for (ISuiteResult result : suite.getResults().values()) {
            ITestContext context = result.getTestContext();
            List<ITestResult> results = new ArrayList<>();
            results.addAll(context.getPassedTests().getAllResults()); results.addAll(context.getFailedTests().getAllResults()); results.addAll(context.getSkippedTests().getAllResults());
            results.sort(Comparator.comparingLong(ITestResult::getStartMillis));
            for (ITestResult r : results) {
                String status = r.getStatus() == ITestResult.SUCCESS ? "PASS" : r.getStatus() == ITestResult.SKIP ? "SKIP" : "FAIL";
                if (status.equals("PASS")) passed++; else if (status.equals("SKIP")) skipped++; else failed++;
                String scope = r.getMethod().getMethodName().equals("publicSignInControls") ? "Public page only; no authentication" : "Authenticated scenarios 1-6";
                String note = status.equals("SKIP") ? "Not executed: authenticated run not requested; direct-login access required." : status.equals("FAIL") ? "Failed; see sanitized action trace and eligible screenshot. Raw exception text intentionally omitted." : "Assertions completed for the stated scope.";
                rows.append("<tr><td>").append(html(r.getMethod().getMethodName())).append("</td><td>").append(status).append("</td><td>").append(scope).append("</td><td>").append(r.getEndMillis()-r.getStartMillis()).append(" ms</td><td>").append(note).append("</td></tr>");
            }
        }
        try {
            Path dir = Path.of("target", "flm-report"); Files.createDirectories(dir);
            String page = "<!doctype html><html lang='en'><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>FLM Selenium Java run</title><style>body{font:16px/1.6 system-ui;max-width:1150px;margin:40px auto;padding:0 20px;color:#24342f}table{border-collapse:collapse;width:100%}td,th{border:1px solid #cdd8d0;padding:12px;text-align:left;vertical-align:top}th{background:#edf4ef}code{background:#edf4ef;padding:3px}</style><h1>Food Label Maker — Selenium Java</h1><p>Generated " + Instant.now() + "</p><p><strong>" + passed + " passed / " + failed + " failed / " + skipped + " skipped</strong></p><p>A public-page pass is not an authenticated journey pass. A skipped journey does not validate recipe mutations, popup threshold or cleanup.</p><table><thead><tr><th>Test</th><th>Status</th><th>Scope</th><th>Duration</th><th>Note</th></tr></thead><tbody>" + rows + "</tbody></table><p>Artifacts: <code>traces/</code> contains sanitized action JSON; screenshots, when eligible, are under <code>screenshots/</code>. No login screenshots or network/session capture.</p></html>";
            Files.writeString(dir.resolve("index.html"), page);
            Files.writeString(dir.resolve("run-summary.json"), "{\"framework\":\"Selenium WebDriver with Java + TestNG\",\"passed\":" + passed + ",\"failed\":" + failed + ",\"skipped\":" + skipped + "}\n");
        } catch (IOException e) { throw new AssertionError("HTML_REPORT_WRITE_FAILED"); }
    }
}
