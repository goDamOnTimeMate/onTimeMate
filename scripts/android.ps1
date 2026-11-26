[CmdletBinding()]
param(
    [Parameter(Position = 0, ValueFromRemainingArguments)]
    [string[]] $Tasks = @(':app:assembleDebug', ':app:testDebugUnitTest', ':app:lintDebug')
)

$ErrorActionPreference = 'Stop'
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    if ($IsWindows) { & .\gradlew.bat @Tasks }
    else { & ./gradlew @Tasks }
    exit $LASTEXITCODE
} finally {
    Pop-Location
}
