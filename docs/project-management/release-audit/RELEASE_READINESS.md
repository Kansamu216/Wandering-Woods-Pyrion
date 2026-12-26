# Wandering Woods: Pyrion 发布收尾报告

更新时间为 2026 年 12 月 26 日。

## 当前结论

项目已经达到首个公开 Alpha 的构建候选状态。建议上传的主文件是：

```text
build/libs/pyrion-0.1.0-alpha.1.jar
```

玩家发布只提供模组 JAR。JAR 已包含游戏运行所需的轻量音频。`audio/packages/Wandering-Woods-Pyrion-Audio-Release.zip` 是未加密的内部素材归档，安装模组不需要它，也不应作为第二个玩家发布包。

## 已完成检查

- `.\gradlew.bat build` 通过
- `node tools/alpha-audit.cjs` 通过，`issues: 0`
- `node tools/boss/verify.cjs` 通过
- `node tools/worldgen/verify.cjs --offline` 通过，270 个必需 GameTest 全部通过
- 139 个声音事件与 `sounds.json` 一致
- 287 个最终 OGG 已打入 JAR
- JAR 内旧音频路径为 0
- NeoForge 元数据已经配置 `pyrion.png`
- 项目主页已经写入模组元数据
- 开发客户端启动回归通过，资源重载和音频引擎初始化正常
- 四个蘑菇方块的 blockstate、方块模型和物品模型缺失问题已经修复
- 发布 JAR 已同步覆盖 `artifacts/builds`

## 构建物信息

| 项目 | 值 |
| --- | --- |
| 文件 | `pyrion-0.1.0-alpha.1.jar` |
| 大小 | 12,171,018 bytes，约 11.61 MiB |
| 音频资源 | 287 个 OGG，约 7.35 MiB |
| 音频整理包 | 18.35 MiB |
| 玩家发布包数量 | 1 个模组 JAR |
| 玩家发布包上限 | 20 MB |
| SHA-256 | `E9F4B656299B140FC9760F5FD68ACC398F04E9F7F0BDA32C331CF807372EEA13` |

## 已落地的像素标识

标识采用手工像素网格方案，源文件和导出文件都在仓库内。

- `branding/pixel/render-pixel-brand.ps1`
- `branding/pixel/pyrion-pixel-mark.svg`
- `branding/pixel/pyrion-pixel-icon.svg`
- `branding/pixel/pyrion-wordmark-dark.svg`
- `branding/pixel/pyrion-wordmark-light.svg`
- `branding/pixel/pyrion-wordmark-zh.svg`
- `branding/pixel/pyrion-pixel-mark-mono-light.svg`
- `branding/pixel/pyrion-pixel-mark-mono-dark.svg`
- `branding/pixel/pyrion-pixel-banner.svg`
- `branding/exports/pyrion-pixel-icon-32.png`
- `branding/exports/pyrion-pixel-icon-64.png`
- `branding/exports/pyrion-pixel-icon-128.png`
- `branding/exports/pyrion-pixel-icon-256.png`
- `branding/exports/pyrion-pixel-icon-512.png`
- `branding/exports/pyrion-pixel-mark-128.png`
- `branding/exports/pyrion-pixel-mark-256.png`
- `src/main/resources/pyrion.png`

图标由 32×32 网格逐格绘制，再用最近邻方式导出更大尺寸。没有使用 AI 绘图，没有加入加密或隐藏资源。

## 发布前仍需人工确认

1. 在干净的 Minecraft 1.21.1 NeoForge 实例中安装 JAR 并启动一次客户端。开发客户端启动回归已经通过。
2. 确认 CurseForge、Modrinth 或 GitHub Issues 的长期反馈地址。
3. 固定 Create、Flywheel、JEI、机械动力航空学和 Sable 的公开支持矩阵。
4. 从 `docs/media` 选择公开截图，并确认截图中的第三方内容可以公开使用。
5. 把本次工作区修改整理成一个 Git 提交，再生成最终上传文件和 SHA-256。

## 已知限制

- `gradlew test` 没有 Java 单元测试源。当前验证依赖资源审计、首领验证和 GameTest。
- 当前完成的是开发客户端启动回归，完整游玩体验和第三方发布平台上传尚未在本地执行。
- `artifacts/builds` 已被当前 JAR 覆盖。根目录的历史 `assets` 与 `data` 镜像仍属于本地忽略内容，已确认不进入构建 JAR，发布时不要上传。
- Gradle 仍提示未来 Gradle 10 的弃用警告，不影响当前 NeoForge 构建。
