# 音频资料

`packages` 只保留一个内部音频归档 `Wandering-Woods-Pyrion-Audio-Release.zip`。它不属于玩家发布包，玩家只下载模组 JAR。

发布包内统一使用压缩后的 OGG。音乐为单声道 24 kbps，游戏音效为单声道 16 kbps。包内包含区域配乐、环境声、短乐句、首领音乐、模组音效和声音索引。

原始 WAV、FLAC、战斗分轨、重复试听文件和旧版本对照文件已经从发布包中移除。

`design` 保存声音索引、素材来源、使用记录和试听分析数据。

## 模组资源接入

轻量包中的最终 OGG 已经接入模组资源。模组内部只保留选定的游戏内资源，路径统一位于 `src/main/resources/assets/pyrion/sounds/final`。

- `sounds.json` 当前注册 139 个声音事件
- 模组资源内保留 287 个 OGG
- 音频资源体积约为 7.35 MB
- 最终模组 JAR 约为 11.60 MB
- 资源导入映射位于 `design/mod-sound-map.json`
- 可重复导入脚本位于 `tools/audio/integrate-final-audio.ps1`

重新生成资源时，在项目根目录运行：

```powershell
.\tools\audio\integrate-final-audio.ps1 -CleanLegacy
```

脚本会校验 `PyrionSounds` 的注册事件，清理旧的音频目录，复制轻量包中的选定 OGG，并重新生成 `sounds.json`。

内部音频归档仍然保留一个未加密文件 `audio/packages/Wandering-Woods-Pyrion-Audio-Release.zip`，当前大小约为 18.35 MB。模组 JAR 已包含游戏运行所需的轻量音频，安装模组时不需要额外下载或解压这个 ZIP。它只作为开发归档和试听资料使用，不得作为玩家额外安装包发布。
