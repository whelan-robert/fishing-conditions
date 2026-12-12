#!/usr/bin/env bash
set -euo pipefail

KEYSTORE_PATH="${1:-$HOME/.keystores/fishing-conditions-upload.jks}"
KEY_ALIAS="${2:-fishing-conditions-upload}"

if ! command -v keytool >/dev/null 2>&1; then
  echo "Error: keytool not found. Install JDK 17+ and ensure JAVA_HOME/bin is on PATH." >&2
  exit 1
fi

if [ -e "$KEYSTORE_PATH" ]; then
  echo "Refusing to overwrite existing keystore at $KEYSTORE_PATH" >&2
  exit 1
fi

mkdir -p "$(dirname "$KEYSTORE_PATH")"
chmod 700 "$(dirname "$KEYSTORE_PATH")"

echo "Creating PKCS12 upload keystore at: $KEYSTORE_PATH (alias: $KEY_ALIAS)"
keytool -genkeypair -v \
  -storetype PKCS12 \
  -keystore "$KEYSTORE_PATH" \
  -alias "$KEY_ALIAS" \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000

chmod 600 "$KEYSTORE_PATH"

cat <<EOF

Keystore generated at:
  $KEYSTORE_PATH

Next steps:
1. Back up this keystore and its passwords in a password manager (keep it OUT of git).
2. Encode it for GitHub Actions secret ANDROID_KEYSTORE_BASE64:
     base64 -i "$KEYSTORE_PATH" | pbcopy
3. Configure repository secrets ANDROID_KEYSTORE_BASE64, ANDROID_KEYSTORE_PASSWORD,
   ANDROID_KEY_ALIAS ($KEY_ALIAS), and ANDROID_KEY_PASSWORD.
EOF
