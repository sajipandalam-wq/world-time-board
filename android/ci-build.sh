#!/bin/sh
# Compile check for GitHub Actions and contributors: builds an UNSIGNED apk.
# It needs no signing key. For a release apk, use build.sh with the key.
set -e
cd "$(dirname "$0")"
SDK=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf build && mkdir -p build/gen build/classes
aapt package -f -m -J build/gen -S res -M AndroidManifest.xml -I "$SDK" -F build/app.apk -0 arsc
javac -nowarn -Xlint:none -source 8 -target 8 -bootclasspath "$SDK" -d build/classes $(find src build/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex build/classes
(cd build && aapt add app.apk classes.dex >/dev/null)
zipalign -f -p 4 build/app.apk build/WorldTimeBoard-unsigned.apk
echo "Built build/WorldTimeBoard-unsigned.apk"
