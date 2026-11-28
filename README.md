# Food Label Maker — Selenium Java QA assessment

Selenium WebDriver + Java matches my practical experience and is explicitly allowed by the assessment. TestNG and Maven Wrapper run the suite; Page Objects isolate browser interactions from business assertions.

## Verified execution

Two consecutive Maven Wrapper runs of the authenticated recipe journey and public form check passed on Chrome 158 / Windows with JDK 21, compiled for Java 17: **2 passed, 0 failed, 0 skipped in each**. Both verified cleanup after reload. The final submission includes the actual run report under `selenium-report/`. See the run evidence for the current timestamp. GitHub CI status is documented separately; a local pass is not a CI pass.

## Setup and private environment

Requires JDK 17+, Google Chrome, and network access for initial Maven/dependency/driver downloads. Versions are pinned in `pom.xml` and `.mvn/wrapper/maven-wrapper.properties`.

```powershell
git clone https://github.com/ahmedfate/food-label-maker-qa-selenium-java.git
cd food-label-maker-qa-selenium-java
.\scripts\run-local.ps1
```

For a new reviewer or machine, first prepare a direct email/password test account and one empty, owned recipe named `FLM Reuse`. The launcher prompts for missing email, password and recipe URL before running Maven. Password input is hidden. Prompted values are passed to the test process for that run only; the launcher does not save them to files or Windows settings. Set `FLM_RECIPE_NAME` beforehand if your dedicated recipe has a different name. Downloading this repository does not provide an account or transfer another user's private settings.

Existing process settings take precedence; missing settings can also come from Windows User environment variables. For unattended execution, supply the private environment variables and use `.\scripts\run-local.ps1 -NonInteractive -Headless -NoReport`. Missing values fail before opening Chrome, with the variable names and setup instructions. `-PublicOnly` needs no account and intentionally skips login coverage.

The application reads **process environment variables only**. It does not read `.env` or properties files. No credentials belong in source, reports, recordings or Git history. `.env.example` lists names/placeholders only; it is documentation, not an auto-loaded file.

The launcher sets `FLM_RUN_AUTH=true` and shows Chrome by default. Direct IntelliJ/TestNG runs bypass the launcher and its prompts: supply `FLM_RUN_AUTH=true`, `FLM_EMAIL`, `FLM_PASSWORD` and `FLM_RECIPE_URL` through the Run Configuration environment, or restart IntelliJ after saving them as Windows User variables. Set `FLM_HEADLESS=false` to show Chrome. Use the project root as working directory. A Run Configuration environment value overrides an inherited value; remove stale overrides. Prompted launcher values do not configure later IntelliJ runs.

```powershell
# Complete journey, headless; report is written without opening a browser tab.
.\scripts\run-local.ps1 -Headless -NoReport
# Public-form check only; authenticated journey is intentionally skipped.
.\scripts\run-local.ps1 -PublicOnly
```

Linux/macOS or direct Maven:

```sh
# Privately supply FLM_EMAIL, FLM_PASSWORD and FLM_RECIPE_URL in the process environment first.
chmod +x mvnw
FLM_RUN_AUTH=true FLM_HEADLESS=true FLM_OPEN_REPORT=false ./mvnw --batch-mode --no-transfer-progress test
```

The recipe URL must be `https://app.foodlabelmaker.com/recipes/NUMERIC_ID/label/builder`. Prepare one empty, owned recipe named `FLM Reuse` (or set `FLM_RECIPE_NAME`). Do not use a customer recipe or a sample marked `[DEMO]`. This suite reuses the same recipe; it never creates/deletes recipes or clicks Subscribe. Direct email/password login is implemented; Google SSO is not.

`FLM_RUN_AUTH=true` makes missing login/recipe settings fail rather than skip. If omitted/false locally, the authenticated journey is skipped honestly. CI always requests the complete journey. Optional browser/driver paths, headless mode, wait limits and recording controls are documented in `.env.example`.

## Repository language

Source code, comments and documentation in this repository are English-only. Personal explanations are kept outside the repository.

## Reading and editing the code

See [the editing guide](docs/EDITING.md). Business actions use named methods, loops and centralized locators. Tests explicitly pass their report/recorder to BrowserFactory and LoginPage; there is no global recorder state. The report layout lives in `src/test/resources/report-template.html`.

## Business scenario and structure

Start with `tests/FlmTests.java`: comments explain the free-demo limit and cleanup. `pages/RecipePage.java` implements it; `reporting/BusinessSteps.java` supplies readable step titles and expected results. Tests run serially because the recipe is shared state.

| Required scenario | Check |
|---|---|
| 1. Login | Private environment credentials reach the recipe list; credential entry is excluded from recording. |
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
