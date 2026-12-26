# Forge 1.20.1 audio migration report

## Scope

This report covers only
`C:\Users\26703\Documents\Codex\2026-12-20\new-chat-3\ports\1.20.1-forge-porting`.
The reference assets were read from `D:\Minecraft-1.21.1-Mod`. The main mod
was not modified, no new audio was generated, and nothing was pushed.

Only OGG files referenced by the reference `assets/pyrion/sounds.json` were
copied. The copied files preserve the `assets/pyrion/sounds` directory layout
and filenames.

## Event-key coverage

The reference manifest and the Forge registration list contain the same 413
sound-event keys.

| Check | Result | Status |
| --- | ---: | --- |
| Expected event keys | 413 | passed |
| `sounds.json` event keys | 413 / 413 | passed |
| Forge registered event keys | 413 / 413 | passed |
| Extra or missing key mismatch | 0 | passed |

The verification task fails if the expected count is not met or if the
manifest and registration sets differ.

## OGG migration and coverage

The reference manifest contains 673 unique OGG references. All 673 referenced
files existed in the reference source and were copied into the Forge port.
No unreferenced OGG files were copied.

| Check | Result | Status |
| --- | ---: | --- |
| Unique OGG references in manifest | 673 | passed |
| OGG files in Forge port source | 673 | passed |
| Source OGG bytes | 13,684,384 | passed |
| Referenced OGG files in final JAR | 673 / 673 | passed |
| Final JAR OGG coverage | 100% | passed |
| OGG bytes in final JAR | 13,684,384 uncompressed | passed |
| OGG bytes in final JAR ZIP entries | 13,191,172 compressed | observed |
| Missing referenced OGG files | 0 | passed |
| Extra unreferenced OGG files | 0 | passed |

The final JAR is
`build/libs/pyrion-forge-1.20.1-0.1.0-alpha.5-1.20.1.jar` and contains 673
OGG entries. Its file size is 13,390,438 bytes.

## Automated verification

`verifyAudioCoverage` writes
`build/reports/pyrion-audio-coverage.json`. It checks all of the following

- 413 expected event keys
- 413 keys in `sounds.json`
- 413 Forge registration keys
- 673 unique referenced OGG files
- exact source OGG scope with no missing or extra files
- exact final JAR OGG scope with no missing or extra files
- OGG entry count and byte totals in the final JAR

The required command completed successfully on December 26, 2026 with the
locally installed JDK 25.

```text
.\gradlew.bat clean check build

BUILD SUCCESSFUL
Pyrion audio coverage: 413/413 event keys, 673/673 referenced OGG files in JAR, 13684384 bytes
```

The default JDK 21 invocation could not configure Forge Gradle because the
local toolchain resolver requested Java 25 without a download repository. The
build was rerun successfully with the installed JDK 25. Existing Forge 1.20.1
deprecation warnings remain and do not fail the build.
