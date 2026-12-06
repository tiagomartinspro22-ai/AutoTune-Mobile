# Independent feature parity target — BandLab Max
Reference: supplied 11.37.1 XAPK (local read-only inventory, no copied code/assets) and official Membership FAQ updated October 11, 2026. APK class references observed: AutoPitch, AutoMixService, VoiceCleanerService, StudioSplitterPage, HarmonizerService, MasteringData, Metronome, TimeLineHeaderView. Class names do not establish active entitlement or implementation. Official docs describe 32 tracks, up to 20 FX per track, 24 pitch FX, 8 mastering styles, Max Retune, AI Harmonizer, Mastering EQ and reference mastering.
| Area | Target | Current implementation |
|---|---|---|
| Local projects | creation, save, reopen | project folders and takes |
| Recording | raw and wet WAV | A9 paired recording; device test pending |
| AutoPitch | artist profiles, custom scales | 11 profiles, major/minor/chromatic, Skatotune MAX in A9.2 |
| Timeline | 32 tracks, clip move/trim/split/fades, undo | planned |
| Transport | synchronized playback, overdub, loop, count-in, metronome | planned |
| Mixer | 20 FX per track, sends, mute/solo, pan, automation | current global vocal rack only |
| Voice Cleaner | denoise, dereverb, AutoEQ | planned |
| AutoMix / AI FX | intelligent mix/preset controls | planned |
| Retune | manual note segment editing | planned |
| AI Harmonizer | harmonies | planned |
| Mastering | eight independent profiles, intensity, EQ, reference | planned |
| Splitter | source separation | planned |
| MIDI | virtual instruments, piano roll, audio-to-MIDI | planned |
| Offline exports | stems and mixdown | individual take WAV export only |
| Cloud and distribution | independent service if desired | outside local DAW; needs licensing/infrastructure |
No access to BandLab subscription backend assumed. Do not copy proprietary assets or claim equivalent quality without tests. Official references: https://help.bandlab.com/hc/en-us/articles/20758981227033-BandLab-Membership-FAQ ; https://help.bandlab.com/hc/en-us/articles/115002945473-Adding-Effects ; https://help.bandlab.com/hc/en-us/articles/56402732548633-Fine-tune-your-recording-with-Retune
