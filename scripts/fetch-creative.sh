#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
dest="$root/app/src/main/cpp/vendor"
mkdir -p "$dest" "$root/app/src/main/assets/licenses"
fetch(){ local url="$1" sha="$2" dir="$3"; if [ ! -d "$dir/.git" ]; then mkdir -p "$dir"; git -C "$dir" init -q; git -C "$dir" remote add origin "$url"; fi; git -C "$dir" fetch --depth 1 origin "$sha"; git -C "$dir" checkout --detach FETCH_HEAD; test "$(git -C "$dir" rev-parse HEAD)" = "$sha"; }
fetch https://github.com/Signalsmith-Audio/signalsmith-stretch.git 88061fd4eda56a2353c5d65c74aa3f4ccf76f9da "$dest/stretch"
fetch https://github.com/Signalsmith-Audio/linear.git 7bb1c8f36794d6980080ce817c91f8da8fe56a66 "$dest/linear"
cp "$dest/stretch/LICENSE.txt" "$root/app/src/main/assets/licenses/Signalsmith-Stretch.txt"
if [ -f "$dest/linear/LICENSE.txt" ]; then cp "$dest/linear/LICENSE.txt" "$root/app/src/main/assets/licenses/Signalsmith-Linear.txt"; else cp "$dest/linear/LICENSE" "$root/app/src/main/assets/licenses/Signalsmith-Linear.txt"; fi
