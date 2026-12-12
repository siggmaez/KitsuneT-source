#!/bin/sh
set -e
DEPS=${DEPS:-$HOME/lsplant-build}
NDK=${NDK:-$HOME/.zcode/android-build/sdk/ndk/28.1.13356709}
NINJA=${NINJA:-$DEPS/venv/bin/ninja}
HERE=$(cd "$(dirname "$0")" && pwd)
OUT=$HERE/../../third_party/lsplant/lib
for pair in arm64-v8a:arm64:tc-arm64.cmake armeabi-v7a:arm:tc-arm.cmake; do
    abi=${pair%%:*}; rest=${pair#*:}; arch=${rest%%:*}; tc=${rest#*:}
    cmake -S "$DEPS/fork/lsplant/src/main/jni" -B "$DEPS/out/$abi" -G Ninja -DCMAKE_MAKE_PROGRAM="$NINJA" \
        -DCMAKE_TOOLCHAIN_FILE="$DEPS/$tc" -DCMAKE_BUILD_TYPE=Release -DLSPLANT_BUILD_SHARED=OFF >/dev/null
    cmake --build "$DEPS/out/$abi" >/dev/null
    cmake -S "$HERE" -B "$DEPS/hook-$abi" -G Ninja -DCMAKE_MAKE_PROGRAM="$NINJA" \
        -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" -DANDROID_ABI=$abi \
        -DANDROID_PLATFORM=android-24 -DANDROID_STL=c++_static -DCMAKE_BUILD_TYPE=Release \
        -DDEPS="$DEPS" -DSH_ARCH=$arch -DLSP_OUT="$DEPS/out/$abi" >/dev/null
    cmake --build "$DEPS/hook-$abi" >/dev/null
    mkdir -p "$OUT/$abi"
    "$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip" --strip-unneeded -o "$OUT/$abi/libmargyhook.so" "$DEPS/hook-$abi/libmargyhook.so"
done
ls -la "$OUT"/*/libmargyhook.so
