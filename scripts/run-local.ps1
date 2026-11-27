param([switch]$PublicOnly, [switch]$Headless, [switch]$NoReport)
$ErrorActionPreference = 'Stop'
# Windows user variables are inherited only when a program starts. Refresh this child process
# so Maven works immediately; restart IntelliJ to refresh its own environment.
foreach ($taskName in @('FLM_EMAIL','FLM_PASSWORD','FLM_RECIPE_URL','FLM_RECIPE_NAME')) {
    if ([string]::IsNullOrEmpty([Environment]::GetEnvironmentVariable($taskName,'Process'))) {
        $taskValue = [Environment]::GetEnvironmentVariable($taskName,'User')
        if ($null -ne $taskValue) { [Environment]::SetEnvironmentVariable($taskName,$taskValue,'Process') }
    }
}
$env:FLM_RUN_AUTH = if ($PublicOnly) { 'false' } else { 'true' }
$env:FLM_HEADLESS = if ($Headless) { 'true' } else { 'false' }
$env:FLM_OPEN_REPORT = if ($NoReport) { 'false' } else { 'true' }
Push-Location (Split-Path $PSScriptRoot -Parent)
try { & .\mvnw.cmd --batch-mode --no-transfer-progress test; $taskExit = $LASTEXITCODE }
finally { Pop-Location }
exit $taskExit
