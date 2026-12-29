#!/bin/bash
# Gera o APK. Precisa (Ubuntu/Debian): aapt apksigner zipalign dalvik-exchange android-sdk-platform-23 e um JDK.
# uso: compilar.sh <clone do youtubedl-android> <site-packages com yt-dlp[default]> <abi>
set -e
cd "$(dirname "$0")"
ABI=${3:-arm64-v8a}; JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf build; mkdir -p assets build/gen build/cls build/out
python3 motor.py "$1" "$2" $ABI build/out
if [ -f libampliador.so ]; then cp libampliador.so build/out/lib/$ABI/; else echo "Sem libampliador.so: Melhorar imagem não vai funcionar (veja native/compilar.sh)"; fi
aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -A assets -I $JAR -F build/base.apk
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath $JAR -d build/cls $(find src stubs build/gen -name '*.java') > build/javac.txt 2>&1 || { cat build/javac.txt; exit 1; }
rm -rf build/cls/android # stubs: o celular ja tem
test -f build/cls/br/miguel/baixavideo/Inicio.class
dalvik-exchange --dex --min-sdk-version=24 --output=build/out/classes.dex build/cls
(cd build/out && zip -q -r ../base.apk classes.dex lib)
zipalign -f -p 4 build/base.apk build/alinhado.apk
[ -f chave.jks ] || keytool -genkeypair -keystore chave.jks -storepass baixavideo -alias app -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=BaixaVideo" 2>/dev/null
apksigner sign --ks chave.jks --ks-pass pass:baixavideo --min-sdk-version 24 --out BaixaVideo-$ABI.apk build/alinhado.apk
