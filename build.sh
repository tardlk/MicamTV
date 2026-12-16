#!/bin/bash
set -eu
cd "$(dirname "$0")"
S=${ANDROID_HOME:-$HOME/Library/Android/sdk}
B=$S/build-tools/35.0.0
J=$S/platforms/android-30/android.jar
mkdir -p build/classes build/lib
test -f vlc.aar || curl -fsSL https://repo.maven.apache.org/maven2/org/videolan/android/libvlc-all/3.6.5/libvlc-all-3.6.5.aar -o vlc.aar
unzip -oq vlc.aar classes.jar 'jni/armeabi-v7a/*'
test -f jni/armeabi-v7a/libmicam.so || bash native.sh
M=https://dl.google.com/dl/android/maven2/androidx
test -f build/lifecycle.jar || curl -fsSL "$M/lifecycle/lifecycle-common/2.5.1/lifecycle-common-2.5.1.jar" -o build/lifecycle.jar
test -f build/collection.jar || curl -fsSL "$M/collection/collection/1.1.0/collection-1.1.0.jar" -o build/collection.jar
test -f build/live.aar || curl -fsSL "$M/lifecycle/lifecycle-livedata-core/2.5.1/lifecycle-livedata-core-2.5.1.aar" -o build/live.aar
unzip -p build/live.aar classes.jar > build/live.jar
cp -R jni/armeabi-v7a build/lib/
javac -encoding UTF-8 --release 8 -cp "$J:classes.jar" -d build/classes Main.java
"$B/d8" --min-api 21 --lib "$J" --output build classes.jar build/collection.jar build/lifecycle.jar build/live.jar build/classes/cn/coke/micamtv/*.class
"$B/aapt" package -f -M AndroidManifest.xml -S res -I "$J" -F build/base.apk
(cd build; zip -q -r base.apk classes.dex lib)
"$B/zipalign" -f 4 build/base.apk build/aligned.apk
K="$HOME/.android/micamtv.jks"
mkdir -p "$HOME/.android"
if [ ! -f "$K" ]; then
  umask 077
  openssl rand -hex 24 > "$K.pass"
  keytool -genkeypair -alias tv -keystore "$K" -storepass:file "$K.pass" -dname CN=MiCamTV -keyalg RSA -validity 10000
fi
"$B/apksigner" sign --ks "$K" --ks-pass file:"$K.pass" --out MiCamTV-armv7.apk build/aligned.apk
"$B/apksigner" verify --verbose MiCamTV-armv7.apk
