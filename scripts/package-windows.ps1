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

# The Hub address a freshly installed till talks to.
#
# Without this the packaged app has no server URL at all and refuses to start with "No server URL
# configured" - the installer/ scripts set it, these did not, so every CI-built installer shipped
# unable to connect. It is only a default: MYSPAZAPOS_SERVER_URL, -Dmyspazapos.server.url or the
# settings screen all override it per machine.
$ServerUrl = if ($env:MYSPAZAPOS_PACKAGE_SERVER_URL) { $env:MYSPAZAPOS_PACKAGE_SERVER_URL } else { "https://myspazapos.co.za/api/desktop" }

Set-Location $Root

if (-not (Get-Command jpackage -ErrorAction SilentlyContinue)) {
    throw "jpackage not found. Install JDK 25 LTS and put its bin on PATH."
}
if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    throw "mvn not found. Install Maven and put it on PATH."
}

Write-Host "==> Building shaded jar"
if ($MvnArgs) { mvn $MvnArgs -B -q clean package } else { mvn -B -q clean package }
if ($LASTEXITCODE -ne 0) { throw "mvn package failed" }

Write-Host "==> Staging application jar"
# Resolve the shaded jar instead of hardcoding a name, which went stale the moment pom.xml's
# version changed from 1.0-SNAPSHOT to 1.0.0.
$jar = Get-ChildItem (Join-Path $Root "target") -Filter "$AppName-*.jar" |
    Where-Object {
        $_.Name -notlike "original-*" -and
        $_.Name -notlike "*-sources.jar" -and
        $_.Name -notlike "*-javadoc.jar"
    } |
    Select-Object -First 1
if (-not $jar) { throw "No shaded jar in $Root\target - did mvn package run?" }
Write-Host "    using $($jar.Name)"
if (Test-Path $Stage) { Remove-Item -Recurse -Force $Stage }
New-Item -ItemType Directory -Path $Stage | Out-Null
Copy-Item $jar.FullName (Join-Path $Stage "$AppName.jar")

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
    "--java-options", "-Dfile.encoding=UTF-8",
    "--java-options", "-Dmyspazapos.server.default=$ServerUrl"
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

    # jpackage names this "$AppName-$Version.msi". The Hub download page publishes a fixed
    # filename, so normalise here rather than in CI - a local build then produces the same name a
    # release does, and the two cannot drift.
    $produced = Join-Path $Dist "$AppName-$Version.msi"
    $wanted   = Join-Path $Dist "myspazapos_${Version}_win64.msi"
    if ((Test-Path $produced) -and -not (Test-Path $wanted)) {
        Move-Item $produced $wanted
    }
}

Write-Host ""
Write-Host "This build points at: $ServerUrl"
Write-Host "Override per machine with MYSPAZAPOS_SERVER_URL."
Write-Host ""
Write-Host "Done. Artifacts in $Dist :"
Get-ChildItem $Dist | Select-Object Name, Length | Format-Table -AutoSize
