#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SRC="$ROOT/.skato-src"
PIN=b214e6f382e8ef278170819c3999aace329a2040
if [[ ! -d "$SRC/.git" ]]; then
  git init "$SRC"
  git -C "$SRC" remote add origin https://github.com/sdunifon/skatotune.git
fi
git -C "$SRC" fetch --depth 1 origin "$PIN"
git -C "$SRC" checkout --force --detach "$PIN"
python3 - "$SRC/Cargo.toml" <<'PY'
import pathlib, re, sys
p=pathlib.Path(sys.argv[1])
s=p.read_text()
members='members = ["crates/skato_core", "crates/skato_detect", "crates/skato_control", "crates/skato_shift", "crates/skato_engine", "android_bridge"]'
s=re.sub(r'(?m)^members\s*=\s*\[.*?\]',members,s,flags=re.S)
s=re.sub(r'(?m)^default-members\s*=\s*\[.*?\]','default-members = ["android_bridge"]',s,flags=re.S)
p.write_text(s)
PY
mkdir -p "$SRC/android_bridge/src" "$ROOT/app/src/main/assets/licenses"
cp "$ROOT/rust-bridge/Cargo.toml" "$SRC/android_bridge/"
cp "$ROOT/rust-bridge/src/lib.rs" "$SRC/android_bridge/src/"
cp "$SRC/LICENSE" "$ROOT/app/src/main/assets/licenses/Skatotune-ISC.txt"
cp "$SRC/THIRD-PARTY-NOTICES.txt" "$ROOT/app/src/main/assets/licenses/Skatotune-third-party.txt"
cd "$SRC"
rustup toolchain install 1.99.0 --profile minimal
rustup target add aarch64-linux-android --toolchain 1.99.0
cargo +1.99.0 test -p autotune_android --release -- --nocapture
NDK="$ANDROID_HOME/ndk/27.2.12479018"
CLANG="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android28-clang"
test -x "$CLANG"
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$CLANG"
export CC_aarch64_linux_android="$CLANG"
cargo +1.99.0 build -p autotune_android --release --target aarch64-linux-android
mkdir -p "$ROOT/app/src/main/cpp/prebuilt/arm64-v8a"
cp target/aarch64-linux-android/release/libautotune_android.a "$ROOT/app/src/main/cpp/prebuilt/arm64-v8a/"
