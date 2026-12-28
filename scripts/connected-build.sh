#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${TG_ID:?Set TG_ID from my.telegram.org}"
: "${TG_HASH:?Set TG_HASH from my.telegram.org}"
[[ $TG_ID =~ ^[1-9][0-9]*$ && $TG_HASH =~ ^[0-9a-fA-F]{32}$ ]] || { echo "Invalid application credentials" >&2; exit 1; }
src=${1:?Pass the TDLib Android tdlib/libs directory}
found=false
for abi in arm64-v8a armeabi-v7a x86_64 x86; do
    if [[ -f "$src/$abi/libtdjsonjava.so" ]]; then
        target="app/src/main/jniLibs/$abi"
        mkdir -p "$target"
        cp "$src/$abi/"*.so "$target/"
        found=true
    fi
done
if [[ $found != true ]]; then
    echo "Missing libtdjsonjava.so. Build TDLib using JSONJava." >&2
    exit 1
fi
./gradlew --no-configuration-cache :app:testDebugUnitTest :app:assembleDebug
unzip -Z1 app/build/outputs/apk/debug/app-debug.apk | grep 'libtdjsonjava.so$'
