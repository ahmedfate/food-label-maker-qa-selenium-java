# Food Label Maker — Selenium WebDriver with Java

QA assessment automation by Ahmed Mohamed Reda. Selenium Java matches my practical experience and is an allowed assessment option. Maven, TestNG and Page Objects separate configuration, browser interactions and test assertions.

## Execution status

A real headless Chrome 158 run on 27 November 2026 produced **2 passed, 0 failed, 0 skipped** using JDK 21 with source compiled for Java 17. It validated the public sign-in controls and authenticated scenarios 1–6: direct login, fixture cleanup, three ingredient additions, the demo popup threshold, persisted quantity editing, and final cleanup verified after reload. The HTML report was generated. This establishes one complete authenticated run; two consecutive complete authenticated runs and GitHub CI remain outstanding. Optional scenario 7 is deferred.

## Clone and run locally

For local IntelliJ runs, copy `flm.local.properties.example` to `flm.local.properties` in the project root and fill in credentials and the dedicated recipe URL privately. The real file is ignored by Git and loaded automatically from the working directory. Use plain Java properties without surrounding quotes. Environment variables override local values, and CI ignores the local file entirely. With `FLM_RUN_AUTH=true`, missing credentials or recipe configuration fail the test rather than skip it. Set the IntelliJ Run Configuration working directory to the project root.

Requirements: JDK 17 or later, Google Chrome, and network access for the first Maven Wrapper/dependency/driver download. Maven and driver versions are managed by the wrapper and Selenium Manager. Dependencies are pinned in `pom.xml` (Selenium 4.54.0 and TestNG 7.11.0).

Clone this public repository and open its root:

```sh
git clone https://github.com/ahmedfate/food-label-maker-qa-selenium-java.git
cd food-label-maker-qa-selenium-java
```

Windows PowerShell:

```powershell
$env:FLM_RUN_AUTH = 'false'
.\mvnw.cmd --batch-mode --no-transfer-progress test
Start-Process .\target\flm-report\index.html
```

Linux/macOS:

```sh
chmod +x mvnw
FLM_RUN_AUTH=false ./mvnw --batch-mode --no-transfer-progress test
```

This default run checks only the public page and reports the authenticated test as **skipped**. It is useful to check local Java/browser setup before configuring login.

For the complete journey, set process environment variables `FLM_EMAIL` and `FLM_PASSWORD` privately to supported Food Label Maker email/password credentials. Google SSO automation is not implemented. Do not commit credentials. `.env.example` documents settings; it is not automatically loaded.

```powershell
# Set FLM_EMAIL and FLM_PASSWORD privately before running.
$env:FLM_RUN_AUTH = 'true'
$env:FLM_RECIPE_URL = 'https://app.foodlabelmaker.com/recipes/YOUR_RECIPE_ID/label/builder'
$env:FLM_RECIPE_NAME = 'FLM Reuse'
$env:FLM_HEADLESS = 'false' # Use true for headless execution.
.\mvnw.cmd --batch-mode --no-transfer-progress test
```

Replace `YOUR_RECIPE_ID` with the numeric ID of one owned, dedicated test recipe. The default expected recipe name is **FLM Reuse**; `FLM_RECIPE_NAME` can change it. The suite does not create or delete recipes. Do not use a customer recipe or a sample marked `[DEMO]`.

Optional settings in `.env.example` select a Chrome binary/compatible driver and wait limits. The viewport is 1440 × 1000. Fresh browsers are used without saving or importing authentication state.

## Test design and scenarios

`src/test/java/com/ahmedreda/flm/` contains `config`, `model`, `pages`, `support`, `reporting` and `tests`. `testng.xml` runs tests serially with a custom HTML reporter. The threshold flow is one dependent journey from zero to three ingredients; it has no automatic retry against the live service.

| Scenario | Implementation |
|---|---|
| 1. Login | `LoginPage.login`; credentials from environment |
| 2. Reuse one recipe | URL/name validation, sample rejection and fixture inventory check |
| 3. Add three allergenic ingredients | Exact search result selection, quantity and unit assertions |
| 4. Demo threshold | Popup absent at one/two; exact headline at three |
| 5. Continue the demo | Close with **Continue Demo Recipe**, inspect search/edit controls, change almonds to 26 g, save/reload and verify persistence |
| 6. Cleanup | Remove suite ingredient lines, save, reload and assert an empty recipe; attempted in `finally` after preflight |
| 7. Optional allergen map/market | Deferred |

The exact headline is:

> You are using the free demo version, Subscribe to unlock your recipe and create many more!

The suite never clicks Subscribe. If the third-ingredient popup interrupts quantity editing, its headline is checked and the popup closed before completing that row.

Fixture data:

| Ingredient | Source ID / search code | Quantity |
|---|---|---|
| Wheat flour, whole-grain | 1382 / 20080 | 100 g |
| Milk, whole, 3.25% milkfat, without added vitamin A and vitamin D | 4706 / 1211 | 50 g |
| Nuts, almonds | 3056 / 12061 | 25 g |

Only an empty recipe or recognized suite fixture IDs without duplicates passes preflight. Unknown ingredients stop execution before automatic removal. Recovery and final cleanup remove only these fixture lines. A cleanup failure fails the test and requires inspection before rerunning. The account's ownership is a setup prerequisite; the name/inventory checks do not independently prove ownership.

## Locators and waits

Page Objects use observed placeholders, exact button/result text, ingredient source IDs, row-scoped amount-input IDs, `.selected-unit` and row action menus. There are no generated `data-v-*` selectors, screen coordinates, implicit waits or `Thread.sleep` calls. `WebDriverWait` polls visible/readiness/save conditions. A configurable three-second negative observation window checks that the popup stays absent after the first two additions; it cannot prove absence indefinitely.

The authenticated Selenium run validated these selectors, deletion, popup timing, and save/reload assertions. Ingredient search retains hidden dropdown copies for older rows; result selection filters for one visible, enabled exact match and rejects multiple visible matches. Save/reload assertions distinguish persisted values from local input values.

## Reports and artifacts

Steps use business titles and expected outcomes in the console/HTML report; `FlmTests` explains why the demo limit, persistence check and cleanup exist. Start reading there, then follow `RecipePage` for the browser implementation.

The report embeds an actual browser recording as an animated GIF for passing and failing runs. A Selenium event listener samples screenshots after browser interactions, at most once every 0.8 seconds, on the same WebDriver thread. It captures the empty login page, pauses before email/password entry and submission, and resumes after successful sign-in. No values or command arguments are logged. It then follows recipe search, additions, popup handling, editing and cleanup. This is a sampled browser replay, not an MP4 or guaranteed continuous real-time video. GIF playback uses 0.8 seconds per frame.

Up to 240 compressed frames are retained in memory. On failure the current viewport PNG and the replay up to that point are saved before cleanup changes the page. Cleanup failures receive separate evidence. On success the complete retained replay is still attached so users can inspect the real run without forcing a failure. Very long runs retain only the most recent 240 frames. Set `FLM_FAILURE_GIF=false` to disable capture. Recording failures never replace the business assertion.

Open **Browser recording and evidence** in a test card to view or download the GIF/PNG. Pause/Replay controls are provided; browsers that restrict canvas access for local files can still open/download the GIF. Generated evidence stays under ignored `target/flm-report/`; it can include test recipe data and should be reviewed before sharing. The old synthetic example containing "no real account" was an encoder test fixture, not a recording of the real site. Use the latest report in the actual project for real browser recordings. This is the standalone project report, not an Allure/SHAFT installation.

The HTML report is registered on `FlmTests`, so it is generated from IntelliJ class/method runs, `testng.xml`, and Maven. Local runs attempt to open `target/flm-report/index.html` in the default browser; set process environment variable `FLM_OPEN_REPORT=false` to disable this. CI only writes the report. The console prints the report URI and step names.

The report lists each selected test with PASS/FAIL/SKIP, duration, and its executed action steps. A step covers the operations until the next step begins; a caught failure marks the active step as failed. Steps following a failure may be cleanup or diagnostic actions. Skipped journeys show a reason without claiming execution. Raw authentication exceptions are not included.

Each run writes `target/flm-report/index.html`, `run-summary.json` and named-action JSON under `traces/`. This is a custom chronological action log, **not** a replayable browser/protocol trace. It excludes cookies, request/response bodies and DOM dumps. Eligible failures produce screenshots after authentication and before cleanup; cleanup failures receive a separate screenshot. Credential-entry screenshots and original authentication exceptions are suppressed; the empty login form may appear in the browser replay. Review post-login screenshots before sharing, since they can contain recipe details.

Generated `target/`, local caches, `.env` and authentication files are ignored by Git. CI retains only `target/flm-report/`, rather than raw Surefire logs.

## GitHub Actions

`.github/workflows/selenium.yml` has **workflow_dispatch only**. It does not run on push, pull request or a schedule. Configure repository secrets `FLM_EMAIL`, `FLM_PASSWORD`, `FLM_RECIPE_URL` and, optionally, repository variable `FLM_RECIPE_NAME`. Run the workflow manually against the owned demo recipe. It uses JDK 17/headless Chrome, serial account concurrency and seven-day artifact retention. Missing authenticated configuration fails CI instead of returning a green skip. GitHub CI has not yet been executed.

## Remaining validation / more time

1. Repeat the complete authenticated journey to extend the single-run validation evidence.
2. Demonstrate two consecutive runs that both start and finish with an empty dedicated recipe.
3. Add optional allergen map/market checks with reviewed expected tokens.
4. Add richer sanitized debugging only after verifying that session data cannot reach shared artifacts.

AI assisted implementation and documentation. I must review, execute and own the delivered behavior; the completed authenticated run and remaining validation limits are identified above.
