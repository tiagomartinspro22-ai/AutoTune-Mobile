#!/usr/bin/env bash
set -euo pipefail
version=2.0.3
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
base=https://github.com/k2-fsa/sherpa-onnx/releases/download
curl -fL --retry 3 "$base/v$version/sherpa-onnx-v$version-android.tar.bz2" -o "$tmp/android.tar.bz2"
tar -xjf "$tmp/android.tar.bz2" -C "$tmp"
lib=$(find "$tmp" -type f -path '*/arm64-v8a/libsherpa-onnx-c-api.so' -print -quit)
test -n "$lib"
dir=$(dirname "$lib")
dst=app/src/main/jniLibs/arm64-v8a
mkdir -p "$dst" app/src/main/assets/cover app/src/main/assets/licenses
cp "$lib" "$dst/"
# Copy only required shared library dependencies, not ASR/JNI binaries.
for name in libonnxruntime.so libc++_shared.so; do
  if test -f "$dir/$name"; then cp "$dir/$name" "$dst/"; fi
done
readelf -h "$lib" | grep -q AArch64
for symbol in SherpaOnnxCreateOfflineSourceSeparation SherpaOnnxOfflineSourceSeparationProcess SherpaOnnxDestroySourceSeparationOutput SherpaOnnxDestroyOfflineSourceSeparation; do
  readelf --wide --dyn-syms "$lib" | grep "$symbol" > /dev/null
done
readelf -d "$lib"
# Hash upstream model, do not distribute its weights in our APK.
curl -fL --retry 3 "$base/source-separation-models/UVR_MDXNET_9482.onnx" -o "$tmp/model.onnx"
test "$(wc -c < "$tmp/model.onnx")" -gt 10000000
sha256sum "$tmp/model.onnx" | cut -d' ' -f1 > app/src/main/assets/cover/uvr.sha256
curl -fL --retry 3 "$base/source-separation-models/UVR-MDX-NET-Voc_FT.onnx" -o "$tmp/model-ft.onnx"
test "$(wc -c < "$tmp/model-ft.onnx")" -gt 10000000
sha256sum "$tmp/model-ft.onnx" | cut -d' ' -f1 > app/src/main/assets/cover/uvr-ft.sha256
# Preserve any upstream notices distributed alongside the libraries.
find "$tmp" -type f \( -iname '*license*' -o -iname '*notice*' \) | while read -r p; do
  cp "$p" "app/src/main/assets/licenses/sherpa-$(basename "$p")"
done

bash scripts/flow-voice.sh
