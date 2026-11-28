param([switch]$PublicOnly, [switch]$Headless, [switch]$NoReport)
$ErrorActionPreference = 'Stop'
$taskRoot = Split-Path $PSScriptRoot -Parent

# Java reads the private bundle directly, including when IntelliJ runs the test class.
# Without a bundle, retain the environment-only setup for existing Windows users.
if (-not $PublicOnly -and -not (Test-Path -LiteralPath (Join-Path $taskRoot '.flm-private'))) {
    foreach ($taskName in @('FLM_EMAIL','FLM_PASSWORD','FLM_RECIPE_URL','FLM_RECIPE_NAME')) {
        if ([string]::IsNullOrEmpty([Environment]::GetEnvironmentVariable($taskName,'Process'))) {
            $taskValue = [Environment]::GetEnvironmentVariable($taskName,'User')
            if ($null -ne $taskValue) { [Environment]::SetEnvironmentVariable($taskName,$taskValue,'Process') }
        }
    }
    foreach ($taskName in @('FLM_EMAIL','FLM_PASSWORD','FLM_RECIPE_URL')) {
        if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($taskName,'Process'))) {
            throw 'Private account setup required: copy the privately supplied .flm-private folder to the project root, or supply FLM_EMAIL, FLM_PASSWORD and FLM_RECIPE_URL as environment variables.'
        }
    }
}
$env:FLM_RUN_AUTH = if ($PublicOnly) { 'false' } else { 'true' }
$env:FLM_HEADLESS = if ($Headless) { 'true' } else { 'false' }
$env:FLM_OPEN_REPORT = if ($NoReport) { 'false' } else { 'true' }
Push-Location $taskRoot
try { & .\mvnw.cmd --batch-mode --no-transfer-progress test; $taskExit = $LASTEXITCODE }
finally { Pop-Location }
exit $taskExit
