param([switch]$PublicOnly, [switch]$Headless, [switch]$NoReport)
$ErrorActionPreference = 'Stop'
# Refresh Windows User values for this process; Java reads process environment variables only.
if (-not $PublicOnly) {
    foreach ($taskName in @('FLM_EMAIL','FLM_PASSWORD','FLM_RECIPE_URL','FLM_RECIPE_NAME')) {
        if ([string]::IsNullOrEmpty([Environment]::GetEnvironmentVariable($taskName,'Process'))) {
            $taskValue = [Environment]::GetEnvironmentVariable($taskName,'User')
            if ($null -ne $taskValue) { [Environment]::SetEnvironmentVariable($taskName,$taskValue,'Process') }
        }
    }
    foreach ($taskName in @('FLM_EMAIL','FLM_PASSWORD','FLM_RECIPE_URL')) {
        if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($taskName,'Process'))) {
            throw 'Set FLM_EMAIL, FLM_PASSWORD and FLM_RECIPE_URL privately before running the authenticated journey.'
        }
    }
}
$env:FLM_RUN_AUTH = if ($PublicOnly) { 'false' } else { 'true' }
$env:FLM_HEADLESS = if ($Headless) { 'true' } else { 'false' }
$env:FLM_OPEN_REPORT = if ($NoReport) { 'false' } else { 'true' }
Push-Location (Split-Path $PSScriptRoot -Parent)
try { & .\mvnw.cmd --batch-mode --no-transfer-progress test; $taskExit = $LASTEXITCODE }
finally { Pop-Location }
exit $taskExit
