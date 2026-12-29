<#
.SYNOPSIS
    Loads environment variables from a local gitignored .env file into the current PowerShell process.

.DESCRIPTION
    Spring Boot does not automatically read .env files. Dot-source this script to load
    database and configuration variables into the current terminal session ONLY, without
    printing secret values or modifying global Windows environment variables:

        . .\scripts\load-env.ps1

    To specify a custom file:

        . .\scripts\load-env.ps1 -EnvFile ".\backend\.env.test"
#>
[CmdletBinding()]
param(
    [Parameter(Position = 0)]
    [string]$EnvFile = '.\backend\.env'
)

$previousErrorActionPreference = $ErrorActionPreference
$ErrorActionPreference = 'Stop'

try {
    if ($MyInvocation.InvocationName -ne '.') {
        Write-Warning "This script was not dot-sourced. To keep loaded variables in your current session, run: . .\scripts\load-env.ps1"
    }

    if (-not (Test-Path -LiteralPath $EnvFile -PathType Leaf)) {
        throw "Environment file not found: '$EnvFile'. Copy backend\.env.example to backend\.env and populate local values first."
    }

    $loadedCount = 0
    $loadedNames = @()

    Get-Content -LiteralPath $EnvFile | ForEach-Object {
        $line = $_.Trim()
        if ([string]::IsNullOrWhiteSpace($line) -or $line.StartsWith('#')) {
            return
        }

        $eqIndex = $line.IndexOf('=')
        if ($eqIndex -lt 1) {
            return
        }

        $name = $line.Substring(0, $eqIndex).Trim()
        $value = $line.Substring($eqIndex + 1).Trim()

        if (($value.StartsWith('"') -and $value.EndsWith('"') -and $value.Length -ge 2) -or
            ($value.StartsWith("'") -and $value.EndsWith("'") -and $value.Length -ge 2)) {
            $value = $value.Substring(1, $value.Length - 2)
        }

        if ($name -notmatch '^[A-Za-z_][A-Za-z0-9_]*$') {
            throw "Invalid environment variable name in '$EnvFile': '$name'."
        }

        [Environment]::SetEnvironmentVariable($name, $value, 'Process')
        $loadedNames += $name
        $loadedCount++
    }

    Write-Host "Loaded $loadedCount environment variable(s) from '$EnvFile' into current process (values hidden)." -ForegroundColor Green
    if ($loadedNames.Count -gt 0) {
        Write-Host "  Variables: $($loadedNames -join ', ')"
    }
} finally {
    $ErrorActionPreference = $previousErrorActionPreference
}
