#!/usr/bin/env bash
# ============================================================================
# Build the Linux deliverables: a self-contained app image and a .deb installer.
# ============================================================================
# Produces, in dist/:
#   MySpazaPOS/                 portable app image (run ./bin/MySpazaPOS)
#   myspazapos_<version>_amd64.deb
#
# A Java runtime is bundled, so the shop PC does not need Java installed. Only the JDK that
# runs this script needs JDK 25 LTS, which includes jpackage and jlink locally -
# nothing is downloaded.
#
# Usage: ./scripts/package-linux.sh [version]
#        MVN_ARGS=-o ./scripts/package-linux.sh    (offline build)
# ============================================================================
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(cd "$HERE/.." && pwd)"
VERSION="${1:-1.0.0}"
MAIN_CLASS="com.myspazapos.pos.MySpazaPos"
APP_NAME="MySpazaPOS"

# The Hub address a freshly installed till talks to.
#
# Without this the packaged app has no server URL at all and refuses to start with "No server URL
# configured" - the installer/ scripts set it, these did not, so every CI-built installer shipped
# unable to connect. It is only a default: MYSPAZAPOS_SERVER_URL, -Dmyspazapos.server.url or the
# settings screen all override it per machine.
SERVER_URL="${MYSPAZAPOS_PACKAGE_SERVER_URL:-https://myspazapos.co.za/api/desktop}"
STAGE="$ROOT/target/jpackage-input"
DIST="$ROOT/dist"

cd "$ROOT"

command -v jpackage >/dev/null || { echo "jpackage not found (needs JDK 14+)"; exit 1; }

echo "==> Building shaded jar"
# shellcheck disable=SC2086
mvn ${MVN_ARGS:-} -B -q clean package

echo "==> Staging application jar"
# Resolve the shaded jar instead of hardcoding a name: this read "${APP_NAME}-1.0-SNAPSHOT.jar"
# long after pom.xml moved to 1.0.0, so the script failed on every clean build.
JAR="$(find "$ROOT/target" -maxdepth 1 -name "${APP_NAME}-*.jar" \
    ! -name 'original-*' ! -name '*-sources.jar' ! -name '*-javadoc.jar' | head -1)"
[ -n "$JAR" ] || { echo "No shaded jar in $ROOT/target - did mvn package run?"; exit 1; }
echo "    using $(basename "$JAR")"
rm -rf "$STAGE"
mkdir -p "$STAGE"
cp "$JAR" "$STAGE/${APP_NAME}.jar"

rm -rf "$DIST/$APP_NAME"
mkdir -p "$DIST"

COMMON=(
  --name "$APP_NAME"
  --app-version "$VERSION"
  --input "$STAGE"
  --main-jar "${APP_NAME}.jar"
  --main-class "$MAIN_CLASS"
  --icon "$ROOT/packaging/icon.png"
  --description "MySpazaPOS point-of-sale terminal"
  --vendor "MySpazaPOS"
  --java-options "-Xmx512m"
  --java-options "-Dfile.encoding=UTF-8"
  --java-options "-Dmyspazapos.server.default=$SERVER_URL"
)

echo "==> Building app image"
jpackage "${COMMON[@]}" --type app-image --dest "$DIST"

echo "==> Building .deb"
jpackage "${COMMON[@]}" --type deb \
  --dest "$DIST" \
  --linux-shortcut \
  --linux-menu-group "Office" \
  --linux-deb-maintainer "support@myspazapos.co.za"

echo
echo "This build points at: $SERVER_URL"
echo "Override per machine with MYSPAZAPOS_SERVER_URL."
echo
echo "Done. Artifacts in $DIST:"
ls -1sh "$DIST"
