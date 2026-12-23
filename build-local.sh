#!/usr/bin/env bash
# Alternative to Gradle: JDK 17+ and official Android SDK build-tools 35.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_JAR:?Set to Android API 35 android.jar}"
: "${BUILD_TOOLS:?Set to Android SDK build-tools 35.0.0 directory}"
: "${SIGNING_KEYSTORE:?Set to a local debug keystore (see README)}"
export D8_JAVA_OPTS="${D8_JAVA_OPTS:-}"
out=build/local
mkdir -p "$out"/{gen,classes,dex}
"$BUILD_TOOLS/aapt2" compile --dir app/src/main/res -o "$out/res.zip"
"$BUILD_TOOLS/aapt2" link -I "$ANDROID_JAR" --manifest app/src/main/AndroidManifest.xml \
 --min-sdk-version 26 --target-sdk-version 35 --version-code 7 --version-name 0.7 \
 --java "$out/gen" -o "$out/unsigned.apk" "$out/res.zip"
mapfile -t sources < <(find app/src/main/java "$out/gen" -name '*.java')
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -cp "$ANDROID_JAR" -d "$out/classes" "${sources[@]}"
mapfile -t classes < <(find "$out/classes" -name '*.class')
"$BUILD_TOOLS/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$out/dex" "${classes[@]}"
cp "$out/unsigned.apk" "$out/with-dex.apk"
(cd "$out/dex" && zip -q ../with-dex.apk classes.dex)
"$BUILD_TOOLS/zipalign" -f 4 "$out/with-dex.apk" "$out/aligned.apk"
"$BUILD_TOOLS/apksigner" sign --ks "$SIGNING_KEYSTORE" --ks-key-alias androiddebugkey \
 --ks-pass pass:android --key-pass pass:android --out "$out/Message-Spotlight-v0.7.apk" "$out/aligned.apk"
"$BUILD_TOOLS/apksigner" verify --verbose "$out/Message-Spotlight-v0.7.apk"
