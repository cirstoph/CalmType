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
if [[ ! -f keystore.properties ]]; then
  echo "keystore.properties missing: refusing to publish an unsigned release." >&2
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

./gradlew testRunTestsUnitTest assembleRelease

APK="app/build/outputs/apk/release/CalmType_${VERSION}-release.apk"
[[ -f "$APK" ]] || { echo "APK not found at $APK" >&2; exit 1; }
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
