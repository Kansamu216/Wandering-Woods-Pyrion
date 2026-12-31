"""Read-only Pyrion 1.21.1 preview check (Python 3.9+, standard library).

From the project root, replace candidate.jar with the merged JAR path:
python tools/check-preview-pack.py --baseline build/libs/pyrion-0.1.0-alpha.5.jar --candidate candidate.jar --foley outputs/pyrion-foley-1229/forge-v2/Pyrion-Natural-Foley-1.21.1-v2.zip --journal outputs/zh-cn-draft-1229/Pyrion-zh_CN-light.zip

Pyrion-zh_CN-trial.zip is also supported. Exit 0 on success, 1 on mismatch
or unreadable input, 2 on usage error. Ignore ZIP metadata and empty directories.
"""

import argparse
import json
import sys
import zlib
from zipfile import BadZipFile, ZipFile

SOUNDS = "assets/pyrion/sounds/"
MUSIC = SOUNDS + "album/music/"
PHRASES = SOUNDS + "album/phrase/"
JOURNAL = "assets/pyrion_journal/lang/zh_cn.json"
LANGUAGES = {JOURNAL, "assets/pyrion/lang/zh_cn.json"}


def files(archive):
    seen = set()
    names = set()
    for entry in archive.infolist():
        name = entry.filename
        if name in seen or name != entry.orig_filename:
            raise ValueError(f"{archive.filename}: duplicate or ambiguous entry {name!r}")
        seen.add(name)
        if entry.is_dir():
            if entry.file_size:
                raise ValueError(f"{archive.filename}: data in directory {name}")
        else:
            names.add(name)
    return names


def overlay(archive):
    names = files(archive)
    if "pack.mcmeta" in names:
        archive.read("pack.mcmeta")  # CRC only. Never replace JAR metadata.
        names.remove("pack.mcmeta")
    return names


def unique_keys(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f"duplicate key {key!r}")
        result[key] = value
    return result


def language(archive, name):
    try:
        data = json.loads(archive.read(name).decode("utf-8-sig"), object_pairs_hook=unique_keys)
        if not isinstance(data, dict) or not data or not all(isinstance(v, str) for v in data.values()):
            raise ValueError("expected a nonempty string map")
        return data
    except ValueError as error:
        raise ValueError(f"{archive.filename}: {name}: {error}") from error


def require_same(label, expected, actual):
    if expected != actual:
        missing = sorted(expected - actual)
        extra = sorted(actual - expected)
        raise ValueError(f"{label}: missing {len(missing)} {missing[:4]}, extra {len(extra)} {extra[:4]}")


def check(base, candidate, foley, journal):
    paths = files(base)
    require_same("candidate files", paths, files(candidate))
    effects = overlay(foley)
    translations = overlay(journal)
    if JOURNAL not in translations or not translations <= LANGUAGES:
        raise ValueError(f"invalid journal overlay: {sorted(translations)}")
    if translations - paths:
        raise ValueError(f"language files absent from baseline: {sorted(translations - paths)}")

    # The 1229 forge-v2 pack covers every non-musical Pyrion OGG.
    sounds = {p for p in paths if p.startswith(SOUNDS) and p.endswith(".ogg")}
    tracks = {p for p in sounds if p.startswith(MUSIC)}
    phrases = {p for p in sounds if p.startswith(PHRASES)}
    if not tracks or not phrases or not effects:
        raise ValueError("missing music, phrases or foley")
    require_same("foley files", sounds - tracks - phrases, effects)

    keys = 0
    changed = 0
    for name in sorted(paths):
        if name in translations:
            expected = language(base, name)
            patch = language(journal, name)
            expected.update(patch)
            actual = language(candidate, name)
            require_same(name, expected.keys(), actual.keys())
            for key, value in expected.items():
                if actual[key] != value:
                    source = "journal" if key in patch else "baseline"
                    raise ValueError(f"{name}: {key!r} differs from {source}")
            keys += len(patch)
            continue

        original = base.read(name)
        if name in effects:
            expected = foley.read(name)
            changed += expected != original
            source = "foley"
        else:
            expected = original
            source = "protected music" if name in tracks or name in phrases else "baseline"
        if candidate.read(name) != expected:
            raise ValueError(f"{name}: differs from {source}")

    print(f"PASS: {len(paths)} files, {len(effects)} effects ({changed} changed), "
          f"{keys} overlay keys in {len(translations)} language files, "
          f"{len(tracks)} tracks and {len(phrases)} phrases unchanged")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--baseline", required=True, metavar="JAR")
    parser.add_argument("--candidate", required=True, metavar="JAR")
    parser.add_argument("--foley", required=True, metavar="ZIP")
    parser.add_argument("--journal", required=True, metavar="ZIP")
    args = parser.parse_args()
    try:
        with ZipFile(args.baseline) as base, ZipFile(args.candidate) as candidate, \
                ZipFile(args.foley) as foley, ZipFile(args.journal) as journal:
            check(base, candidate, foley, journal)
    except (OSError, BadZipFile, ValueError, RuntimeError, EOFError, zlib.error) as error:
        print(f"FAIL: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
