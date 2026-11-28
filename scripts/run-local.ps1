param([switch]$PublicOnly, [switch]$Headless, [switch]$NoReport, [switch]$NonInteractive)
$ErrorActionPreference = 'Stop'

if (-not $PublicOnly) {
    # Refresh settings saved before IntelliJ started. Explicit process values take precedence.
    foreach ($taskName in @('FLM_EMAIL','FLM_PASSWORD','FLM_RECIPE_URL','FLM_RECIPE_NAME')) {
        if ([string]::IsNullOrEmpty([Environment]::GetEnvironmentVariable($taskName,'Process'))) {
            $taskValue = [Environment]::GetEnvironmentVariable($taskName,'User')
            if ($null -ne $taskValue) { [Environment]::SetEnvironmentVariable($taskName,$taskValue,'Process') }
        }
    }

    $taskPrompts = [ordered]@{
        FLM_EMAIL = 'Test-account email'
        FLM_PASSWORD = 'Test-account password'
        FLM_RECIPE_URL = 'Dedicated owned recipe URL'
    }
    $taskMissing = @($taskPrompts.Keys | Where-Object {
        [string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($_,'Process'))
    })
    if ($taskMissing.Count -gt 0) {
        if ($NonInteractive -or $env:CI -eq 'true' -or [Console]::IsInputRedirected) {
            throw "Missing private settings: $($taskMissing -join ', '). Supply process environment variables or run this launcher in an interactive PowerShell terminal. No login was attempted."
        }
        Write-Host 'First-run setup: use a test account and an empty owned recipe named FLM Reuse.'
        Write-Host 'Set FLM_RECIPE_NAME beforehand if your dedicated recipe has a different name.'
        Write-Host 'Values entered here are used for this run only; they are not saved to files or Windows settings.'
        foreach ($taskName in $taskMissing) {
            if ($taskName -eq 'FLM_PASSWORD') {
                $taskSecret = Read-Host $taskPrompts[$taskName] -AsSecureString
                try { $taskValue = [System.Net.NetworkCredential]::new('', $taskSecret).Password }
                finally { $taskSecret.Dispose() }
            } else {
                $taskValue = Read-Host $taskPrompts[$taskName]
            }
            if ([string]::IsNullOrWhiteSpace($taskValue)) {
                throw "Required setting $taskName was empty. No login was attempted."
            }
            [Environment]::SetEnvironmentVariable($taskName,$taskValue,'Process')
            $taskValue = $null
        }
    }

    # Fail before opening Chrome if the supplied route is not a dedicated recipe builder.
    if ($env:FLM_RECIPE_URL -cnotmatch '^https://app\.foodlabelmaker\.com/recipes/[0-9]+/label/builder$') {
        throw 'FLM_RECIPE_URL must be https://app.foodlabelmaker.com/recipes/NUMERIC_ID/label/builder. No login was attempted.'
    }
}

$env:FLM_RUN_AUTH = if ($PublicOnly) { 'false' } else { 'true' }
$env:FLM_HEADLESS = if ($Headless) { 'true' } else { 'false' }
$env:FLM_OPEN_REPORT = if ($NoReport) { 'false' } else { 'true' }
Push-Location (Split-Path $PSScriptRoot -Parent)
try { & .\mvnw.cmd --batch-mode --no-transfer-progress test; $taskExit = $LASTEXITCODE }
finally { Pop-Location }
exit $taskExit
