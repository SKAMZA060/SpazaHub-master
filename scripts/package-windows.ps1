# ============================================================================
# Build the Windows deliverables: a portable app image and an .msi installer.
# ============================================================================
# Produces, in dist\:
#   MySpazaPOS\                       portable folder (run bin\MySpazaPOS.exe)
#   MySpazaPOS-<version>.msi          installer with Start-menu and desktop shortcuts
#
# Run this ON WINDOWS. jpackage cannot cross-build a Windows installer from Linux, and the
# .msi additionally needs the WiX Toolset (v3) on PATH. If WiX is missing the script still
# builds the portable app image and exits cleanly with a note.
#
#   winget install WiXToolset.WiXToolset
#   .\scripts\package-windows.ps1 -Version 1.0.0
# ============================================================================
param(
    [string]$Version = "1.0.0",
    # Pass "-o" to build offline from a warm local Maven repository.
    [string]$MvnArgs = ""
)

$ErrorActionPreference = "Stop"

$Root      = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$MainClass = "com.myspazapos.pos.MySpazaPos"
$AppName   = "MySpazaPOS"
$Stage     = Join-Path $Root "target\jpackage-input"
$Dist      = Join-Path $Root "dist"

Set-Location $Root

if (-not (Get-Command jpackage -ErrorAction SilentlyContinue)) {
    throw "jpackage not found. Install a JDK 17+ (JDK 21 recommended) and put its bin on PATH."
}
if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    throw "mvn not found. Install Maven and put it on PATH."
}

Write-Host "==> Building shaded jar"
if ($MvnArgs) { mvn $MvnArgs -B -q clean package } else { mvn -B -q clean package }
if ($LASTEXITCODE -ne 0) { throw "mvn package failed" }

Write-Host "==> Staging application jar"
if (Test-Path $Stage) { Remove-Item -Recurse -Force $Stage }
New-Item -ItemType Directory -Path $Stage | Out-Null
Copy-Item "$Root\target\$AppName-1.0-SNAPSHOT.jar" "$Stage\$AppName.jar"

if (Test-Path $Dist) { Remove-Item -Recurse -Force $Dist }
New-Item -ItemType Directory -Path $Dist | Out-Null

$common = @(
    "--name", $AppName,
    "--app-version", $Version,
    "--input", $Stage,
    "--main-jar", "$AppName.jar",
    "--main-class", $MainClass,
    "--icon", "$Root\packaging\icon.ico",
    "--description", "MySpazaPOS point-of-sale terminal",
    "--vendor", "MySpazaPOS",
    "--java-options", "-Xmx512m",
    "--java-options", "-Dfile.encoding=UTF-8"
)

Write-Host "==> Building portable app image"
& jpackage @common --type app-image --dest $Dist
if ($LASTEXITCODE -ne 0) { throw "jpackage app-image failed" }

$wix = Get-Command candle.exe -ErrorAction SilentlyContinue
if ($null -eq $wix) {
    Write-Warning "WiX Toolset (candle.exe) not found - skipping the .msi."
    Write-Warning "Install it with:  winget install WiXToolset.WiXToolset"
    Write-Warning "The portable app image in dist\$AppName still works."
} else {
    Write-Host "==> Building .msi"
    & jpackage @common --type msi `
        --dest $Dist `
        --win-shortcut `
        --win-menu `
        --win-dir-chooser `
        --win-per-user-install
    if ($LASTEXITCODE -ne 0) { throw "jpackage msi failed" }
}

Write-Host ""
Write-Host "Done. Artifacts in $Dist :"
Get-ChildItem $Dist | Select-Object Name, Length | Format-Table -AutoSize
