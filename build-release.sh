#!/usr/bin/env bash
# Somnia signed release build (local only).
#
# The release keystore and its password live OUTSIDE this project in
# ~/.config/somnia-secrets/ (see KEYSTORE-NOTICE.md) so they can never
# be committed or zipped by accident. This script injects them as
# environment variables for Gradle (KEYSTORE_PATH / STORE_PASSWORD /
# KEY_PASSWORD, alias "upload") without printing any secret values.
set -euo pipefail

SECRETS_DIR="${SOMNIA_SECRETS_DIR:-$HOME/.config/somnia-secrets}"
KEYSTORE="$SECRETS_DIR/my-upload-key.jks"
PW_FILE="$SECRETS_DIR/release-password.txt"

for f in "$KEYSTORE" "$PW_FILE"; do
  if [ ! -f "$f" ]; then
    echo "Missing secret file: $f" >&2
    exit 1
  fi
done

export KEYSTORE_PATH="$KEYSTORE"

# Password file may hold either a bare password (used for both store
# and key) or KEY=VALUE lines (STORE_PASSWORD=... / KEY_PASSWORD=...).
if grep -q '=' "$PW_FILE"; then
  set -a
  # shellcheck disable=SC1090
  . "$PW_FILE"
  set +a
else
  PW="$(tr -d '\r\n' < "$PW_FILE")"
  export STORE_PASSWORD="$PW"
  export KEY_PASSWORD="$PW"
  unset PW
fi

cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}"
export ANDROID_HOME="${ANDROID_HOME:-/root/android-sdk}"

./gradlew :app:assembleRelease :app:bundleRelease --console=plain "$@"

echo
echo "Outputs:"
echo "  app/build/outputs/apk/release/app-release.apk"
echo "  app/build/outputs/bundle/release/app-release.aab"
