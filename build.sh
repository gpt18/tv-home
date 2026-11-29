#!/bin/bash
# Builds build/tv-home.apk with the plain Android SDK tools (no Gradle). Usage: ./build.sh [install]
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME=/opt/homebrew/opt/openjdk@17 PATH=/opt/homebrew/opt/openjdk@17/bin:$PATH
SDK=/opt/homebrew/share/android-commandlinetools
BT=$SDK/build-tools/34.0.0
JAR=$SDK/platforms/android-34/android.jar
TV=192.168.1.171:5555

rm -rf build && mkdir -p build/gen build/classes build/test

# the one piece of real logic gets its check before anything is packaged
javac -d build/test src/local/tvhome/Order.java test/OrderTest.java
java -cp build/test local.tvhome.OrderTest

$BT/aapt2 compile --dir res -o build/res.zip
$BT/aapt2 link -o build/unsigned.apk -I $JAR --manifest AndroidManifest.xml --java build/gen build/res.zip
javac -source 8 -target 8 -Xlint:-options -cp $JAR -d build/classes $(find src build/gen -name '*.java')
$BT/d8 --lib $JAR --min-api 26 --output build $(find build/classes -name '*.class')
(cd build && zip -q unsigned.apk classes.dex)
$BT/zipalign -f 4 build/unsigned.apk build/aligned.apk

# The signing key must stay the same or the TV refuses updates; it lives next to this script.
[ -f signing.keystore ] || keytool -genkeypair -keystore signing.keystore -storepass android -keypass android \
    -alias tvhome -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=tv-home" >/dev/null 2>&1
$BT/apksigner sign --ks signing.keystore --ks-pass pass:android --out build/tv-home.apk build/aligned.apk
ls -l build/tv-home.apk

if [ "${1:-}" = install ]; then adb -s $TV install -r build/tv-home.apk; fi
