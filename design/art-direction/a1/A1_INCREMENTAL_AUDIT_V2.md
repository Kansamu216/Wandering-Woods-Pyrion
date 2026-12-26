# A1 第二批增量优化审计

本报告比较第二批写入前快照与当前正式资源，确认第二批只调整既有不透明像素。

候选文件数为 12。总像素改动为 39。透明度改动为 0。

| 文件 | 改动像素 | 透明度改动 | 尺寸 |
| --- | ---: | ---: | --- |
| `block/pyrion_ore.png` | 4 | 0 | 16x16 |
| `block/pyrion_ore_1.png` | 4 | 0 | 16x16 |
| `block/pyrion_ore_2.png` | 4 | 0 | 16x16 |
| `block/rich_pyrion_ore.png` | 4 | 0 | 16x16 |
| `block/rich_pyrion_ore_1.png` | 4 | 0 | 16x16 |
| `block/rich_pyrion_ore_2.png` | 4 | 0 | 16x16 |
| `block/cloudcrown_log_furrow.png` | 3 | 0 | 16x16 |
| `block/cloudcrown_log_ridge.png` | 2 | 0 | 16x16 |
| `block/cloudcrown_log_split.png` | 2 | 0 | 16x16 |
| `block/cloudcrown_log_lichen.png` | 2 | 0 | 16x16 |
| `block/cloudcrown_planks.png` | 4 | 0 | 16x16 |
| `block/cloudcrown_sapling.png` | 2 | 0 | 16x16 |

验证结果：第二批资源已经写回正式资源，构建、资源审计和首领验证均通过。
