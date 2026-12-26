# Audio maintenance

The playable release uses one JAR. Compressed OGG files are checked in under
`src/main/resources/assets/pyrion/sounds` and are packed by the ordinary `jar`
task.

- `verifyAudioAssets` checks the embedded library.
- `compactAudio` regenerates compressed OGG files when FFmpeg and Python are available.
- `tools/playtest` uses `trip=audio` to decode and play the embedded library in an isolated client.

The former Lite, Full, and soundtrack resource-pack flow has been retired. The
old split script and soundtrack pack metadata are not part of the release path.
