# Cover Studio — private separation server
This source is not a deployed service. Run on a trusted Linux PC/server with Python 3.11, FFmpeg and enough RAM/CPU (GPU optional). Install Python dependencies in a dedicated venv; use matching PyTorch/torchaudio versions (e.g. 2.5.1) suitable for the hardware before installing requirements. Demucs downloads its pretrained htdemucs weights on first use; review upstream model/code terms. See https://github.com/facebookresearch/demucs .
```sh
python3 -m venv .venv
. .venv/bin/activate
pip install torch==2.5.1 torchaudio==2.5.1
pip install -r requirements.txt
export COVER_TOKEN="$(python -c 'import secrets; print(secrets.token_hex(32))')"
# Keep the token secret; configure it in the app.
uvicorn server:app --host 127.0.0.1 --port 8080 --workers 1
```
Expose via a trusted HTTPS reverse proxy with valid certificate, max upload 100 MiB, upstream timeout >= 900 seconds, authentication token, rate limits and adequate disk limits. Do not expose unauthenticated service. Run as restricted non-root account/container, disallow access to sensitive local files, restrict egress (allow weights download initially); use only authorized audio. No YouTube extraction or public scraping. Set COVER_DEVICE=cuda only after verifying compatible GPU. Files cleaned after response or failure; interrupted worker may leave temporary files if process killed. No user audio retained intentionally. No cloud account or server provisioned.
App: Plus > Serveur Reprise, set HTTPS base URL and token, Instru > Reprise, choose an authorized file. The original and accompaniment are PCM16 stereo at 44.1 kHz, same exact sample count. 100 MiB and 10 minute limits. Demucs quality is model-dependent; residual vocals possible. Server syntax and Android pair tests in CI; actual inference and deployment not yet verified.
