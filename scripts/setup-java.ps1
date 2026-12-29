<#
.SYNOPSIS
    Configures Java 21 for the current PowerShell process without modifying global Windows settings.

.DESCRIPTION
    SpendWise requires Java 21 while preserving any existing system-wide Java 8 / Hadoop setup.
    Dot-source this script so JAVA_HOME and PATH updates persist in your current terminal session:

        . .\scripts\setup-java.ps1

    To override the JDK path for another developer machine:

        . .\scripts\setup-java.ps1 -JavaHome "D:\JDKs\jdk-21"

    Or via environment variable:

        $env:SPENDWISE_JAVA_HOME = "D:\JDKs\jdk-21"
        . .\scripts\setup-java.ps1

.PARAMETER JavaHome
    Path to the JDK 21 installation directory. Defaults to $env:SPENDWISE_JAVA_HOME if set,
    otherwise C:\Program Files\Java\jdk-21.0.12.1.
#>
[CmdletBinding()]
param(
    [Parameter(Position = 0)]
    [string]$JavaHome = $(
        if (-not [string]::IsNullOrWhiteSpace($env:SPENDWISE_JAVA_HOME)) {
            $env:SPENDWISE_JAVA_HOME
        } else {
            'C:\Program Files\Java\jdk-21.0.12.1'
        }
    )
)

$callerErrorActionPreference = $ErrorActionPreference
$ErrorActionPreference = 'Stop'

try {
# Check whether the script was dot-sourced; warn clearly if invoked normally.
if ($MyInvocation.InvocationName -ne '.') {
    Write-Warning "This script was not dot-sourced. To keep JAVA_HOME and PATH in your current PowerShell session, run: . .\scripts\setup-java.ps1"
}

$trimmedJavaHome = $JavaHome.TrimEnd('\', '/')
$javaBin = Join-Path $trimmedJavaHome 'bin'
$javaExe = Join-Path $javaBin 'java.exe'
$javacExe = Join-Path $javaBin 'javac.exe'

if (-not (Test-Path -LiteralPath $trimmedJavaHome -PathType Container)) {
    throw "JDK directory not found: '$trimmedJavaHome'. Pass a valid JDK 21 path using -JavaHome or set SPENDWISE_JAVA_HOME."
}

if (-not (Test-Path -LiteralPath $javaExe -PathType Leaf)) {
    throw "Missing java.exe at '$javaExe'. Ensure '$trimmedJavaHome' points to a complete JDK 21 installation."
}

if (-not (Test-Path -LiteralPath $javacExe -PathType Leaf)) {
    throw "Missing javac.exe at '$javacExe'. SpendWise requires a full JDK (not a JRE) with javac.exe."
}

# Update process-scoped JAVA_HOME only (never modifies User or Machine environment variables).
$env:JAVA_HOME = $trimmedJavaHome

# Prepend JDK bin directory for the current process, avoiding duplicate entries.
$pathEntries = @($env:Path -split ';' | Where-Object {
    -not [string]::IsNullOrWhiteSpace($_) -and
    ($_.TrimEnd('\', '/') -ine $javaBin)
})
$env:Path = (@($javaBin) + $pathEntries) -join ';'

Write-Host "SpendWise process Java environment configured (global Windows variables untouched)." -ForegroundColor Green
Write-Host "  JAVA_HOME = $env:JAVA_HOME"

# Invoke native executables with Continue preference so PowerShell 5.1 does not
# throw on java.exe -version writing version info to stderr.
$previousErrorActionPreference = $ErrorActionPreference
try {
    $ErrorActionPreference = 'Continue'
    $javaVersionOutput = (& $javaExe -version 2>&1 | ForEach-Object { $_.ToString() }) -join ' | '
    $javaExitCode = $LASTEXITCODE
    $javacVersionOutput = (& $javacExe -version 2>&1 | ForEach-Object { $_.ToString() }) -join ' | '
    $javacExitCode = $LASTEXITCODE
} finally {
    $ErrorActionPreference = $previousErrorActionPreference
}

if ($javaExitCode -ne 0) {
    throw "Failed to execute '$javaExe -version' (exit code $javaExitCode)."
}
if ($javacExitCode -ne 0) {
    throw "Failed to execute '$javacExe -version' (exit code $javacExitCode)."
}

Write-Host "  java      = $($javaVersionOutput.Trim())"
Write-Host "  javac     = $($javacVersionOutput.Trim())"

if ($javacVersionOutput -notmatch 'javac\s+21\.') {
    Write-Warning "Detected compiler is not Java 21. SpendWise targets JDK 21 LTS."
}
} finally {
    $ErrorActionPreference = $callerErrorActionPreference
}
