#!/usr/bin/env bash
# D8_JAR=путь/r8.jar (r8 >= 8.5, из dl.google.com/dl/android/maven2/com/android/tools/r8) — d8 из build-tools 34 падает на этих классах.
# Сборка без Gradle: aapt2 + javac + d8 + apksigner. Нужен Android SDK (ANDROID_HOME) с platforms;android-34 и build-tools;34.0.0
set -euo pipefail
cd "$(dirname "$0")"
SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$(sed -n 's/^sdk.dir=//p' local.properties 2>/dev/null)}}
BT=$SDK/build-tools/34.0.0; JAR=$SDK/platforms/android-34/android.jar
OUT=build/manual; rm -rf $OUT; mkdir -p $OUT/{gen,cls,res}
M=app/src/main
$BT/aapt2 compile --dir $M/res -o $OUT/res
$BT/aapt2 link -o $OUT/base.apk -I $JAR --manifest $M/AndroidManifest.xml \
  --java $OUT/gen --min-sdk-version 26 --target-sdk-version 34 --version-code 1 --version-name 1.0 \
  --rename-manifest-package com.schedulewidget $OUT/res/*.flat
javac -g:none -nowarn -encoding UTF-8 --release 8 -cp $JAR -d $OUT/cls $(find $M/java $OUT/gen -name '*.java')
D8="${D8_JAR:+java -cp $D8_JAR com.android.tools.r8.D8}"; ${D8:-$BT/d8} --release --min-api 26 --lib $JAR --output $OUT $(find $OUT/cls -name '*.class')
cp $OUT/base.apk $OUT/unsigned.apk; (cd $OUT && zip -q -j unsigned.apk classes.dex)
$BT/zipalign -f 4 $OUT/unsigned.apk $OUT/aligned.apk
KS=${KEYSTORE:-$HOME/.android/debug.keystore}
[ -f "$KS" ] || { mkdir -p "$(dirname $KS)"; keytool -genkeypair -keystore $KS -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"; }
$BT/apksigner sign --ks $KS --ks-pass pass:android --key-pass pass:android --out $OUT/Raspisanie.apk $OUT/aligned.apk
echo "OK: $OUT/Raspisanie.apk"
