# Graillon 3 — optional external engine workflow
Export the raw WAV from a local studio project. On a PC with an official installed Graillon 3 VST3:
```
python -m pip install -r tools/requirements-graillon.txt
python tools/graillon_render.py "path/to/Graillon.vst3" --list
python tools/graillon_render.py "path/to/Graillon.vst3" --input raw.wav --output graillon.wav --settings settings.json
```
The JSON must use actual parameter names and supported values discovered with --list; omit --settings for plugin defaults. Do not guess Graillon parameter names. Copy graillon.wav to phone, choose Importer une voix WAV externe. This is offline post-processing, not native live monitoring. The result is a separate take, not automatically aligned; original remains intact. Actual Graillon rendering needs a compatible desktop and installed plugin and has not been validated. No proprietary plugin binaries are included.
