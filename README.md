# Food Label Maker - Selenium Java

Automated checks for the free-demo recipe workflow, using Selenium WebDriver, Java, TestNG and Page Objects.

## Requirements

- JDK 17 or newer and Google Chrome.
- Network access for the first Maven, dependency and driver downloads.
- A direct email/password test account and one dedicated, owned recipe. Tests sharing this recipe must run one at a time.

## Why Selenium with Java

Selenium with Java matches my practical automation experience and allows me to build, debug and maintain the required flows efficiently. Page Objects separate browser actions from the scenario checks.

## Run in IntelliJ

1. Open `pom.xml` as a Maven project and select JDK 17 or newer.
2. Set `FLM_RUN_AUTH=true`, `FLM_EMAIL`, `FLM_PASSWORD` and `FLM_RECIPE_URL` in the TestNG Run Configuration environment. Set `FLM_HEADLESS=false` to show Chrome.
3. Run `FlmTests` or `testng.xml` with the project root as the working directory.

Java reads process environment variables only. No credential properties, encrypted bundles or `.env` files are loaded. Keep account values outside Git, reports and traces. [.env.example](.env.example) documents names, not actual credentials.

A privately supplied `.idea/runConfigurations/FLM_Private.xml` can provide the environment values automatically: select **FLM - Private local journey** in IntelliJ and press Run. This XML contains account values in plain text and must be delivered privately, never committed. Maintainers can prepare it with `scripts/create-intellij-run.ps1`. Restart IntelliJ after changing Windows User variables if you rely on inheritance instead. Explicit Run Configuration values override inherited values.

## Run from a terminal

```powershell
.\scripts\run-local.ps1
# Optional: hide Chrome and write the report without opening it.
.\scripts\run-local.ps1 -Headless -NoReport
# Optional: inspect the public sign-in form without logging in.
.\scripts\run-local.ps1 -PublicOnly
```

On Linux, supply the private environment variables first, then run `chmod +x mvnw` and `./mvnw test`.

## Test scenarios

The authenticated journey performs these steps in order:

1. Open the sign-in page and log in with the configured test account.
2. Open the dedicated recipe, check its ingredients and remove recognized test leftovers.
3. Search for and select whole-grain wheat flour, whole milk and almonds. Save and verify 100 g, 50 g and 25 g respectively.
4. Check that the demo prompt stays absent at one and two ingredients, then verify its exact headline at three ingredients and choose Continue Demo Recipe.
5. Check that editing remains available, change almonds to 26 g, save and reload to verify all quantities.
6. Remove the test ingredients and verify an empty recipe after reload, including when a check fails.

The recipe defaults to the name `FLM Reuse`. Unknown or duplicate ingredients stop automatic changes. The suite reuses the recipe and never subscribes or deletes it. Optional allergen-panel and market-switching checks are outside this suite.

The two test methods are:

- `shouldShowDemoPromptAndAllowEditing`: run the complete recipe workflow above.
- `shouldShowSignInForm`: check the empty sign-in form without submitting credentials.

Running the class runs both tests, each in its own browser. Run only `shouldShowDemoPromptAndAllowEditing` when you need just the full recipe journey.

## Read the report

Open `target/flm-report/index.html` after a run. It contains the actual TestNG result count, scenario names, a six-phase workflow summary, numbered actions, expected results and durations. Phase statuses are PASS, FAIL, NOT RUN or INCOMPLETE; phases are not counted as extra tests. Local runs open it automatically unless `FLM_OPEN_REPORT=false`.

Each ingredient has separate selection, save and verification steps. Browser GIFs show sampled screenshots from the actual run. Failures attach a screenshot and replay when available. Credential entry is excluded. Keep the complete report folder so its evidence links work. Download the Selenium diagnostic JSON for action timings, structural page states, filtered response status/route metadata and console severity counts. It excludes typed values, page text/HTML, headers, bodies, queries and raw console messages. Failure diagnostics are saved before cleanup. This is not a Playwright Trace Viewer archive or a complete network/DOM recording.

## Offline report and privacy checks

Run `./mvnw -Dflm.suite=testng-framework.xml test`, or `.\mvnw.cmd '-Dflm.suite=testng-framework.xml' test` in PowerShell, to check phase statuses, trace filtering, credential-capture suppression and environment-only configuration without contacting the live site. These framework checks are separate from the live TestNG journey count.

## Edit the project

Start with [FlmTests.java](src/test/java/com/ahmedreda/flm/tests/FlmTests.java) for the scenario order. Page classes contain locators and browser actions; `Ingredient.java` contains the test foods and quantities. See [the editing guide](docs/EDITING.md) for the file map and report wording.

## With more time

I would add the optional allergen-grouping and market-preview checks, then extend quantity, unit and browser coverage.

## Continuous integration

The GitHub Actions workflow runs manually. It requires private repository Secrets and uses headless Chrome with JDK 17. Reports are retained for seven days. Verified locally: 2 live tests passed with cleanup, and 6 offline framework checks passed. GitHub Actions execution is not verified yet; a local pass is not a CI pass.
