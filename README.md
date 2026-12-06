# GT6CE Scanner

GregTech 6 CE（Minecraft 1.21.1 NeoForge）的探矿仪。移植自 [BioAstroiner 的 gt6scan](https://github.com/bioastroiner/gt6scan)（MIT）。

![扫描地图](screenshot.png)

潜行使用切换模式，普通使用扫描玩家周围已加载的区块并打开地图。点击右侧矿石只显示该种，文字加粗加下划线；「取消高亮」恢复全部。地图上左键复制坐标，右键把坐标打到聊天栏。

可用模式，按潜行使用的切换顺序：无，普通矿石，小型矿石，矿层矿石，基岩矿石，基岩流体，地表岩石，流体。

MV–IV 探矿仪在 GT6CE 电池箱里按 EU 充电。每次扫描消耗 `consumption_rate * 该级电压` EU，见 `run/config/gt6cescan-common.toml`。创造模式不耗电。

## 构建

本目录必须和 [GregTech6CE/GregTech6](https://github.com/GregTech6CE/GregTech6) 放在同一父目录下：

```
GT6CE/
  GregTech6/
  GT6CEScanner/
```

需要 JDK 21。先在父目录的 GregTech6 里打出 NeoForge 包，再构建本模组。本构建读取的是：

`../GregTech6/minecraft/versions/1.21.1-neoforge/build/libs/gt6ce-neoforge-1.21.1-<version>.jar`

```bash
cd ../GregTech6
./gradlew :minecraft:1.21.1-neoforge:jar

cd ../GT6CEScanner
./gradlew build
```

`build` 的产物在 `build/libs/gt6cescan-<version>.jar`。运行开发客户端：

```bash
./gradlew runClient
```

游戏目录是 `run/`。把上面的两个 jar 放进同一个 `mods/` 即可在正式实例里加载；本模组不打包 GT6CE。

# 贡献

如果你发现本模组存在任何问题，或者有可以改进的地方，欢迎随时创建 Issue 或 Pull Request！
