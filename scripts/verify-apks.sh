#!/usr/bin/env bash
set -euo pipefail
tools="${ANDROID_HOME:?}/build-tools/35.0.0"
for module in parent child; do
    file="$module/build/outputs/apk/debug/$module-debug.apk"
    "$tools/apksigner" verify --verbose "$file"
    permissions=$("$tools/aapt" dump permissions "$file")
    echo "$permissions"
    if grep '^uses-permission:' <<< "$permissions" | grep -Ev "^uses-permission: name='(android.permission.(INTERNET|USE_BIOMETRIC|CAMERA|RECEIVE_BOOT_COMPLETED)|es.safephone.$module(\.lab)?.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION)'$"; then
        echo "Revisar permiso inesperado" >&2
        exit 1
    fi
    sha256sum "$file"
done
openssl dgst -sha256 -binary child/build/outputs/apk/debug/child-debug.apk | openssl base64 -A | tr '+/' '-_' | tr -d '='
echo
