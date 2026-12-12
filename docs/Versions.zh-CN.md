# Aevum 时域 · Forge 多版本安装指南

**按 Minecraft Java 版游戏版本选择一个 JAR。** 请先备份存档，在测试世界确认效果。联机时，服务端和全部客户端需要相同的游戏、Forge 和 Aevum 版本。先移出旧的 Aevum 文件，再把选中的 JAR 放进实例的 `mods` 文件夹。整合包里同时放入多个版本会造成重复模组。

本表按 1.20.1 起算，截止 2026-12-12。1.20.1 保留已发布的 0.14.0，1.20.2 至 1.21.1 沿用 0.15.0-alpha.1，1.21.3 至 26.4 的 15 份更新为 0.15.0-alpha.2。只覆盖 Forge 正式游戏版本，有些 Forge 加载器本身仍为预览构建。Fabric、NeoForge、基岩版和快照未包含在内。

Java 版在 1.21.11 后采用年份编号，后续为 26.x。游戏版本 1.20.5 与 1.21.2 没有对应的官方 Forge 构建。建议在另外的游戏实例中使用 1.20.6 或 1.21.3。请勿把存档直接降级。[Mojang 版本命名公告](https://www.minecraft.net/en-us/article/minecraft-new-version-numbering-system) · [正式版清单](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json) · [Forge 版本库](https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml)

打开同目录的 [index.html](index.html) 可以离线筛选版本。

## 选包

表中的 Forge 版本是编译时使用的版本。点击游戏版本获取对应 JAR。建议搭配表中指定的 [Forge 安装器](https://files.minecraftforge.net/net/minecraftforge/forge/)。

| 游戏版本 | Forge | Java | 模组版本 | 验证 |
| --- | --- | --- | --- | --- |
| [26.4](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.2/aevum-forge-26.4-0.15.0-alpha.2.jar) | 67.0.4 | 25 | 0.15.0-alpha.2 | 游戏测试 |
| [26.3](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.2/aevum-forge-26.3-0.15.0-alpha.2.jar) | 66.1.11 | 25 | 0.15.0-alpha.2 | 编译检查 |
| [26.2](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.2/aevum-forge-26.2-0.15.0-alpha.2.jar) | 65.1.7 | 25 | 0.15.0-alpha.2 | 编译检查 |
| [26.1.2](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.2/aevum-forge-26.1.2-0.15.0-alpha.2.jar) | 64.1.6 | 25 | 0.15.0-alpha.2 | 编译检查 |
| [26.1.1](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.2/aevum-forge-26.1.1-0.15.0-alpha.2.jar) | 63.0.2 | 25 | 0.15.0-alpha.2 | 编译检查 |
| [26.1](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.2/aevum-forge-26.1-0.15.0-alpha.2.jar) | 62.0.9 | 25 | 0.15.0-alpha.2 | 编译检查 |
| [1.21.11](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.2/aevum-forge-1.21.11-0.15.0-alpha.2.jar) | 61.2.5 | 21 | 0.15.0-alpha.2 | 游戏测试 |
| [1.21.10](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.2/aevum-forge-1.21.10-0.15.0-alpha.2.jar) | 60.1.18 | 21 | 0.15.0-alpha.2 | 编译检查 |
| [1.21.9](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.2/aevum-forge-1.21.9-0.15.0-alpha.2.jar) | 59.0.5 | 21 | 0.15.0-alpha.2 | 编译检查 |
| [1.21.8](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.2/aevum-forge-1.21.8-0.15.0-alpha.2.jar) | 58.1.26 | 21 | 0.15.0-alpha.2 | 编译检查 |
| [1.21.7](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.2/aevum-forge-1.21.7-0.15.0-alpha.2.jar) | 57.0.3 | 21 | 0.15.0-alpha.2 | 编译检查 |
| [1.21.6](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.2/aevum-forge-1.21.6-0.15.0-alpha.2.jar) | 56.0.9 | 21 | 0.15.0-alpha.2 | 编译检查 |
| [1.21.5](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.2/aevum-forge-1.21.5-0.15.0-alpha.2.jar) | 55.1.18 | 21 | 0.15.0-alpha.2 | 编译检查 |
| [1.21.4](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.2/aevum-forge-1.21.4-0.15.0-alpha.2.jar) | 54.1.22 | 21 | 0.15.0-alpha.2 | 游戏测试 |
| [1.21.3](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.2/aevum-forge-1.21.3-0.15.0-alpha.2.jar) | 53.1.16 | 21 | 0.15.0-alpha.2 | 编译检查 |
| [1.21.1](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.1/aevum-forge-1.21.1-0.15.0-alpha.1.jar) | 52.1.21 | 21 | 0.15.0-alpha.1 | 游戏测试 |
| [1.21](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.1/aevum-forge-1.21-0.15.0-alpha.1.jar) | 51.0.33 | 21 | 0.15.0-alpha.1 | 编译检查 |
| [1.20.6](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.1/aevum-forge-1.20.6-0.15.0-alpha.1.jar) | 50.2.15 | 21 | 0.15.0-alpha.1 | 编译检查 |
| [1.20.4](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.1/aevum-forge-1.20.4-0.15.0-alpha.1.jar) | 49.2.13 | 17 | 0.15.0-alpha.1 | 编译检查 |
| [1.20.3](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.1/aevum-forge-1.20.3-0.15.0-alpha.1.jar) | 49.0.2 | 17 | 0.15.0-alpha.1 | 编译检查 |
| [1.20.2](https://github.com/quasar2333/aevum/releases/download/v0.15.0-alpha.1/aevum-forge-1.20.2-0.15.0-alpha.1.jar) | 48.1.0 | 17 | 0.15.0-alpha.1 | 编译检查 |
| [1.20.1](https://github.com/quasar2333/aevum/releases/download/v0.14.0/aevum-forge-1.20.1-0.14.0.jar) | 47.4.10 | 17 | 0.14.0 | 原版沿用 |

## 上手

1. 使用有权限的角色进入测试世界，运行 `/aevum give`。26.4 按原版游戏管理员权限检查，单机请先开启命令，联机需要相应权限。
2. 手持水晶时计，右键或按 **V**。拖动水晶刻度或滑块调半径，滚轮微调。点击脚下、准星、末地主岛或全局选择记录范围。Esc 关闭。B 切换暂停与继续，N 按设定时长倒放，默认五秒。
3. 可直接运行 `/aevum field full 12` 建立半径 12 格的记录区。等几秒，放方块、扔物品或合成一次，再运行 `/aevum free true` 保持观察者自由移动。
4. 用 `/aevum stop` 展开暂停波，`/aevum rewind 5 1` 以一倍速度倒放已有记录。倒放结束后会暂停，`/aevum play` 继续，`/aevum clear` 删除结界与历史。

### 常用操作

| 指令 | 作用 |
| --- | --- |
| `/aevum speed 0.25`、`/aevum speed 4` | 区域慢放或加速，允许 1/16 到 8 倍 |
| `/aevum effects shell`、`/aevum effects tint`、`/aevum effects none` | 保留已有历史，切换仅结界、仅调色或无模组特效 |
| `/aevum freeze none 12` | 立即、静默冻结一个半径 12 格的区域 |
| `/aevum island` | 在末地建立半径 128 格的主岛记录区 |
| `/aevum world full`、`/aevum all full` | 当前维度或全部已加载维度的记录 |
| `/aevum status` | 查看当前状态和历史 |

每个维度同时保留一条时间线。半径可选 2 至 512 格。先开始记录，才能回溯。最多保留 1,200 个模拟刻，内存压力、区块卸载和跨界操作会缩短历史。跨界带走的物品可能锁住与之关联的改动，避免复制。解除结界、替换记录区或退出会影响历史。请使用独立存档测试大范围回溯。

## 回放与渲染

- **实景**使用服务端的世界时间线，可以从新角度观察。自由观察者即使不随镜头移动，背包、经验等已记录状态也会随回溯还原。
- **原画面**是可选的本机视角缓存。开启后会包含手持物、菜单和聊天栏。图像保存在内存中，使用有损压缩，容量上限 128 MiB，负载高时可能丢帧。它不向其他玩家发送屏幕画面。切换前请留意聊天栏隐私。
- **光效**可独立切换。新版的区域暂停、变速和倒放用同一相机分别绘制内外场景，再用两份深度合成。在圈内外同时可见时，GPU 开销会增加。关掉调色后仍保留区域动画控制。
- 投影、手持水晶、六环模型、状态牌、球壳、光晕与回溯画面复用 1.20.1 的图形和几何代码。新版适配了不同渲染接口。物品组件、天气、龙战数据、时钟与权限按目标版本处理。
- [模组 API](https://github.com/quasar2333/aevum/blob/main/docs/API.md) 开放服务端控制、区域和视觉预设。接入方须针对实际目标版本编译，在服务端校验权限。

## 验证范围

1.21.4、1.21.11、26.4 运行了真实客户端场景和服务端组合测试。1.21.1 沿用前一版的客户端启动和服务端组合测试记录。其余标为编译检查的版本仅核验构建、注入、资源文件与着色器。1.20.1 的原始文件保持不变。

本轮未逐版本实测 Complementary、第三方模型与自定义渲染、多人龙战、大范围破坏或极端性能。模组私有时钟、自定义 GPU 历史、透明边界与跨区域因果仍需分别检验。每个版本的画面和性能尚未逐项与 1.20.1 对照确认。请先在测试存档试用。

[测试记录](Ports-tests.md) · [开源仓库](https://github.com/quasar2333/aevum) · [构建说明](https://github.com/quasar2333/aevum/blob/v0.15.0-alpha.2/ports/README.md)
