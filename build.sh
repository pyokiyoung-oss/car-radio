#!/bin/bash
# 필요: apt install aapt apksigner zipalign dalvik-exchange libandroid-23-java, JDK
set -e; cd "$(dirname "$0")"
J=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf out; mkdir -p out/gen out/cls
aapt package -f -m -J out/gen -M AndroidManifest.xml -S res -A assets -I $J -F out/u.apk
javac -nowarn -source 8 -target 8 -encoding UTF-8 -bootclasspath $J -d out/cls $(find src out/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=23 --output=out/classes.dex out/cls
(cd out && aapt add u.apk classes.dex >/dev/null)
zipalign -f 4 out/u.apk out/a.apk
[ -f release.jks ] || keytool -genkeypair -keystore release.jks -storepass carradio -keypass carradio -alias k -keyalg RSA -keysize 2048 -validity 20000 -dname CN=CarRadio
apksigner sign --ks release.jks --ks-pass pass:carradio --out out/CarRadio.apk out/a.apk
apksigner verify -v out/CarRadio.apk | head -5
