"""Private, single-job Demucs service. Upload authorized audio only; HTTPS via reverse proxy."""
import asyncio
import hmac
import os
import shutil
import subprocess
import sys
import tempfile
import wave
import zipfile
from pathlib import Path
from fastapi import FastAPI, HTTPException, Request
from fastapi.responses import FileResponse
from starlette.background import BackgroundTask

app = FastAPI(docs_url=None, redoc_url=None, openapi_url=None)
lock = asyncio.Lock()
MAX = 100 * 1024 * 1024
RATE = 44100
MAX_FRAMES = RATE * 600

def run(args, timeout):
    subprocess.run(args, check=True, timeout=timeout, stdin=subprocess.DEVNULL,
                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)

def normalize(src, dst, limit=601):
    run(["ffmpeg", "-nostdin", "-v", "error", "-y", "-protocol_whitelist", "file,pipe",
         "-i", str(src), "-map", "0:a:0", "-vn", "-t", str(limit),
         "-ar", str(RATE), "-ac", "2", "-c:a", "pcm_s16le", str(dst)], 90)

def separate(work):
    original = work / "original.wav"
    normalize(work / "upload.audio", original)
    with wave.open(str(original), "rb") as w:
        frames = w.getnframes()
    if not 0 < frames <= MAX_FRAMES:
        raise ValueError("Duration outside limits")
    device = os.environ.get("COVER_DEVICE", "cpu")
    run([sys.executable, "-m", "demucs", "-n", "htdemucs", "--two-stems=vocals",
         "-d", device, "--out", str(work / "stems"), str(original)], 720)
    source = work / "stems" / "htdemucs" / "original" / "no_vocals.wav"
    backing = work / "instrumental.wav"
    run(["ffmpeg", "-nostdin", "-v", "error", "-y", "-protocol_whitelist", "file,pipe",
         "-i", str(source), "-af", f"apad,atrim=end_sample={frames}", "-ar", str(RATE),
         "-ac", "2", "-c:a", "pcm_s16le", str(backing)], 90)
    with wave.open(str(backing), "rb") as w:
        if w.getnframes() != frames or w.getframerate() != RATE or w.getnchannels() != 2:
            raise ValueError("Unaligned output")
    archive = work / "cover.zip"
    with zipfile.ZipFile(archive, "w", compression=zipfile.ZIP_STORED) as z:
        z.write(original, "original.wav")
        z.write(backing, "instrumental.wav")
    return archive

@app.post("/v1/separate")
async def endpoint(request: Request):
    token = os.environ.get("COVER_TOKEN", "")
    supplied = request.headers.get("authorization", "")
    if not token or not hmac.compare_digest(supplied.encode(), ("Bearer " + token).encode()):
        raise HTTPException(401, "Unauthorized")
    if request.headers.get("content-type", "").split(";")[0] != "application/octet-stream":
        raise HTTPException(415, "Audio upload required")
    if lock.locked():
        raise HTTPException(429, "Busy")
    async with lock:
        work = Path(tempfile.mkdtemp(prefix="cover-"))
        handed_off = False
        try:
            total = 0
            async def receive():
                nonlocal total
                with (work / "upload.audio").open("wb") as out:
                    async for chunk in request.stream():
                        total += len(chunk)
                        if total > MAX:
                            raise HTTPException(413, "Upload too large")
                        out.write(chunk)
            await asyncio.wait_for(receive(), timeout=120)
            if total == 0:
                raise HTTPException(400, "Empty audio")
            # Shield the worker so cancellation cannot delete files while processing.
            job = asyncio.create_task(asyncio.to_thread(separate, work))
            try:
                archive = await asyncio.shield(job)
            except asyncio.CancelledError:
                await job
                raise
            response = FileResponse(archive, media_type="application/zip",
                                    background=BackgroundTask(shutil.rmtree, work, ignore_errors=True))
            handed_off = True
            return response
        except HTTPException:
            raise
        except (ValueError, subprocess.CalledProcessError):
            raise HTTPException(422, "Audio separation failed")
        except (TimeoutError, subprocess.TimeoutExpired):
            raise HTTPException(504, "Processing timeout")
        finally:
            if not handed_off:
                shutil.rmtree(work, ignore_errors=True)
