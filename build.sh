#!/bin/bash
set -eu
cd "$(dirname "$0")"
manifest=universal/AndroidManifest.xml
out=build/CarLauncher-debug.apk
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
jar="${ANDROID_JAR:-$sdk/platforms/android-34/android.jar}"
export PATH="$sdk/build-tools/${BUILD_TOOLS_VERSION:-34.0.0}:$PATH"
if [[ ! -f "$jar" ]]; then
    echo "Set ANDROID_HOME and install Android SDK Platform 34." >&2
    exit 1
fi
mkdir -p build
b=$(mktemp -d build/v9.XXXXXX)
mkdir "$b/dex"
aapt2 compile --dir res -o "$b/res.zip"
aapt2 link -I "$jar" --manifest "$manifest" -o "$b/base.apk" "$b/res.zip"
javac --release 8 -encoding UTF-8 -cp "$jar" -d "$b/classes" src/*.java
d8 --min-api 29 --lib "$jar" --output "$b/dex" "$b/classes/tw/hrv/v9/"*.class
zip -qj "$b/base.apk" "$b/dex/classes.dex"
zipalign -f 4 "$b/base.apk" "$b/aligned.apk"
if [ ! -f build/debug.jks ]; then
 keytool -genkeypair -keystore build/debug.jks -storepass android -keypass android -alias v9 -keyalg RSA -keysize 2048 -validity 3650 -dname CN=AndroidDebug
fi
apksigner sign --ks build/debug.jks --ks-pass pass:android --out "$out" "$b/aligned.apk"
apksigner verify --verbose "$out"
aapt2 dump badging "$out" | grep -E 'package:|launchable-activity'
