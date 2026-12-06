"""Portable vocal parameter proposal; no connection to the phone."""
import json
LIMITS={k:(0,100) for k in ("amount","humanize","flex","vibrato","compression","reverb","delay","warmth","ducking","tracking")}
LIMITS.update(retune_ms=(0,200),tone=(-100,100),formant_tenths=(-30,30))
def make_patch(settings):
    if not isinstance(settings,dict) or not settings:
        raise ValueError("Provide at least one supported parameter")
    for k,v in settings.items():
        if k not in LIMITS or type(v) is not int or not LIMITS[k][0]<=v<=LIMITS[k][1]:
            raise ValueError("Invalid setting: "+str(k))
    return {"schema":"autotune.mixpatch.v1","target":"live_vocal","settings":dict(settings)}
def parse_patch(text):
    if len(text.encode("utf-8"))>16384: raise ValueError("Patch too large")
    obj=json.loads(text)
    if not isinstance(obj,dict) or set(obj)!={"schema","target","settings"} or obj["schema"]!="autotune.mixpatch.v1" or obj["target"]!="live_vocal":
        raise ValueError("Wrong patch format")
    return make_patch(obj["settings"])
