#!/usr/bin/env bash
# ============================================================================
# Build the Linux deliverables: a self-contained app image and a .deb installer.
# ============================================================================
# Produces, in dist/:
#   MySpazaPOS/                 portable app image (run ./bin/MySpazaPOS)
#   myspazapos_<version>_amd64.deb
#
# A Java runtime is bundled, so the shop PC does not need Java installed. Only the JDK that
# runs this script needs jpackage (JDK 14+), which every JDK 21 install includes locally -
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
STAGE="$ROOT/target/jpackage-input"
DIST="$ROOT/dist"

cd "$ROOT"

command -v jpackage >/dev/null || { echo "jpackage not found (needs JDK 14+)"; exit 1; }

echo "==> Building shaded jar"
# shellcheck disable=SC2086
mvn ${MVN_ARGS:-} -B -q clean package

echo "==> Staging application jar"
rm -rf "$STAGE"
mkdir -p "$STAGE"
cp "$ROOT/target/${APP_NAME}-1.0-SNAPSHOT.jar" "$STAGE/${APP_NAME}.jar"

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
echo "Done. Artifacts in $DIST:"
ls -1sh "$DIST"
