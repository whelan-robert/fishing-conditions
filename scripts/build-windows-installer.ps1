$ErrorActionPreference = "Stop"

Write-Host "Checking Java toolchain..."
& java -version
if ($LASTEXITCODE -ne 0) {
    throw "JDK 17+ (including jpackage) must be installed and on PATH."
}

$repoRoot = Split-Path -Parent $PSScriptRoot
Push-Location $repoRoot
try {
    Write-Host "Building Windows installers (.msi and .exe)..."
    & .\gradlew.bat :desktopApp:packageMsi :desktopApp:packageExe --no-daemon
    if ($LASTEXITCODE -ne 0) {
        throw "Gradle Windows packaging failed with exit code $LASTEXITCODE"
    }

    Write-Host ""
    Write-Host "Generated Windows installers:"
    Get-ChildItem -Path "desktopApp\build\compose\binaries\main\msi", "desktopApp\build\compose\binaries\main\exe" -ErrorAction SilentlyContinue |
        ForEach-Object { Write-Host " - $($_.FullName)" }
} finally {
    Pop-Location
}
