"""Offline, size-first Vorbis conversion. Originals stay in the developer tree."""
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from io import BytesIO
import json, subprocess, sys
import numpy as np
import soundfile as sf

session, ffmpeg, inputs, output = sys.argv[1:]
src = Path(inputs) / 'assets/pyrion/sounds'
out = Path(output)
masters = json.loads(Path(__file__).with_name('masters.json').read_text(encoding='utf8'))
RATE = 8000


def meter(x):
    peak = float(np.abs(x).max())
    rms = float(np.mean(x * x, dtype=np.float64))
    if not np.isfinite(peak) or rms <= 0:
        raise ValueError('invalid or silent original')
    return 20*np.log10(peak), 10*np.log10(rms)


def convert(file):
    rel = file.relative_to(src).as_posix()
    key = rel.removeprefix('album/').removesuffix('.ogg')
    master = Path(session) / masters[key] if session != '-' and key in masters else file
    original = file.read_bytes()
    x, sr = sf.read(BytesIO(original), dtype='float32', always_2d=True)
    before = meter(x)
    duration, channels = len(x)/sr, x.shape[1]
    if master != file:
        x, sr = sf.read(master, dtype='float32', always_2d=True)
        if x.shape[1] != channels or abs(len(x)/sr-duration)>1/sr:
            raise ValueError(f'Wrong master: {key}')
    # Decode the exact original frame count with libsndfile. FFmpeg CLI decoding alone
    # can trim or append an entire Vorbis packet on short clips.
    def encode(gain):
        args = [ffmpeg, '-nostdin', '-v', 'error', '-xerror', '-f', 'f32le', '-ar', str(sr),
                '-ac', str(channels), '-i', 'pipe:0', '-i', str(file), '-map', '0:a:0',
                '-map_metadata', '-1', '-map_metadata:s:a:0', '1:s:a:0',
                '-af', f'aresample={RATE},volume={gain}dB', '-ar', str(RATE),
                '-c:a', 'libvorbis', '-q:a', '-1', '-fflags', '+bitexact', '-f', 'ogg', 'pipe:1']
        data = subprocess.run(args, input=x.tobytes(), stdout=subprocess.PIPE, check=True,
                              creationflags=getattr(subprocess, 'CREATE_NO_WINDOW', 0)).stdout
        y, rate = sf.read(BytesIO(data), dtype='float32', always_2d=True)
        if rate != RATE or y.shape[1] != channels or abs(len(y)-duration*rate)>1.01:
            raise ValueError(f'Timing/channel change: {rel}, {len(y)} vs {duration*rate}')
        return data, len(y)/rate, meter(y) if np.any(y) else (-np.inf,-np.inf)
    data, seconds, (peak,rms) = encode(0)
    if peak>-.3:
        data, seconds, (peak,rms) = encode(-peak-1.5)
    # Avoid losing short high-frequency warning cues. Only copy when conversion fails
    # an audible-level check or actually increases the size of a tiny original.
    keep = 'size' if len(data)>=len(original) else 'levels' if peak>=0 or rms<before[1]-6 else ''
    if keep:
        data, seconds, (peak,rms) = original, duration, before
    dest = out / 'sounds' / rel
    dest.parent.mkdir(exist_ok=True, parents=True)
    dest.write_bytes(data)
    return dict(file=rel, master=master!=file, keep=keep, original=len(original), encoded=len(data),
                peak=round(peak,3), deltaRms=round(rms-before[1],3), driftMs=round(1000*(seconds-duration),5))


with ThreadPoolExecutor(max_workers=4) as pool:
    rows = list(pool.map(convert,sorted(src.rglob('*.ogg'))))
(out/'report.json').write_text(json.dumps(rows,indent=2)+'\n',encoding='utf8')
for group in ['music','beds','phrase','sfx']:
    items = [r for r in rows if (r['file'].split('/')[1] if r['file'].startswith(('album/music/','album/beds/','album/phrase/')) else 'sfx')==group]
    print(group,len(items),sum(r['original'] for r in items),'->',sum(r['encoded'] for r in items),
          'retained',sum(bool(r['keep']) for r in items),'masters',sum(r['master'] for r in items))
print('Max peak',max(r['peak'] for r in rows),'max drift (ms)',max(abs(r['driftMs']) for r in rows))
