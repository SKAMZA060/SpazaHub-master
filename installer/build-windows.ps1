# Builds the Windows installer for the MySpazaPOS till.
#
# Produces:
#   dist\installer\MySpazaPOS-<version>.exe    an installer a shop can double-click
#   dist\app-image\MySpazaPOS\                 a portable folder that needs no install
#
# MUST be run on Windows. jpackage builds installers with the native tooling of the machine it runs
# on - it cannot cross-build. A .deb cannot be produced here and an .exe cannot be produced on Linux.
#
# Requires: JDK 25 LTS on PATH, and WiX Toolset 3.x for the .exe (jpackage uses it to build
# the MSI it wraps). Without WiX, pass -Portable to build only the app image.
#
# Usage, from the repository root:
#   powershell -ExecutionPolicy Bypass -File installer\build-windows.ps1
#   powershell -ExecutionPolicy Bypass -File installer\build-windows.ps1 -Portable

param(
    [switch]$Portable,
    [switch]$SkipTests
)

$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")

function Say($message) { Write-Host "`n==> $message" -ForegroundColor Green }
function Die($message) { Write-Host "`nERROR: $message" -ForegroundColor Red; exit 1 }

$appName = "MySpazaPOS"
$mainClass = "com.myspazapos.pos.MySpazaPos"

# The address a fresh install talks to. A DEFAULT only: an operator's own config.properties and the
# MYSPAZAPOS_SERVER_URL environment variable both outrank it.
$serverUrl = if ($env:MYSPAZAPOS_PACKAGE_SERVER_URL) { $env:MYSPAZAPOS_PACKAGE_SERVER_URL } else { "https://myspazapos.co.za/api/desktop" }

[xml]$pom = Get-Content "pom.xml"
$version = $pom.project.version
$jar = "target\$appName-$version.jar"
$out = "dist"

if (-not (Get-Command jpackage -ErrorAction SilentlyContinue)) {
    Die "jpackage not found. Install JDK 25 LTS and put its bin folder on PATH."
}

Say "Building the application jar"
if ($SkipTests) {
    mvn -o -q clean package -DskipTests
} else {
    mvn -o -q clean package
}
if ($LASTEXITCODE -ne 0) { Die "the Maven build failed - fix that before packaging" }
if (-not (Test-Path $jar)) { Die "expected $jar but it is not there" }

Say "Trimming a Java runtime"
# A full JDK is not needed to run a Swing app. jlink produces a runtime with only the modules the
# till uses, which keeps the installer small enough to download on mobile data.
$modules = @(
    "java.base", "java.desktop", "java.logging", "java.naming", "java.net.http",
    "java.prefs", "java.scripting", "java.sql", "java.xml", "jdk.crypto.ec",
    "jdk.unsupported", "jdk.zipfs"
) -join ","
$runtime = Join-Path $out "runtime"
if (Test-Path $runtime) { Remove-Item $runtime -Recurse -Force }
jlink --add-modules $modules --strip-debug --no-header-files --no-man-pages `
      --compress=zip-6 --output $runtime
if ($LASTEXITCODE -ne 0) { Die "jlink failed" }

$commonArgs = @(
    "--name", $appName,
    "--app-version", $version,
    "--vendor", "Exceptionio (Pty) Ltd",
    "--description", "MySpazaPOS point of sale till",
    "--copyright", "Exceptionio (Pty) Ltd",
    "--input", "target",
    "--main-jar", (Split-Path $jar -Leaf),
    "--main-class", $mainClass,
    "--icon", "installer\icons\myspazapos.ico",
    "--runtime-image", $runtime,
    "--win-menu",
    "--win-menu-group", "MySpazaPOS",
    "--win-shortcut",
    "--win-dir-chooser",
    "--win-per-user-install"
)

Say "Building the app image"
$appImage = Join-Path $out "app-image"
if (Test-Path $appImage) { Remove-Item $appImage -Recurse -Force }
New-Item -ItemType Directory -Force -Path $appImage | Out-Null
jpackage --type app-image @commonArgs --java-options "-Dmyspazapos.server.default=$serverUrl" --dest $appImage
if ($LASTEXITCODE -ne 0) { Die "jpackage failed (app-image)" }

if (-not $Portable) {
    if (-not (Get-Command candle -ErrorAction SilentlyContinue)) {
        Write-Host "`nWARNING: WiX Toolset not found, so no .exe installer was built." -ForegroundColor Yellow
        Write-Host "         Install WiX 3.x (https://wixtoolset.org) and re-run to get the .exe."
        Write-Host "         The portable build above works and needs no installation." -ForegroundColor Yellow
    } else {
        Say "Building the .exe installer"
        $installer = Join-Path $out "installer"
        if (Test-Path $installer) { Remove-Item $installer -Recurse -Force }
        New-Item -ItemType Directory -Force -Path $installer | Out-Null
        jpackage --type exe @commonArgs --java-options "-Dmyspazapos.server.default=$serverUrl" --dest $installer `
                 --win-upgrade-uuid "8f3c1e64-6b0a-4b7d-9f21-5d3a7c9e2b48"
        if ($LASTEXITCODE -ne 0) { Die "jpackage failed (exe)" }
    }
}

Say "Done"
Get-ChildItem -Recurse -Include *.exe, *.msi, $appName -Path $out -ErrorAction SilentlyContinue |
    Select-Object @{n='Size';e={"{0:N0} KB" -f ($_.Length/1KB)}}, FullName |
    Format-Table -AutoSize

Write-Host @"

Install by running the .exe, or run without installing:
  $appImage\$appName\$appName.exe

The till reads its server address from %USERPROFILE%\.myspazapos\config.properties,
the MYSPAZAPOS_SERVER_URL environment variable, or -Dmyspazapos.server.url.
Set that before the first run, or the app will stop and say so rather than guessing.
"@ -ForegroundColor Cyan
