# Food Label Maker - Selenium Java

Automated checks for the free-demo recipe workflow, using Selenium WebDriver, Java, TestNG and Page Objects.

## Requirements

- JDK 17 or newer and Google Chrome.
- Network access for the first Maven, dependency and driver downloads.
- A direct email/password test account and one dedicated, owned recipe. Tests sharing this recipe must run one at a time.

## Run in IntelliJ

1. Copy the privately supplied `.flm-private` folder beside `pom.xml`. Keep both `settings.enc` and `settings.key` inside it.
2. Open `pom.xml` as a Maven project and select the project JDK.
3. Run `FlmTests` or `testng.xml`, using the project root as the working directory.

The private folder enables the full journey and shows Chrome automatically. No credential prompts are needed. Keep this folder and its key outside GitHub and public downloads; anyone holding both files can use the account.

Process environment variables override the private folder. Remove stale `FLM_*` Run Configuration values when using the supplied folder. Environment-only setup is also supported: see [.env.example](.env.example). Without private account settings, only the public page check can run.

## Run from a terminal

```powershell
.\scripts\run-local.ps1
# Optional: hide Chrome and write the report without opening it.
.\scripts\run-local.ps1 -Headless -NoReport
# Optional: inspect the public sign-in form without logging in.
.\scripts\run-local.ps1 -PublicOnly
```

On Linux/macOS, copy the private folder into the project root, then run `chmod +x mvnw` and `./mvnw test`.

## Test scenarios

The authenticated journey performs these steps in order:

1. Open the sign-in page and log in with the configured test account.
2. Open the dedicated recipe, check its ingredients and remove recognized test leftovers.
3. Search for and select whole-grain wheat flour, whole milk and almonds. Save and verify 100 g, 50 g and 25 g respectively.
4. Check that the demo prompt stays absent at one and two ingredients, then verify its exact headline at three ingredients and choose Continue Demo Recipe.
5. Check that editing remains available, change almonds to 26 g, save and reload to verify all quantities.
6. Remove the test ingredients and verify an empty recipe after reload, including when a check fails.

The recipe defaults to the name `FLM Reuse`. Unknown or duplicate ingredients stop automatic changes. The suite reuses the recipe and never subscribes or deletes it. Optional allergen-panel and market-switching checks are outside this suite.

A separate public scenario checks the empty sign-in form without submitting credentials.

## Read the report

Open `target/flm-report/index.html` after a run. It contains the scenario name, numbered actions, expected results, PASS/FAIL/SKIP status and duration. Local runs open it automatically unless `FLM_OPEN_REPORT=false`.

Each ingredient has separate selection, save and verification steps. Browser GIFs show sampled screenshots from the actual run. Failures attach a screenshot and replay when available. Credential entry is excluded. Keep the complete report folder so its evidence links work.

## Edit the project

Start with [FlmTests.java](src/test/java/com/ahmedreda/flm/tests/FlmTests.java) for the scenario order. Page classes contain locators and browser actions; `Ingredient.java` contains the test foods and quantities. See [the editing guide](docs/EDITING.md) for the file map and report wording.

## Continuous integration

The GitHub Actions workflow runs manually. It requires private repository Secrets and uses headless Chrome with JDK 17. Reports are retained for seven days. Local validation completed with 2 passed, 0 failed and 0 skipped; the GitHub Actions workflow has not been executed.
