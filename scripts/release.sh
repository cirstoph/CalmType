#!/usr/bin/env bash
set -euo pipefail

VERSION="${1:?usage: scripts/release.sh <version> [notes.md]}"
NOTES="${2:-}"
TAG="v$VERSION"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

GRADLE_VERSION="$(sed -n 's/^ *versionName *= *"\(.*\)".*/\1/p' app/build.gradle.kts)"
if [[ "$GRADLE_VERSION" != "$VERSION" ]]; then
  echo "versionName in app/build.gradle.kts is '$GRADLE_VERSION', expected '$VERSION'. Bump it first." >&2
  exit 1
fi
if [[ ! -s keystore.properties ]]; then
  echo "keystore.properties missing or empty: refusing to publish an unsigned release." >&2
  exit 1
fi
for key in storeFile storePassword keyAlias keyPassword; do
  if ! grep -Eq "^[[:space:]]*${key}[[:space:]]*=[[:space:]]*[^[:space:]]+" keystore.properties; then
    echo "keystore.properties is missing a non-empty '$key' entry." >&2
    exit 1
  fi
done
if ! gh auth status >/dev/null 2>&1; then
  echo "GitHub CLI is not authenticated; refusing to create a tag or release." >&2
  exit 1
fi
if ! gh repo view cirstoph/CalmType >/dev/null 2>&1; then
  echo "Cannot access cirstoph/CalmType with the current GitHub credentials." >&2
  exit 1
fi
if [[ -n "$(git status --porcelain)" ]]; then
  echo "Working tree not clean: commit or stash first." >&2
  exit 1
fi
if git rev-parse -q --verify "refs/tags/$TAG" >/dev/null; then
  echo "Tag $TAG already exists." >&2
  exit 1
fi

./gradlew testRunTestsUnitTest lintDebug assembleRelease

APK="app/build/outputs/apk/release/CalmType_${VERSION}-release.apk"
[[ -f "$APK" ]] || { echo "APK not found at $APK" >&2; exit 1; }
SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
APKSIGNER="$(command -v apksigner || true)"
if [[ -z "$APKSIGNER" && -n "$SDK_ROOT" && -d "$SDK_ROOT/build-tools" ]]; then
  APKSIGNER="$(find "$SDK_ROOT/build-tools" -type f -name apksigner | sort -V | tail -n 1)"
fi
if [[ -z "$APKSIGNER" ]]; then
  echo "apksigner not found; refusing to publish an unverified APK." >&2
  exit 1
fi
if ! "$APKSIGNER" verify --verbose "$APK" >/dev/null; then
  echo "APK signature verification failed; refusing to publish it." >&2
  exit 1
fi
(cd "$(dirname "$APK")" && sha256sum "$(basename "$APK")" > "$(basename "$APK").sha256")
SHA="$APK.sha256"

git tag -a "$TAG" -m "CalmType $VERSION"
git push origin "$TAG"

if [[ -n "$NOTES" ]]; then
  gh release create "$TAG" "$APK" "$SHA" --repo cirstoph/CalmType --title "CalmType $VERSION" --notes-file "$NOTES"
else
  gh release create "$TAG" "$APK" "$SHA" --repo cirstoph/CalmType --title "CalmType $VERSION" --generate-notes
fi

echo "Published $TAG with $(basename "$APK") and its .sha256"
