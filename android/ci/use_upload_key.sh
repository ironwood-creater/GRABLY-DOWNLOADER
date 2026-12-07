#!/usr/bin/env bash
# Prepares the Google Play upload key from the repository's secrets for a release build in GitHub
# Actions (run from android/). Reads KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS and KEY_PASSWORD,
# checks it is the key Google Play has on file, and passes it to Gradle through $GITHUB_ENV.
# Without the secrets the release stays unsigned, or with --required the step fails.
set -u  # errors are checked one by one below, with a message for each
KEYSTORE_BASE64=${KEYSTORE_BASE64:-}
KEYSTORE_PASSWORD=${KEYSTORE_PASSWORD:-}
KEY_ALIAS=${KEY_ALIAS:-}
KEY_PASSWORD=${KEY_PASSWORD:-}

if [ -z "$KEYSTORE_BASE64" ] || [ -z "$KEYSTORE_PASSWORD" ] || [ -z "$KEY_ALIAS" ]; then
  if [ "${1:-}" = "--required" ]; then
    echo "::error title=Upload key::Add the upload key to the repository's secrets first (see android/README.md)."
    exit 1
  fi
  echo "No upload key in the repository's secrets, so the release is unsigned. See android/README.md." >> "$GITHUB_STEP_SUMMARY"
  exit 0
fi
# Forgive copy-and-paste extras: spaces, line breaks and quotes around the values
trim() { printf '%s' "$1" | tr -d '\r\n' | sed -e 's/^[[:space:]"]*//' -e 's/[[:space:]"]*$//'; }
printf '%s' "$KEYSTORE_BASE64" | tr -d ' \t\r\n"' > "$RUNNER_TEMP/upload.b64"
if ! base64 -d "$RUNNER_TEMP/upload.b64" > "$RUNNER_TEMP/upload.jks" 2>/dev/null || [ ! -s "$RUNNER_TEMP/upload.jks" ]; then
  echo "::error title=Upload key::The UPLOAD_KEYSTORE_BASE64 secret isn't valid. Paste the whole contents of grabbly-upload-key.base64.txt (one long line of letters and numbers) and nothing else."
  exit 1
fi
rm -f "$RUNNER_TEMP/upload.b64"
store_pw=$(trim "$KEYSTORE_PASSWORD")
alias=$(trim "$KEY_ALIAS")
key_pw=$(trim "${KEY_PASSWORD:-$KEYSTORE_PASSWORD}")
echo "::add-mask::$store_pw"
echo "::add-mask::$key_pw"
if ! keytool -list -keystore "$RUNNER_TEMP/upload.jks" -storepass "$store_pw" > /dev/null 2>&1; then
  echo "::error title=Upload key::The UPLOAD_KEYSTORE_PASSWORD secret doesn't open the key. Paste the password exactly as it is in SECRETS-FOR-GITHUB.txt."
  exit 1
fi
if ! keytool -list -keystore "$RUNNER_TEMP/upload.jks" -storepass "$store_pw" -alias "$alias" > /dev/null 2>&1; then
  echo "::error title=Upload key::The UPLOAD_KEY_ALIAS secret should be grabbly-upload."
  exit 1
fi
# The upload key Google Play has on file (its certificate is public). Another key would make
# Play refuse the bundle, so stop here instead.
# Its certificate is in ci/play-upload-certificate.pem.
expected="C4:49:CA:00:66:35:AB:1A:82:B0:24:F8:C8:75:6D:47:87:5E:87:10:6D:DF:3F:0C:58:2B:A6:66:0F:3E:63:A2"
fingerprint() { keytool -list -v -keystore "$RUNNER_TEMP/upload.jks" -storepass "$store_pw" -alias "$alias" | sed -n 's/^[[:space:]]*SHA256: //p' | head -1; }
actual=$(fingerprint)
if [ "$actual" != "$expected" ]; then
  owner=$(keytool -list -v -keystore "$RUNNER_TEMP/upload.jks" -storepass "$store_pw" -alias "$alias" | sed -n 's/^Owner: //p' | head -1)
  # An older copy of the key file (from before its certificate was renamed "Grabbly") holds the
  # same key with an earlier certificate. Put Play's certificate back on it. keytool refuses this
  # when the key itself is a different one.
  if printf 'yes\n' | keytool -importcert -noprompt -keystore "$RUNNER_TEMP/upload.jks" -storepass "$store_pw" -keypass "$key_pw" -alias "$alias" -file ci/play-upload-certificate.pem > "$RUNNER_TEMP/import.log" 2>&1; then
    actual=$(fingerprint)
    echo "The key file had an earlier certificate ($owner); Google Play's certificate was put back on the same key." >> "$GITHUB_STEP_SUMMARY"
  fi
  rm -f "$RUNNER_TEMP/import.log"
fi
if [ "$actual" != "$expected" ]; then
  echo "::error title=Upload key::This isn't the upload key Google Play knows: it's a different key ($owner, SHA-256 $actual). Play expects the key in grabbly-upload-key.jks (certificate CN=Grabbly, SHA-256 $expected)."
  exit 1
fi
{
  echo "GRABLY_KEYSTORE_FILE=$RUNNER_TEMP/upload.jks"
  echo "GRABLY_KEYSTORE_PASSWORD=$store_pw"
  echo "GRABLY_KEY_ALIAS=$alias"
  echo "GRABLY_KEY_PASSWORD=$key_pw"
} >> "$GITHUB_ENV"
echo "The release is signed with the upload key Google Play knows (SHA-256 $actual)." >> "$GITHUB_STEP_SUMMARY"
