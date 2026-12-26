# 音频资料

`packages` 只保留一个玩家发布包 `Wandering-Woods-Pyrion-Audio-Release.zip`。它被加入 Git 忽略规则，原因是其中包含大量音频素材。

发布包内统一使用压缩后的 OGG。音乐为单声道 24 kbps，游戏音效为单声道 16 kbps。包内包含区域配乐、环境声、短乐句、首领音乐、模组音效和声音索引。

原始 WAV、FLAC、战斗分轨、重复试听文件和旧版本对照文件已经从发布包中移除。

`design` 保存声音索引、素材来源、使用记录和试听分析数据。

当前模组资源中的声音仍沿用代码基线里的命名。下一阶段需要把发布包中的最终版本逐项映射到 `src/main/resources/assets/pyrion/sounds.json` 与事件调用点，完成后再把选定的 OGG 文件放回模组资源目录。
