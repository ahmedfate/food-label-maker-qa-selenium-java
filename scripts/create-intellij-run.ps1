$ErrorActionPreference = 'Stop'
# Prepare a private TestNG run configuration; the Java code reads actual process environment variables.
$taskValues = [ordered]@{}
foreach ($taskName in @('FLM_EMAIL','FLM_PASSWORD','FLM_RECIPE_URL','FLM_RECIPE_NAME')) {
    $taskValue = [Environment]::GetEnvironmentVariable($taskName,'Process')
    if ([string]::IsNullOrWhiteSpace($taskValue)) { $taskValue = [Environment]::GetEnvironmentVariable($taskName,'User') }
    if ($taskName -ne 'FLM_RECIPE_NAME' -and [string]::IsNullOrWhiteSpace($taskValue)) {
        throw "Required private environment setting is missing: $taskName"
    }
    if (-not [string]::IsNullOrWhiteSpace($taskValue)) { $taskValues[$taskName] = $taskValue }
}
$taskValues['FLM_RUN_AUTH'] = 'true'
$taskValues['FLM_HEADLESS'] = 'false'
$taskValues['FLM_OPEN_REPORT'] = 'true'
$taskRoot = Split-Path $PSScriptRoot -Parent
$taskFolder = Join-Path $taskRoot '.idea\runConfigurations'
New-Item -ItemType Directory -Path $taskFolder -Force | Out-Null
$taskEnvXml = foreach ($taskName in $taskValues.Keys) {
    '      <env name="' + $taskName + '" value="' + [Security.SecurityElement]::Escape($taskValues[$taskName]) + '" />'
}
$taskTemplate = @'
<component name="ProjectRunConfigurationManager">
  <configuration default="false" name="FLM - Private local journey" type="TestNG" factoryName="TestNG">
    <module name="flm-selenium-assessment" />
    <option name="TEST_OBJECT" value="SUITE" />
    <option name="SUITE_NAME" value="$PROJECT_DIR$/testng.xml" />
    <option name="WORKING_DIRECTORY" value="$PROJECT_DIR$" />
    <envs>
__ENVIRONMENT__
    </envs>
    <method v="2" />
  </configuration>
</component>
'@
$taskText = $taskTemplate.Replace('__ENVIRONMENT__', ($taskEnvXml -join "`n"))
[IO.File]::WriteAllText((Join-Path $taskFolder 'FLM_Private.xml'), $taskText, [Text.UTF8Encoding]::new($false))
Write-Output 'Private IntelliJ run configuration created under .idea/runConfigurations. Keep it outside Git and public downloads.'
