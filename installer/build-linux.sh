#!/usr/bin/env bash
#
# Builds an Ubuntu/Debian installer for the MySpazaPOS till.
#
# Produces two things:
#   dist/installer/MySpazaPOS-<version>.deb   a package a shop can double-click or `apt install`
#   dist/app-image/MySpazaPOS/                a self-contained folder that needs no install at all
#
# The app image is the fallback that matters: a shop whose machine will not let them install
# anything can still run the folder. Both carry their own trimmed Java runtime, so the till does not
# depend on whatever JDK happens to be on the machine - which for a spaza counter is usually none.
#
# Requires JDK 25 LTS on PATH (jpackage and jlink ship with it) plus dpkg-deb and fakeroot for the
# .deb. Run from the repository root:  ./installer/build-linux.sh

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

APP_NAME="MySpazaPOS"
MAIN_CLASS="com.myspazapos.pos.MySpazaPos"
VERSION="$(grep -m1 -oP '(?<=<version>)[^<]+' pom.xml)"

# The endpoint the client talks to. Every desktop controller is mapped under /api/desktop
# (DesktopAuthController adds /auth), so this is the base the ApiClient appends to.
# Baked as a JVM system property, which an operator can still override at run time with
# MYSPAZAPOS_SERVER_URL - the environment wins over this, by design.
SERVER_URL="${MYSPAZAPOS_PACKAGE_SERVER_URL:-https://myspazapos.co.za/api/desktop}"
JAR="target/${APP_NAME}-${VERSION}.jar"
OUT="dist"

say() { printf '\n\033[1;32m==> %s\033[0m\n' "$1"; }
die() { printf '\n\033[1;31mERROR: %s\033[0m\n' "$1" >&2; exit 1; }

command -v jpackage >/dev/null || die "jpackage not found. Install JDK 25 LTS."
command -v dpkg-deb >/dev/null || die "dpkg-deb not found. apt install dpkg-dev"

say "Building the application jar"
mvn -o -q clean package -DskipTests || die "the build failed - fix that before packaging"
[ -f "$JAR" ] || die "expected $JAR but it is not there"

say "Trimming a Java runtime (this is why the installer is ~50 MB rather than ~180 MB)"
# A full JDK is not needed to run a Swing app. jlink produces a runtime with just the modules the
# till actually uses, which keeps the download small enough for a shop on mobile data.
MODULES="java.base,java.desktop,java.logging,java.naming,java.net.http,java.prefs,java.scripting,java.sql,java.xml,jdk.crypto.ec,jdk.unsupported,jdk.zipfs"
RUNTIME="$OUT/runtime"
rm -rf "$RUNTIME"
jlink --add-modules "$MODULES" --strip-debug --no-header-files --no-man-pages \
      --compress=2 --output "$RUNTIME" || die "jlink failed"

say "Building the .deb"
rm -rf "$OUT/installer"
mkdir -p "$OUT/installer"
jpackage \
    --type deb \
    --name "$APP_NAME" \
    --app-version "$VERSION" \
    --vendor "Exceptionio (Pty) Ltd" \
    --description "MySpazaPOS point of sale till" \
    --copyright "Exceptionio (Pty) Ltd" \
    --input target \
    --main-jar "$(basename "$JAR")" \
    --main-class "$MAIN_CLASS" \
    --icon installer/icons/myspazapos.png \
    --runtime-image "$RUNTIME" \
    --java-options "-Dmyspazapos.server.default=$SERVER_URL" \
    --dest "$OUT/installer" \
    --linux-shortcut \
    --linux-menu-group "Office" \
    --linux-deb-maintainer "support@myspazapos.co.za" \
    || die "jpackage failed (deb)"

say "Building the no-install app image"
rm -rf "$OUT/app-image"
mkdir -p "$OUT/app-image"
jpackage \
    --type app-image \
    --name "$APP_NAME" \
    --app-version "$VERSION" \
    --vendor "Exceptionio (Pty) Ltd" \
    --input target \
    --main-jar "$(basename "$JAR")" \
    --main-class "$MAIN_CLASS" \
    --icon installer/icons/myspazapos.png \
    --runtime-image "$RUNTIME" \
    --java-options "-Dmyspazapos.server.default=$SERVER_URL" \
    --dest "$OUT/app-image" \
    || die "jpackage failed (app-image)"

say "Done"
ls -1sh "$OUT/installer/"* "$OUT/app-image" | sed 's/^/  /'
cat <<NOTE

Install with:      sudo apt install ./dist/installer/*.deb
Or run unpackaged: dist/app-image/MySpazaPOS/bin/MySpazaPOS

This build points at:  $SERVER_URL

Override it per machine with the MYSPAZAPOS_SERVER_URL environment variable, which
takes precedence over the baked value. The till also reads server.url from
~/.myspazapos/config.properties if neither is set.
NOTE
