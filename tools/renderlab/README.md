# 工坊、锻造傀儡和沉城双灵渲染实测

> 以下对照实验保留原测试版本和本机路径。Beta 1 的构建与安装见[发布说明](../../RELEASING.md)，本体已包含资源和压缩音频。

## 历史实验 · JAR 的资源保护对照

在工程根目录的 PowerShell 7 使用四个未占用的连续编号。脚本启动四次隔离客户端，顺序为明文、加密、加密、明文。两端从同一正式 JAR 派生，额外挂载实验代码。客户端在标题画面和重载后读取模型与贴图、校验动画元数据，再核对 240 台设备的生产、主画面、阴影和实例恢复。控制包仅用于开发。已有 62 至 65 号结果可用第二行复算，将新场次编号换为未占用的起点。

```powershell
./tools/renderlab/art-pair.ps1 -PyrionJar 'D:/Pyrion-Engine/bridge/build/libs/pyrion-kinetics-0.3.0-alpha.4.jar' -Start 70
node tools/renderlab/art-report.cjs 62
```

新一批运行完毕将报告命令的 62 换为对应起点。输出位于 build/renderlab/art-comparison，页面相对引用原场次目录。

## 千台巡检

先在独立引擎目录运行 bench/packs.ps1 准备基线，然后运行 bench/tour-packs.ps1 核验额外三款光影。额外包只存入 build/p1-packs/extra。回到完整工程选择未占用的同号场次，两端串行启动。

```powershell
$jar='D:/Pyrion-Engine/bridge/build/libs/pyrion-kinetics-0.3.0-alpha.4.jar'
./tools/renderlab/run.ps1 millxref21 -Shader Photon
./tools/renderlab/run.ps1 millxwalk21 -Shader Photon -PyrionJar $jar -Laps 15
node tools/renderlab/tour-report.cjs 21
```

- Shader 可选 Complementary、BSL、Photon、MakeUp。Photon 显式开启方块实体投影。两端应使用相同宿主代码、包、选项、分辨率和驱动。每组核对第一圈，不把长测后续圈混入对照。生成目录为 build/renderlab/factory-tour，相对引用相邻场次的 captures。保留 zip 指纹、客户端日志及整个场次目录。
- 每圈 42 秒。全景 4 秒、下降 4 秒、沿工坊横移 15 秒、转场 3 秒、旋转结构 3 秒、带线 5 秒、蒸汽动力 3 秒、返回 5 秒。13 区块，时刻 3400，第一人称旁观者，无碰撞。先热机 12 秒，全部计时结束后取 13 张近景与全景截图。相机一致但动画相位未锁定。
- AnimationLine 的 23 个传动点包括侧向轴承和水轮。真实配方加脚本补料，测试玩家触发砧和研究台，水轮从曲柄取力，储罐预填。审计用 mill.txt 的进度、转速与帆状态，加日志中 ANIMATION 的产出。主画面和阴影计数来自锻造台渲染回调。只据此判断投影阶段是否存在，模型本身需看同机位对照。
- tour.csv 是连续帧间隔，单位纳秒。memory.csv 约每秒取样，缺测为 -1。GC 时间和回收结束时刻为毫秒，内存为字节。NVX 可用量对应整张卡。engine.csv 的镜像容量与 Flywheel 跟踪值有重叠，不能相加。savedSectionBytes 为稀疏更新相对相同光照区全传节省的累计字节数。仪表不触发 GC。长测可将 Laps 设为 86，约一小时。

## 千台工坊

依次使用未占用的编号。保留每个场次的 .log 和同名目录，报告从日志提取测量期完整 500 帧区间。旧版为可选对照。脚本在客户端确认 504 台锻造台和 504 台冲压机全部产出、12 台蒸汽机输出动力、24 条传送带到货和 6 组旋转结构运动后才预热。不要在测量期间并行启动其他客户端或构建。

```powershell
$lib='D:/Pyrion-Engine/bridge/build/libs'
./tools/renderlab/run.ps1 millxlive11
./tools/renderlab/run.ps1 millxbase11 -PyrionJar "$lib/pyrion-kinetics-0.3.0-alpha.2.jar"
./tools/renderlab/run.ps1 millxpyrion11 -PyrionJar "$lib/pyrion-kinetics-0.3.0-alpha.3.jar"
./tools/renderlab/run.ps1 millxlive12
./tools/renderlab/run.ps1 millxpyrion12 -PyrionJar "$lib/pyrion-kinetics-0.3.0-alpha.3.jar"
node tools/renderlab/works-report.cjs millxlive11 millxbase11 millxpyrion11 millxlive12 millxpyrion12
```

最后一场 millxpyrion 的 captures/works.html 与 works.json 为报告。画面、产量和实际后端分组核对，帧率与 P99 由原始帧数据计算。

## Pyrion 与 Iris Flywheel Compat 对照

使用空闲编号，先从独立引擎工程构建 bridge 模组。下列命令在本体根目录运行。各自建立新存档，只向隔离目录安装对应模组。第一轮原插件、无兼容层、仅 Pyrion、共存，第二轮反向复测主对照。独立后端在计时结束后另做资源重载验证。

```powershell
$jar='D:/Pyrion-Engine/bridge/build/libs/pyrion-kinetics-0.3.0-alpha.2.jar'
./tools/renderlab/run.ps1 milllive31
./tools/renderlab/run.ps1 millfallback31
./tools/renderlab/run.ps1 millpyrion31 -PyrionJar $jar
./tools/renderlab/run.ps1 millboth31 -PyrionJar $jar
./tools/renderlab/run.ps1 millpyrion32 -PyrionJar $jar
./tools/renderlab/run.ps1 milllive32
node tools/renderlab/iris-report.cjs milllive31 millfallback31 millpyrion31 millboth31 millpyrion32 milllive32
```

最后一个 millpyrion 的 captures/iris.html 和 iris.json 包含统计及截图链接。配置指纹忽略 Iris 写入的时间注释。近景在性能测量后拍摄。共存组要求原插件接管，单独 Pyrion 组要求 pyrion:iris_instancing，回退组要求 flywheel:off。

## 混合工坊

每次选择空闲编号，逐场等待隔离客户端退出。脚本搭建 12 × 10 组双工位，驱动曲柄、补料及收取成品，逐台确认生产。保留每场 captures 目录以便报告读取。示例使用相反顺序的两场交替测试和两场独立复测。

```powershell
./tools/renderlab/run.ps1 millpair11
./tools/renderlab/run.ps1 millpair12
./tools/renderlab/run.ps1 milllive11
./tools/renderlab/run.ps1 millfallback11
node tools/renderlab/mill-report.cjs millpair11 millpair12 milllive11 millfallback11
```

报告在第一个 milllive 的 captures/mill.html 和 mill.json。millpair 每 10 帧切一段，奇数场用 ABBA BAAB，偶数场交换 A 和 B。FULL 在交替场为旧钢坯路径，NEXT 为定型钢坯实例化。milllive 使用当前完整渲染。millfallback 仅在新建隔离实例里不复制 Iris Flywheel Compat，预期光影开启且 Flywheel 关闭。若引入自研光影后端，需另设试验组并保留回退对照。

附加场景可用 millhall11 空场、millown11 自研线、millcreate11 机械动力线、milldry11 无光影混合。mill11 比较旧路径、略过锻造台原生绘制、仅略过原生阴影绘制。单场 FULL 代表当时版本的完整显示。历史 millown01 和 milldry01 采集于优化前。frames.csv 记录帧耗时与锻造台原生绘制 CPU 耗时，gpu.csv 每 7 帧抽测一次，ticks.csv 含集成服脚本开销。mill.txt 记录产量、后端与 Visual 数。

## 锻炉实战

使用空闲编号，逐场等待客户端关闭再编译。脚本建立隔离存档，普通难度，在真实锻炉激活封印，控制生存玩家移动、瞄准和攻击。测试生命值为 512，用于保持交战。附加 FFmpeg 参数可在计时完成后按游戏时间另录 12 秒。报告检查两次绘制、共享命中、双脚和双方扣血。

```powershell
./tools/renderlab/run.ps1 gpufight11
./tools/renderlab/run.ps1 gpufight12 -Ffmpeg (Get-Command ffmpeg.exe).Source
node tools/renderlab/fight-report.cjs gpufight11 gpufight12
```

最后一场的 captures 目录中有 fight.html 和 fight.json。独立蒙皮验证在 D:\Pyrion-Engine 下执行 `./gradlew.bat --offline -PcoreOnly :instances:probeSkin "-PskinDir=D:/Minecraft-1.21.1-Mod/build/renderlab/gpufight12/captures"`。只测刚性变换和反馈写入。

## 锻造傀儡 GPU 诊断

每次选用未用过的编号，按顺序执行。前两场定位开销，后两场比较同场表现，最后另跑 fly 场次确认正式 AUTO。所有 GPU 模式只在 lab 源集替换渲染器，保留相同的模型、摄影机、动作时间线和光影质量。

```powershell
./tools/renderlab/run.ps1 gpu11
./tools/renderlab/run.ps1 gpudry11
./tools/renderlab/run.ps1 gpupair11
./tools/renderlab/run.ps1 gpupair12
node tools/renderlab/gpu-report.cjs gpu11 gpudry11 gpupair11 gpupair12
./tools/renderlab/run.ps1 fly21
```

在 build/renderlab 下最后一个 gpupair 目录中打开 gpu.html 与 gpu-stats.json。报告检查场次完整性、光影包、后端、文件指纹、阶段时间戳、关键帧和双脚。gpupair 先后顺序按编号奇偶互换。FULL 是上一版光影预烘焙合批，MAIN 在同一场景仅略过傀儡渲染器的阴影调用，EMPTY 略过傀儡渲染器，保留实体和模拟。NEXT 走正式 AUTO。gpudry 为无光影下强制使用 FULL 的诊断，排除自动切换到实例化的影响。

每 11 帧从渲染开始到结束采一组 GL_TIMESTAMP，分界为 AFTER_SKY、AFTER_ENTITIES、AFTER_WEATHER、AFTER_LEVEL。只读已就绪的查询，测量时不等待 GPU 或写盘。gpu.csv 各列是自本帧起点累计的纳秒数，阶段含排队、等待和延后提交，不能将某个区间直接等同于单一着色器。frames.csv 中主画面和阴影提交为 CPU 线程用时，帧率包含全部帧。check.csv 只记录预热抽查的模型顶点，保留面需要与旧路径的同姿态四顶点逐项一致。gpu-gc.log 和 uptime_ms 用于核对长帧时刻，重叠只能说明时间接近。首次两场 gpupair01、02 每轮 118 刻，无 GC 记录。后续每轮 236 刻，减少预热检查的临时分配，补充 GC 日志。

## 锻造傀儡的关节与光影

选择一奇一偶两个未使用的编号。每次运行自动创建隔离场景，退出后再开始下一场。

```powershell
./tools/renderlab/run.ps1 rig21
./tools/renderlab/run.ps1 rig22
node tools/renderlab/rig-report.cjs rig21 rig22
```

在末场的目录中打开 rig.html，数据见 rig-stats.json。四种方式分别为原合批（BATCHED）、预烘焙合批（光影 AUTO）、普通实例化和双腿使用 InstanceTree 的实例化。分别跑正序和倒序，每轮以跳砸第 5 刻为起点，覆盖 236 刻，保留所有慢帧。两场对调开场方式。每场取 36 张关键帧，图片读回、写盘和一致性检查都在计时外。

RigVisual 只在 rig 场次替换实体 Visual。预热期间每 11 帧抽查同一姿态的大腿、两只销轴、小腿、脚踝和靴子，以及预烘焙网格的顶点属性。原骨架根节点已经按 1/16 缩放，树节点传入局部平移时需要抵消额外的 1/16。可见性、矩阵、位置和法线任一异常都会中止。探针读取 Flywheel 1.0.7 的 BaseInstancer.changed，统计本次涉及的模型组中置位的实例与连续区间。扩容、移除及后续的后端操作会改变实际上传量。更换 Flywheel 版本时复核这个内部字段。

## 沉城双灵

每次选一个未使用过的场次编号。电影模式需要本地支持 libx264 的 FFmpeg。试玩模式等待玩家按 K 开战或重新挑战，只加载新版。四种模式均通过脚本新建隔离存档并进入实际生成的沉城。试玩没有夜视，开启时有水下呼吸和等待保护。试玩和采样代码均不进入发行包。

```powershell
./tools/renderlab/run.ps1 scout10
./tools/renderlab/run.ps1 movie10 -Ffmpeg (Get-Command ffmpeg.exe).Source
./tools/renderlab/run.ps1 tide10
node tools/renderlab/tide-report.cjs tide10 movie10
./tools/renderlab/run.ps1 duet10
```

采样与录像使用相同的固定机位、53 度视场角、关闭夜视和固定目标。服务器驱动 400 刻连续动作，保留双灵的模型、掌心、真实水刃与地形遮挡。scout 只抓新版关键帧。movie 使用每秒 10 刻为读回留时间，按每刻 3 帧、每秒 60 帧输出各 20 秒的无声 before.mp4 和 after.mp4。重复帧记入 record.csv。tide 在每秒 20 刻下依次跑旧、新、新、旧各一轮，不录制。窗口标题区分模式。tide.csv 记录逐帧耗时及主画面和阴影阶段的 FxBatch 面数。两个实体持续参与模拟，外围精灵在部分帧离开视野。

stats.json 汇总总帧数除以总秒数得到的 FPS、P99 帧时间与图元数。只统计双灵特效提交量，帧时间覆盖全场，不单独估算 GPU 时间。2026-12-21 的 movie03 和 tide03 在 RTX 4070 SUPER、i5-14600K 上使用下文光影包。未测其他显卡与光影组合。

## 工坊和锻造傀儡

启用本体实例化时，工坊预热会排入一次 `FlywheelProbe`，使用当前后端校验按模型复用、回收多余部件、隐藏后恢复、卸载和原地换模。换模后还会核对位置与亮度。日志应出现 `[LAB] Flywheel recycler + model transfer passed`。探针在采样前清空实例。仅探针检查 1.0.7 内部句柄，升级 Flywheel 时应复核。该检查使用临时模型，不能覆盖真实风帆的所有装拆顺序。

这是开发用客户端测试。只有指定 `-PrenderLab` 才编译 lab 源集。每次用未使用过的场次名在 build/renderlab 下创建新游戏目录和新存档，进入固定种子的超平坦世界，结束后自动退出。脚本不读取玩家存档。

## 复测

从本体工程根目录运行。实验依赖本机的 Create 及离线依赖镜像。光影测试包默认取自 D:/Pyrion-Engine/build/p1-packs，也可以用 -PackRoot 指定本地目录。保留 mods 下的 Iris 和 Sodium，optional 下的 Iris Flywheel Compat，config 下的 iris.properties，以及 shaderpacks 下的 Complementary Reimagined r5.10.1 与 ENTITY_SHADOW=2 配置。不要把这些文件放入发布包。

```powershell
foreach ($scene in 'direct10','force10','fly10','native10','plain10') {
    ./tools/renderlab/run.ps1 $scene
}
node tools/renderlab/report.cjs direct10 force10 native10 plain10 fly10
```

| 前缀 | 光影 | 工坊 | 锻造傀儡 |
| --- | --- | --- | --- |
| direct | 开 | 普通绘制 | 普通合批 |
| force | 开 | Flywheel | 强制实例化 |
| fly | 开 | Flywheel | 自动选择合批 |
| native | 关 | 普通绘制 | 普通合批 |
| plain | 关 | Flywheel | 自动选择实例化 |

普通绘制仅禁用 Pyrion 的可视化注册。所有场次保留同一套 Create、Flywheel、Iris 和兼容模组。客户端选项为 1920×1080、视距和模拟距离均为 5、视场角 68、ULTRA、关闭垂直同步。脚本在测试世界隐藏界面，固定正午，每个画面预热 12 秒，采样 17.7 秒。场景结束后才抓图。暂停、存档目录冲突、演员或机器失同步会中止测试。

## 证据与解读

- 打开 build/renderlab/index.html 选择两组场次。统计在 stats.json，包文件指纹在 packs.json，各场次 captures 下保留 CSV、PNG 和同步记录。清理 build 前另存需要的证据。
- 工坊的 6 条传动线用正反向手摇柄驱动，客户端核对 264 根轴、78 个齿轮箱、18 个水轮、6 个摇柄和 6 台锻造台。同步计数包括整条传动线，部分机器可能被遮挡。
- 傀儡在独立场地循环跳砸、快斩和上挑。动作、位移、渲染器与预警使用游戏代码，战斗 AI 由固定时间表代替。用 VAULT_0.txt 的 flw 字段核实模型路径，field 和 stamp 分别代表场着色器与像素图集。实体的可视化对象可以存在但不发出实例，不能用 entities 列判断模型走哪条路径。
- 平均 FPS 按总帧数除以采样时长计算，P99 为第 99 百分位帧时间。计时覆盖相邻客户端帧间隔，无法单独给出 GPU 耗时。脚本在采样结束后另取命中前 5 刻、命中刻和命中后 4 刻的画面，游戏刻一致，子帧未锁定。比较新旧代码与比较同一版开关时需要分开计算。
