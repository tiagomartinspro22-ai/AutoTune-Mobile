"""Optional desktop bridge for a user-installed, authorized Graillon VST3.
No plugin binaries are downloaded or distributed. Not an Android realtime host.
"""
import argparse
import json
from pathlib import Path

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("plugin", type=Path, help="Local installed Graillon VST3 bundle")
    p.add_argument("--list", action="store_true", help="List actual exposed parameters")
    p.add_argument("--input", type=Path)
    p.add_argument("--output", type=Path)
    p.add_argument("--settings", type=Path, help="JSON object of actual parameter names/values")
    a=p.parse_args()
    if not a.plugin.exists() or a.plugin.suffix.lower()!=".vst3":
        p.error("Select an installed VST3 bundle")
    if not a.list and (not a.input or not a.output or a.output.suffix.lower()!=".wav" or a.output.exists()):
        p.error("Provide input and a new output WAV path (never overwrite)")
    try:
        from pedalboard import load_plugin
        plugin=load_plugin(str(a.plugin))
        if plugin.is_instrument:
            raise ValueError("An audio effect is required")
        if "graillon" not in plugin.name.lower():
            raise ValueError("The loaded effect is not identified as Graillon")
        if a.list:
            print(json.dumps({k:str(getattr(plugin,k)) for k in plugin.parameters},indent=2))
            return
        if a.settings:
            values=json.loads(a.settings.read_text(encoding="utf-8"))
            if not isinstance(values,dict): raise ValueError("Settings must be a JSON object")
            for k,v in values.items():
                if k not in plugin.parameters: raise ValueError("Unknown parameter: "+k)
                setattr(plugin,k,v)
        import soundfile as sf
        import numpy as np
        with sf.SoundFile(a.input) as src:
            rate=src.samplerate
            if src.channels not in (1,2) or not 44100<=rate<=96000 or len(src)>rate*600 or len(src)==0:
                raise ValueError("Use a nonempty mono/stereo 44.1–96 kHz take, maximum 10 minutes")
            data=src.read(dtype="float32",always_2d=True).T
        if data.shape[0]==1: data=np.repeat(data,2,axis=0)
        # One complete offline render plus one second of silence to flush plugin buffering/tails.
        audio=np.pad(data,((0,0),(0,rate)))
        wet=plugin.process(audio,rate,buffer_size=512,reset=True)
        if wet.ndim!=2 or wet.shape[0]!=2 or wet.shape[1]<data.shape[1] or not np.isfinite(wet).all():
            raise ValueError("Unexpected plugin output; no file written")
        # Keep the actual returned samples, including available tail. No claim of sample alignment.
        if np.max(np.abs(wet))>1: print("Warning: clipping at 24-bit WAV conversion")
        with sf.SoundFile(a.output,mode="x",samplerate=rate,channels=2,format="WAV",subtype="PCM_24") as dst:
            dst.write(wet.T)
        print("Rendered:",a.output)
        print("Check delay/tail alignment by ear; not a live monitoring engine.")
    except Exception as e:
        p.exit(1,f"Graillon render failed: {e}\n")

if __name__=="__main__":
    main()
