#!/bin/sh
# Builds WorldTimeBoard.apk on Ubuntu 24.04. Once, as root:
#   apt install aapt apksigner zipalign dalvik-exchange libandroid-23-java openjdk-21-jdk-headless
set -e
cd "$(dirname "$0")"
SDK=/usr/lib/android-sdk/platforms/android-23/android.jar
[ -f key/release.jks ] || { echo "key/release.jks is missing. An app signed with another key cannot update the one on your phone."; exit 1; }
rm -rf build && mkdir -p build/gen build/classes
aapt package -f -m -J build/gen -S res -M AndroidManifest.xml -I "$SDK" -F build/app.apk -0 arsc
javac -nowarn -source 8 -target 8 -bootclasspath "$SDK" -d build/classes $(find src build/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex build/classes
(cd build && aapt add app.apk classes.dex >/dev/null)
zipalign -f -p 4 build/app.apk build/aligned.apk
apksigner sign --ks key/release.jks --ks-pass file:key/password.txt --min-sdk-version 26 --out WorldTimeBoard.apk build/aligned.apk
apksigner verify --min-sdk-version 26 WorldTimeBoard.apk && echo "Built WorldTimeBoard.apk"
