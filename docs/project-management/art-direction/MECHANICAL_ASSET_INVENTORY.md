# 机械资产盘点

更新时间为 2026 年 12 月 26 日。

## 资源规模

| 资源类型 | 数量 | 说明 |
| --- | ---: | --- |
| `models/block/workshop/*.json` | 168 | 工作台、窑炉、高炉和机械酿造壶的状态模型 |
| 工作态模型 | 78 | 文件名带 `_lit` |
| 非工作态模型 | 90 | 熄灭或基础状态 |
| 机械相关基础方块模型 | 105 | 管路、储罐、齿轮、风帆、灯具和工坊设备 |
| 机械相关方块状态文件 | 29 | 组合状态与方向状态 |
| `textures/block/forge/*.png` | 65 | 共享机械材质库 |
| 机械相关方块贴图 | 27 | 储罐、燃素流、蒸汽口、管路和灯具 |
| 机械相关物品贴图 | 38 | 工坊、储罐、燃素和传动组件 |

## 重点文件族

### 工坊设备

- `models/block/workshop/assembly_table_*`
- `models/block/workshop/forging_table_*`
- `models/block/workshop/kiln_core_*`
- `models/block/workshop/pyrion_blast_furnace_*`
- `models/block/workshop/mechanical_brew_pot_*`

### 储罐和管路

- `models/block/pyrion_tank.json`
- `models/block/pyrion_pipe_core.json`
- `models/block/pyrion_pipe_*.json`
- `models/block/tank_panel_*.json`
- `models/block/tank_window_*.json`
- `models/block/gearbox.json`
- `models/block/hand_crank.json`
- `models/block/drive_shaft.json`
- `models/block/steam_vent.json`
- `models/block/mist_duct*.json`

### 风帆和传动

- `models/block/sail_hub.json`
- `models/block/sail_joint.json`
- `models/block/sail_spar*.json`
- `models/block/sail_canvas*.json`
- `models/block/precision_sail_hub.json`
- `models/block/water_wheel.json`

### 辅助设备

- `models/block/brew_pot.json`
- `models/block/mist_still.json`
- `models/block/research_table*.json`
- `models/block/cave_lamp_*.json`
- `models/block/pyrion_lantern.json`
- `models/block/forge_seal*.json`
- `models/block/crown_stone*.json`

## 当前主要问题

- `block/forge` 共享材质种类丰富，深色金属、旧黄铜和木质材质的层级还可以进一步统一。
- 储罐贴图目前以平面色块和细线为主，需要增加包边、液位、观察窗和接口识别。
- 机械设备的高亮集中在部分核心材质，工作态与熄灭态的视觉差异需要更稳定。
- 管路、齿轮和曲柄的局部结构已经存在，组合后仍需要更明确的连接关系。
- 物品图标与方块设备之间的材质对应关系需要收紧。

## B1 首批处理顺序

1. `pyrion_blast_furnace`
2. `forging_table`
3. `assembly_table`
4. `kiln_core`
5. 共享 `block/forge` 材质中的 `basalt`、`indigo`、`pewter`、`steel_edge`、`hearth`、`copper`

这五组资产先完成材质基线和模型轮廓校正，再把结果扩展到 B2 的储罐和管路。
