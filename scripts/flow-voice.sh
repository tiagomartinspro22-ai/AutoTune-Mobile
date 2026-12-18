#!/usr/bin/env bash
# Build the offline French voice and run the same JNI and VITS path on x86_64.
set -euo pipefail
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
base=https://github.com/k2-fsa/sherpa-onnx/releases/download
pp=https://github.com/csukuangfj/piper-phonemize/releases/download/v1.6.1
main=app/src/main
jni=$main/jniLibs/arm64-v8a
asset=$main/assets/flow
lic=$main/assets/licenses
mkdir -p "$asset" "$lic" "$jni" "$tmp"/{model,linux,ph}
curl -fsSL --retry 3 "$base/tts-models/vits-piper-fr_FR-siwis-medium.tar.bz2" -o "$tmp/voice.tbz"
curl -fsSL --retry 3 "$pp/piper-phonemize-1.6.1.aar" -o "$tmp/pp.aar"
sha256sum "$tmp/voice.tbz" "$tmp/pp.aar"
tar -xjf "$tmp/voice.tbz" -C "$tmp/model"
unzip -joq "$tmp/pp.aar" 'jni/arm64-v8a/*.so' -d "$jni"
echo "Flow AI — ARM64 binaries"
ls -lh "$jni"
readelf -Ws "$jni/libpiper-phonemize-jni.so" | grep PiperPhonemize_nativeText
readelf -Ws "$jni/libsherpa-onnx-c-api.so" | grep SherpaOnnxOfflineTtsGenerateWithConfig
if ! find "$tmp/model" -name phontab -print -quit | grep -q phontab; then
 curl -fsSL --retry 3 "$base/tts-models/espeak-ng-data.tar.bz2" -o "$tmp/data.tbz"
 tar -xjf "$tmp/data.tbz" -C "$tmp/model"
fi
python3 - "$tmp/model" "$asset/voice.zip" "$lic" <<'PY'
from pathlib import Path
import zipfile,sys,shutil
root=Path(sys.argv[1])
model=next(root.rglob('*.onnx'))
tokens=next(root.rglob('tokens.txt'))
data=next(root.rglob('phontab')).parent
assert model.stat().st_size>10000000 and (data/'fr_dict').is_file()
with zipfile.ZipFile(sys.argv[2],'w',compression=zipfile.ZIP_DEFLATED,compresslevel=3) as z:
 z.write(model,'voice.onnx')
 z.write(tokens,'tokens.txt')
 for f in sorted(data.rglob('*')):
  if f.is_file(): z.write(f,'espeak-ng-data/'+f.relative_to(data).as_posix())
for f in root.rglob('*'):
 if f.is_file() and f.name.lower().startswith(('license','model_card','copying','notice')):
  shutil.copyfile(f,Path(sys.argv[3])/('Flow-'+f.name))
PY
cp /usr/share/common-licenses/GPL-3 "$lic/Flow-Piper-GPL-3.txt"
cat > "$lic/Flow-credits.txt" <<'TXT'
French guide, SIWIS medium. Piper voices, Michael Hansen and contributors.
https://huggingface.co/rhasspy/piper-voices/tree/main/fr/fr_FR/siwis/medium
SIWIS French Speech Synthesis Database, CC BY 4.0, https://datashare.is.ed.ac.uk/handle/10283/2353
https://creativecommons.org/licenses/by/4.0/
Converted for sherpa-onnx by k2-fsa. Model weights used without further training.
https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models
Piper phonemization 1.6.1 including eSpeak NG, GPL-3.0-or-later
https://github.com/csukuangfj/piper-phonemize/tree/v1.6.1
https://github.com/espeak-ng/espeak-ng
TXT
curl -fsSL --retry 3 "$base/v2.0.3/sherpa-onnx-v2.0.3-linux-x64-shared.tar.bz2" -o "$tmp/linux.tbz"
tar -xjf "$tmp/linux.tbz" -C "$tmp/linux"
curl -fsSL --retry 3 "$pp/piper-phonemize-native-lib-linux-x64-1.6.1.jar" -o "$tmp/pp.jar"
unzip -joq "$tmp/pp.jar" '*.so' -d "$tmp/ph"
linuxlib=$(dirname "$(find "$tmp/linux" -name libsherpa-onnx-c-api.so -print -quit)")
ls -lh "$linuxlib" "$tmp/ph"
g++ -std=c++17 -O2 -fPIC -shared -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/linux" "$main/cpp/flow_jni.cpp" -ldl -o "$tmp/ph/libcover_jni.so"
export LD_LIBRARY_PATH="$tmp/ph:$linuxlib:${LD_LIBRARY_PATH:-}"
javac -encoding UTF-8 -d "$tmp/classes" "$main/java/com/github/csukuangfj/piper/phonemize/PiperPhonemize.java" "$main/java/com/autotunemobile/app/FlowVoice.java" tests/FlowVoiceTest.java
java -cp "$tmp/classes" com.autotunemobile.app.FlowVoiceTest "$tmp" "$asset/voice.zip"
