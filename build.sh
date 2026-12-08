#!/bin/bash
# Gera o APK assinado: app/build/outputs/apk/release/app-release.apk
source ~/tools/env.sh
cd "$(dirname "$0")" && ./gradlew -q :app:assembleRelease :tester:assembleDebug
