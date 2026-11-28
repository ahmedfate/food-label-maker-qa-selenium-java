# Food Label Maker — Selenium Java QA assessment

Selenium WebDriver + Java matches my practical experience and is explicitly allowed by the assessment. TestNG and Maven Wrapper run the suite; Page Objects isolate browser interactions from business assertions.

## Verified execution

The latest Maven Wrapper run used the private encrypted bundle with every `FLM_*` process environment variable removed: **2 passed, 0 failed, 0 skipped**, including cleanup verified after reload. It ran on Windows with JDK 21, compiled for Java 17. Earlier consecutive environment-only runs also passed. Configuration checks covered wrong/missing keys, modified ciphertext, environment precedence and CI/public-only isolation. The final submission includes the actual browser report under `selenium-report/`. GitHub CI was not executed; this is a local result.

## Setup and private environment

Requires JDK 17+, Google Chrome, and network access for initial Maven/dependency/driver downloads. Versions are pinned in `pom.xml` and `.mvn/wrapper/maven-wrapper.properties`.

```powershell
git clone https://github.com/ahmedfate/food-label-maker-qa-selenium-java.git
cd food-label-maker-qa-selenium-java
.\scripts\run-local.ps1
```

For the privately prepared review bundle, copy the supplied `.flm-private` folder into the project root (beside `pom.xml`). It contains `settings.enc` and `settings.key`. Open the Maven project in IntelliJ and run `FlmTests` or `testng.xml` with the project root as working directory. No account prompts or environment-variable setup are needed; Chrome is visible and the complete authenticated journey is enabled automatically. JDK and Chrome remain prerequisites. Downloading GitHub alone does not provide the private folder or an account.

The folder is ignored by Git and excluded from public source archives. Its properties are encrypted with AES-256-GCM using a fresh random key and nonce; the key is a separate file. Both files are delivered privately. Anyone holding both files can decrypt/use the test account. Sending them together is a convenience, not protection against someone obtaining the complete package. Never upload either file to GitHub, CI artifacts or a public link. A missing key, wrong key or modified ciphertext fails before the authenticated browser journey starts.

Existing **process environment variables take precedence**, including explicitly empty/false values. Remove stale Run Configuration overrides when using the private folder. CI and explicit `FLM_RUN_AUTH=false` public-only runs ignore the private folder. Without a bundle, privately configure `FLM_RUN_AUTH=true`, `FLM_EMAIL`, `FLM_PASSWORD` and `FLM_RECIPE_URL`; set `FLM_HEADLESS=false` to see Chrome. The Windows launcher can also import existing Windows User account variables. Restart IntelliJ to inherit changes to Windows User variables. No plaintext `.env` or properties file is auto-loaded; `.env.example` documents variable names only.

Maintainers can create a new private folder from their existing private environment settings using `.\scripts\create-private-settings.ps1`. It uses JDK source-file mode, accepts no secrets on the command line, writes no plaintext credential file, and refuses to overwrite an existing key or data file. A direct email/password test account and one owned, dedicated recipe are required. Prepare one recipient package at a time; these tests share the same recipe and must not run concurrently against it.

```powershell
# Complete journey, headless; report is written without opening a browser tab.
.\scripts\run-local.ps1 -Headless -NoReport
# Public-form check only; authenticated journey is intentionally skipped.
.\scripts\run-local.ps1 -PublicOnly
```

Linux/macOS or direct Maven:

```sh
# Copy the privately supplied .flm-private folder into the project root first.
chmod +x mvnw
./mvnw --batch-mode --no-transfer-progress test
```

The recipe URL must be `https://app.foodlabelmaker.com/recipes/NUMERIC_ID/label/builder`. Prepare one empty, owned recipe named `FLM Reuse` (or set `FLM_RECIPE_NAME`). Do not use a customer recipe or a sample marked `[DEMO]`. This suite reuses the same recipe; it never creates/deletes recipes or clicks Subscribe. Direct email/password login is implemented; Google SSO is not.

The private bundle supplies `FLM_RUN_AUTH=true` and `FLM_HEADLESS=false` by default. Without a bundle or an explicit authenticated-run request, the authenticated test is skipped honestly. `FLM_RUN_AUTH=true` makes missing private settings fail rather than skip. CI always requests the complete journey using repository Secrets. Optional browser/driver paths, headless mode, wait limits and recording controls are documented in `.env.example`.

## Repository language

Source code, comments and documentation in this repository are English-only. Personal explanations are kept outside the repository.

## Reading and editing the code

See [the editing guide](docs/EDITING.md). Business actions use named methods, loops and centralized locators. Tests explicitly pass their report/recorder to BrowserFactory and LoginPage; there is no global recorder state. The report layout lives in `src/test/resources/report-template.html`.

## Business scenario and structure

Start with `tests/FlmTests.java`: comments explain the free-demo limit and cleanup. `pages/RecipePage.java` implements it; `reporting/BusinessSteps.java` supplies readable step titles and expected results. Tests run serially because the recipe is shared state.

| Required scenario | Check |
|---|---|
| 1. Login | Private bundle/environment credentials reach the recipe list; credential entry is excluded from recording. |
| 2. Reuse a recipe | Validate URL/name, reject sample pages and unknown/duplicate ingredient IDs. |
| 3. Add three allergenic foods | Whole-grain wheat flour 100 g, whole milk 50 g, almonds 25 g; verify exact result, amount and gram unit. |
| 4. Demo threshold | Observe prompt absence at counts 1/2, then verify the exact headline at count 3. |
| 5. Continue Demo | Close via Continue Demo Recipe; confirm search/edit controls, change almonds to 26 g, save/reload and verify all quantities. |
| 6. Cleanup | In `finally`, remove known fixture lines, save/reload and require zero ingredients. A cleanup failure fails the test. |
| 7. Optional allergen panel/market | Not implemented; explicitly deferred. |

Exact headline: **You are using the free demo version, Subscribe to unlock your recipe and create many more!**

Fixture source IDs/search codes: flour 1382/20080, milk 4706/1211, almonds 3056/12061. Recovery removes only those recognized fixtures, and refuses unknown/duplicate ingredients before mutation. Ownership is a setup prerequisite; name/inventory checks alone do not prove ownership.

Locators use exact fixture text/source IDs, row-scoped controls and stable visible labels. Search results must be visible and enabled because old rows retain hidden dropdown copies. Explicit waits poll conditions; there are no `Thread.sleep` calls or implicit waits. Prompt absence is observed over a configurable three-second window, not asserted for all future time. Reload checks distinguish persisted data from unsaved UI values. There is no automatic retry against the live service.

## Reports and failure investigation

Every selected test reports PASS/FAIL/SKIP, duration, business steps and expected outcomes in `target/flm-report/index.html`. The listener works from IntelliJ class/method runs, `testng.xml`, and Maven. Local runs attempt to open the HTML automatically; `FLM_OPEN_REPORT=false` disables opening. CI only writes files. The console prints the report URI.

A GIF records actual browser screenshots sampled after Selenium interactions, at most once every 0.8 seconds, plus step boundaries. It shows the empty login page, pauses throughout credential entry/submission, and resumes after successful sign-in and disappearance of the password field. This is a sampled GIF replay, not continuous MP4/real-time video. Playback is 0.8 seconds per frame; up to 240 recent compressed frames are retained. Set `FLM_FAILURE_GIF=false` to disable recording.

Passing runs retain the actual browser replay too. Failures attach a current PNG and the GIF before cleanup; cleanup failures receive separate evidence. Expand **Browser recording and evidence** to view/download them. Local-file browser restrictions can limit Pause; downloading the GIF remains available. Unique filenames prevent stale evidence from being attached to a new result. Recording is best effort and must not replace a business assertion.

Failure diagnostics retain the exception type and application method/line, but exclude raw exception messages, arguments, URLs and causes that could expose credentials. The HTML, console and action JSON identify the failed step; inspect its PNG/GIF for page context. The JSON under `traces/` is a sanitized action timeline, **not** a Playwright protocol/DOM/network trace. Selenium was selected deliberately; this distinction is explicit rather than claiming a native Playwright trace.

Generated reports and recordings can contain synthetic recipe details; review before sharing. Keep the complete report folder so relative GIF/PNG/trace links work. Never share private environment settings or raw authentication logs. The assessment's separate five-minute unedited candidate presentation is still required; a GIF does not replace it.

## Manual CI

`.github/workflows/selenium.yml` uses `workflow_dispatch` only: no push, PR or scheduled runs against production. It runs on Linux/JDK 17 with headless Chrome, serial account concurrency, and retains `target/flm-report/` for seven days even on failure. Repository Secrets `FLM_EMAIL`, `FLM_PASSWORD`, `FLM_RECIPE_URL` are required; optional repository variable `FLM_RECIPE_NAME` changes the name. Missing settings fail CI. Configure secrets privately; never commit them.

CI was deliberately not executed at the candidate's request. No credentials were uploaded to GitHub Secrets. The manual workflow is provided, but no Linux/JDK 17 CI success is claimed.

## Remaining scope

Optional allergen grouping/market switching and native browser protocol traces are not implemented. Broader market/layout coverage needs reviewed expected rules and a suitable account. Final candidate review, honest time, the five-minute presentation and a shared-folder link remain candidate-owned submission steps.

AI assisted implementation, documentation and debugging. I must understand, review and own the delivered behaviour; limitations and executed results are recorded explicitly.
