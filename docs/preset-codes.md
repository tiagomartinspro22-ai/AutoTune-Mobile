# AT1 custom vocal presets (Alpha 10.3)
Paste the single-line code in AutoTune > MES PRESETS > +. Name max 48 characters, unique name (overwrite confirmation), 64 local saved presets; long press a saved name to copy or delete. All 16 parameters required. No code execution. Project key, scale, monitoring gain, hardware route, BPM, engine quality/latency/voice range stay unchanged. Applying turns on pitch correction. `transition_ms=-1` links to retune; `tempo_sync=1` uses current BPM. Other parameters match MixPatch units. Example (creative inspiration, not actual artist settings):

```
AT1|Booba - Grave melodique|amount=96;humanize=18;flex=5;vibrato=55;compression=65;reverb=23;delay=18;warmth=30;ducking=55;tracking=65;retune_ms=14;tone=-22;formant_tenths=0;classic=0;transition_ms=-1;tempo_sync=0
```
Existing project/file mixpatch workflow remains unchanged. Undo mix restores slider settings only, not toggle state. Tests validate parser, not physical sound.
