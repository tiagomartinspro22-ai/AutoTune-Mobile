# BandLab integration feasibility lab
Separate experimental branch. The existing AutoTune Mobile application is retained unmodified.
Use only an authorized local copy of the APK. Do not commit proprietary binaries, decompiled source, signing keys, or user projects.

## Verified on supplied BandLab 11.37.1 XAPK
11 APK entries (base + 10 splits); native engine and 25 other native libraries in armeabi-v7a only. ELF32 ARM. No arm64-v8a split.
DEX confirms setTrackAutoPitch(String, AutoPitchData) -> Result; getTrackAutoPitchEffect(String) -> LiveEffect; replaceEffect(String, int) -> LiveEffect. Native exported JNI wrappers match. These interfaces take effect identifiers and data; no demonstrated external DSP plugin loading contract.
Our existing Skatotune port is ARM64. Renaming or copying a 32-bit shared object cannot translate its machine code.
## Next gates
1. Inspect authorized ARM64 installation and the application's ABI support; no change to original installation.
2. Establish an actual supported audio-buffer/plugin integration point and compatible lifecycle.
3. Only then connect our own UI and native DSP; test dry/processed path, playback, recording, and latency independently.
No patched APK produced. No original app binaries or decompiled implementation uploaded.
Run: python3 bandlab-lab/audit.py /path/to/local.xapk
