# Studio DAW — target: BandLab Max creation workflow
## Milestones
- A9 local projects, paired raw/processed WAV recording, playback/export (implemented, CI pending).
- A10 synchronized instrumental import, sample-clock transport, overdub and latency compensation; destructive edits prohibited.
- A11 timeline up to 32 tracks target, clip split/trim/move/fades, undo/redo, loop, punch, metronome, autosave.
- A12 per-track mixer, sends, buses, FX chain, automation, custom scales, harmonies and presets. Target up to 20 FX per track subject to measured CPU.
- A13 mastering presets and intensity, reference matching, loudness/true-peak analysis, export stems.
- A14 voice cleaning, source separation, offline audio-to-MIDI, manual pitch editing; evaluate permissively licensed models and device performance.
- A15 virtual instruments, MIDI editing, drum machine and sampler, original/licensed sounds.
Cloud collaboration, distribution, promotion, licensed sound catalog and services require independent infrastructure/rights; not promised offline equivalents.
Reference: https://help.bandlab.com/hc/en-us/articles/20758981227033-BandLab-Membership-FAQ
No proprietary BandLab code, assets or services copied.

## Optional Graillon 3 interoperability
Auburn Sounds Graillon 3 is a proprietary desktop effect; no Android binary/source or redistribution permission identified. Do not bundle the plugin. Optional desktop VST3 rendering with a user-installed licensed/free plugin via tools/graillon_render.py, plus independent WAV import in A9.1. Not live or phone-native, no tested Graillon instance yet. For native integration request Android ARM64 NDK DSP/CLAP or OEM SDK and redistribution terms from Auburn Sounds. Keep Skatotune default. Sources: https://www.auburnsounds.com/products/Graillon.html and https://www.auburnsounds.com/faq/Can-I-use-the-free-Auburn-Sounds-plug-ins-in-commercial-projects-without-any-restriction.html

## A9.3 UI milestone
Four navigable native workspaces, compact persistent monitoring/record/stop transport, actual REC/LIVE status, numerical slider readouts, screen restoration and distinct advanced controls. No fake timeline or inactive future tools in the interface. Android device visual testing pending.

## ChatGPT assistant bridge
A9.4: manual JSON export/import of live vocal controls, validation and confirmation, one-step in-session undo; local MCP proposal tools. No connected remote phone control yet. Native AutoMix/Voice Cleaner and multitrack remain future milestones. See plugin/README.md.

## A9.5 local sound engineer
Single-take WAV Voice Cleaner (75 Hz high-pass, conservative downward expansion based on 10th percentile window RMS) and AutoMix vocal (also linked compression and bounded peak gain). Deterministic local DSP, not AI denoising, not multi-track automatic mix or full mastering. Separate 24-bit rendered take, original never overwritten; no API/network. ChatGPT proposals still manual files on Plus. Test checks real PCM render, original preservation and overwrite refusal. Device and perceptual validation pending.

## A9.6 arrangement visual milestone
Black arrangement-style workspace with colored actual WAV take rows, sampled real waveform previews, second ruler, playback cursor, horizontal navigation, selection and persistent bottom transport / FX / AutoTune / USB shortcuts. Existing project and engineer functions retained. Each row represents a take variant rather than an independently mixable track; no fabricated clips, no synchronous multitrack playback, offsets or per-track FX yet. Waveform preview sampling is approximate and generated off UI thread. Visual device testing pending.
