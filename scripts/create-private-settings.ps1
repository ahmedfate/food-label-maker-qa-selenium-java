$ErrorActionPreference = 'Stop'
# Maintainer-only preparation. Recipients only copy the resulting folder and run the tests.
# Pass secrets through the child process environment, never command-line arguments or plaintext files.
foreach ($taskName in @('FLM_EMAIL','FLM_PASSWORD','FLM_RECIPE_URL','FLM_RECIPE_NAME')) {
    if ([string]::IsNullOrEmpty([Environment]::GetEnvironmentVariable($taskName,'Process'))) {
        $taskValue = [Environment]::GetEnvironmentVariable($taskName,'User')
        if ($null -ne $taskValue) { [Environment]::SetEnvironmentVariable($taskName,$taskValue,'Process') }
    }
}
$taskRoot = Split-Path $PSScriptRoot -Parent
$taskSource = Join-Path $taskRoot 'src\test\java\com\ahmedreda\flm\config\PrivateSettings.java'
& java --source 17 $taskSource create (Join-Path $taskRoot '.flm-private')
exit $LASTEXITCODE
