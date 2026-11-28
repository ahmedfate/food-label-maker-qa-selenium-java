# Reading and editing the suite

Start with `src/test/java/com/ahmedreda/flm/tests/FlmTests.java`. It describes the ordered business journey; Page Objects contain browser interactions and locators.

## Where to make changes

| Change | File |
|---|---|
| Business flow and step order | `tests/FlmTests.java` |
| Foods, source IDs, search codes and quantities | `model/Ingredient.java` |
| Post-popup edit quantity | `Ingredient.EDITED_ALMOND_AMOUNT` |
| Recipe locators, adding, saving and cleanup | `pages/RecipePage.java` |
| Sign-in locators and authentication | `pages/LoginPage.java` |
| Shared waits, clicks and text replacement | `pages/BasePage.java` |
| Environment settings and timeout defaults | `config/TestConfig.java` and `.env.example` |
| Encrypted private account bundle | `config/PrivateSettings.java` and `scripts/create-private-settings.ps1` |
| Chrome creation and page-load strategy | `support/BrowserFactory.java` |
| Step titles and expected outcomes | `reporting/BusinessSteps.java` |
| Report appearance and playback controls | `src/test/resources/report-template.html` |
| Converting TestNG results into HTML | `reporting/HtmlReport.java` |
| Recording lifecycle, screenshots and action timeline | `reporting/RunArtifacts.java` |
| GIF dimensions, frame limit and playback speed | Constants in `reporting/FailureGif.java` |
| Safe error descriptions | `reporting/SafeFailure.java` |

Java paths above are relative to `src/test/java/com/ahmedreda/flm/`.

## Business sequence

1. Open an isolated browser and sign in using process environment variables or the privately supplied encrypted bundle.
2. Open the dedicated owned recipe, reject unknown/duplicate ingredient rows, and recover known leftovers.
3. Add flour, milk and almonds; check quantities/units and prompt absence at counts one and two.
4. Verify the exact subscription prompt at count three and close it using Continue Demo Recipe.
5. Edit almonds, save/reload and verify the expected amounts persist.
6. In `finally`, remove only recognized fixture ingredients and verify an empty recipe after reload.

The recorder is passed explicitly to the browser and login page. Capture pauses before entering credentials and resumes only after successful login and disappearance of the password field.

## Locator conventions

- CSS placeholders identify user-facing inputs; `main table` scopes the recipe table.
- A row XPath uses the ingredient source ID so quantity/delete actions target the correct food.
- `starts-with(@id,'amount-input-')` uses the stable prefix instead of a generated full ID.
- `normalize-space(.)` tolerates whitespace in exact search-result text.
- Search results must be visible and enabled: older rows retain hidden dropdown copies.
- `wait.until(...)` polls readiness; it is not a fixed sleep. `BigDecimal` treats 100 and 100.00 as equal amounts.

## Preserve these safeguards

Keep credentials out of source and Git. Never commit `.flm-private/`, its encrypted data or its key. Environment settings override the local bundle; CI and explicit public-only runs ignore it. See the README for private delivery. Keep inventory validation and cleanup in `finally`; cleanup failure must fail the test. Never click Subscribe or replace explicit waits with `Thread.sleep`.

Quantity replacement sends selection, value and Tab in one keyboard command, avoiding a recording pause while the field is temporarily empty. `PageLoadStrategy.EAGER` waits for DOM readiness; Pages still wait for their actual controls.

Keep the edited almond quantity different from its starting quantity. Changing foods or units requires checking the actual source ID/result and UI behaviour; this suite currently checks grams and does not select a different unit.

Keep the five template placeholders when editing report HTML. Reload Maven in IntelliJ if it has not detected the resources directory. Run `.\scripts\run-local.ps1 -Headless -NoReport` and inspect `target/flm-report/index.html` before publishing changes.

GitHub Actions remains manual-only. A local test run does not push code or run CI.

## Write readable test steps

Use short comments above the action they explain. A Page method comment should say what the method does and whether it needs an open page, selected food or visible dialog. Keep locators in the Page class.

Code comments help someone reading the source. The report uses three explicit parts:

1. `@Test(description = "...")` names the scenario.
2. `artifacts.step("step_key")` starts a numbered report row before the action.
3. `BusinessSteps.describe` supplies the action title and expected result.

For example:

```java
// Open the sign-in page and wait for its fields.
artifacts.step("open_sign_in_page");
loginPage.open();
```

Start a new step before the next business action. A failed assertion marks the current step as FAIL. The ingredient loop records selection, saving and verification separately for each food. Keep expected quantities in `Ingredient.java` so the test and report use the same values.

## Prepare private account settings

The maintainer can run `scripts/create-private-settings.ps1` after supplying the account settings as process or Windows User environment variables. It creates the encrypted data and its separate key under `.flm-private/`, and refuses to overwrite an existing bundle. Deliver both files privately. Recipients copy that folder beside `pom.xml` and run the suite. Keep the entire folder out of Git, public ZIP files and CI artifacts.
