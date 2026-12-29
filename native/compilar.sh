#!/bin/bash
# Compila o ampliador de imagens para arm64. uso: native/compilar.sh <pasta do Android NDK>
# O ncnn (BSD-3) vem pronto do GitHub; o modelo em assets/ampliador e o realesr-general-x4v3, do Real-ESRGAN (BSD-3).
set -e
cd "$(dirname "$0")"
V=20261020; SHA=62a9edb493ceb42a5c9cbf2d3a79b3f44bff06c625134ffb64d183dcc42c25fc
rm -rf build; mkdir build
curl -fsSL -o build/ncnn.zip https://github.com/Tencent/ncnn/releases/download/$V/ncnn-$V-android.zip
echo "$SHA  build/ncnn.zip" | sha256sum -c -
unzip -q build/ncnn.zip -d build
cmake -S . -B build/cmake -DCMAKE_TOOLCHAIN_FILE="$1/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a \
  -DANDROID_PLATFORM=android-24 -DANDROID_STL=c++_static -DCMAKE_BUILD_TYPE=Release -Dncnn_DIR="$PWD/build/ncnn-$V-android/arm64-v8a/lib/cmake/ncnn"
cmake --build build/cmake
mv build/cmake/ampliador ../libampliador.so
rm -rf build
