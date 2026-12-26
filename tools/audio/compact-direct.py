"""Compress the checked-in OGG assets with FFmpeg.

This tool intentionally uses only the Python standard library. The compressed
files are ordinary Minecraft OGG resources and remain reproducible in a clean
checkout when FFmpeg is available.
"""

from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import json
import os
import shutil
import subprocess
import sys


def main() -> int:
    if len(sys.argv) != 5:
        print("usage: compact-direct.py <ffmpeg> <input-dir> <output-dir> <sample-rate>", file=sys.stderr)
        return 2

    ffmpeg, input_dir, output_dir, sample_rate = sys.argv[1:]
    source = Path(input_dir)
    destination = Path(output_dir)
    rate = int(sample_rate)
    if not source.is_dir():
        raise SystemExit(f"missing audio directory: {source}")
    if shutil.which(ffmpeg) is None and not Path(ffmpeg).is_file():
        raise SystemExit(f"FFmpeg was not found: {ffmpeg}")

    files = sorted(source.rglob("*.ogg"))
    if not files:
        raise SystemExit(f"no OGG files under {source}")

    def convert(path: Path) -> dict:
        relative = path.relative_to(source)
        target = destination / relative
        target.parent.mkdir(parents=True, exist_ok=True)
        temporary = target.with_suffix(".tmp.ogg")
        command = [
            ffmpeg,
            "-nostdin",
            "-y",
            "-v",
            "error",
            "-i",
            str(path),
            "-map_metadata",
            "-1",
            "-ar",
            str(rate),
            "-c:a",
            "libvorbis",
            "-q:a",
            "-2",
            str(temporary),
        ]
        try:
            subprocess.run(command, check=True, creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
            encoded_size = temporary.stat().st_size
            original_size = path.stat().st_size
            keep_original = encoded_size >= original_size
            shutil.copy2(path if keep_original else temporary, target)
            return {
                "file": relative.as_posix(),
                "original": original_size,
                "encoded": target.stat().st_size,
                "keptOriginal": keep_original,
            }
        finally:
            temporary.unlink(missing_ok=True)

    workers = min(4, max(1, os.cpu_count() or 1))
    with ThreadPoolExecutor(max_workers=workers) as pool:
        report = list(pool.map(convert, files))
    destination.mkdir(parents=True, exist_ok=True)
    (destination / "report.json").write_text(
        json.dumps(report, indent=2, ensure_ascii=False) + "\n",
        encoding="utf-8",
    )

    original_total = sum(item["original"] for item in report)
    encoded_total = sum(item["encoded"] for item in report)
    retained = sum(item["keptOriginal"] for item in report)
    print(
        f"Compressed {len(report)} OGG files "
        f"{original_total / 1048576:.2f} MiB -> {encoded_total / 1048576:.2f} MiB "
        f"({retained} kept at original size)"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
