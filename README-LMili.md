# DecentHolograms — LMili 适配版

- 原仓：https://github.com/DecentSoftware-eu/DecentHolograms （克隆时 HEAD `f7823d6`，2026-12-16，版本 2.10.3-SNAPSHOT）
- 协议：GPL-3.0，保留原仓 `LICENSE` 与署名（author: d0by）
- 适配基准：MiliMCL/LMili-Plugin-Template 的 universal 调度抽象
  （PlatformDetector / SchedulerAdapter，LMili 统一调度、禁止自建线程）
- 上游已有平台抽象（`PlatformScheduler` + Bukkit/Folia 两实现，Folia 走反射），
  本次在其前面加 LMili 分支，Bukkit/Folia 路径原样保留。

## 改动清单（改 6 个文件，新增 10 个文件，另加本文件）

新增适配层 `plugin/src/main/java/eu/decentsoftware/holograms/lmili/scheduler/`：

- `Platform` / `Cancellable` / `SchedulerAdapter` / `PlatformDetector` /
  `BukkitSchedulerAdapter` / `FoliaSchedulerAdapter` / `LMiliSchedulerAdapter` /
  `Schedulers` 自模板（经 ChestSort 版，含 `runAsyncRepeating`）复制并改包名；
  检测顺序 LMili → Folia → Paper → Bukkit，Java 8 兼容。
- 与模板的差异：`FoliaSchedulerAdapter` 改为反射实现。本插件以
  spigot 1.13 compileOnly 编译，直接引用 Folia API 类型需引入
  Paper/Folia API 依赖，会与 spigot 的 `org.bukkit` 类重复；
  反射与上游 `FoliaPlatformScheduler` 的做法一致，且该类仅在
  检测到 Folia 后才加载。

调度调用改走适配层：

- 新增 `platform/bukkit/scheduler/LMiliPlatformScheduler` 实现上游
  `PlatformScheduler`：global 走统一调度延迟（0 tick 起，保证句柄可取消）；
  forPlayer 先统一调度延迟、再跳玩家所属线程（玩家已离开则丢弃）；
  async 系列走 `runAsync` / `runAsyncDelayed` / `runAsyncRepeating`。
- `BukkitPlatformFactory.getScheduler`：LMili 检测在 Folia 分支之前
  （LMili 是 Folia 系，上游探测会判为 FOLIA）。
- `display/DisplayUpdateScheduler`：上游自建单线程
  `ScheduledExecutorService` 以 1ms 轮询；LMili 上不建线程，改走
  `runAsyncRepeating` 每 tick（50ms）轮询（内部本就按 50/1000ms 门控），
  异常捕获记日志；非 LMili 保持上游 executor。构造器新增 `Plugin` 参数，
  `DisplayModule` 调用处同步。
- `api/holograms/Hologram.save()`：`CompletableFuture.runAsync`（公共池线程）
  改走上游门面 `S.async`，LMili 上即统一调度。

构建与描述文件：

- `plugin/build.gradle`：新增 `compileOnly("io.github.xucy10:lmili-api:26.2-R0.2")`
  （mavenCentral 已在仓库列表）。适配层包名在 shadow 的
  `verifyRelocations` 允许前缀 `eu/decentsoftware/holograms/` 之内。
- `plugin/src/main/resources/plugin.yml`：已有 `folia-supported: true`，
  新增 `mili-supported: true`。
- 新增 `plugin/src/main/resources/lmili.json`：id `decentsoftware.decentholograms`，
  通用插件声明 `"mainClass":"eu.decentsoftware.holograms.plugin.DecentHologramsPlugin"`，
  trust `LOCAL`，dependencies `[]`，version `2.10.3-SNAPSHOT`。

## 已知限制（未改，如实记录）

- Bukkit 回退 `BukkitPlatformScheduler` 保留上游实现（直接
  `BukkitScheduler`，含禁用期 `CompletableFuture` 兜底）；LMili/Folia
  路径不经过它。其上游单测 mock 的正是该行为，未动。
- NMS 各版本模块、bStats/item-nbt-api/xseries 等 shaded 库可能自带线程，
  未审查未改。
- LMili 上 forPlayer 是“统一调度延迟 + 跳所属线程”两段式，与 Folia
  entity scheduler 的 tick 对齐语义略有差异；global 任务在统一调度上
  运行而非 region 线程，触碰世界状态的任务应走 forPlayer（上游契约已如此区分）。

## 验证结果

- 项目构建（Gradle）未完成：wrapper 需下载 Gradle 与大量依赖，
  本机代理下未尝试全量构建。构建命令（有网时）：`./gradlew :plugin:compileJava`
  或完整 `./gradlew assemble`。
- javac 验证通过（Java 8 目标，`-source 8 -target 8`）：适配层 8 个文件 +
  `LMiliPlatformScheduler` + `DisplayUpdateScheduler` + 上游真实的
  `PlatformScheduler`/`TaskHandle` 接口，`PlatformPlayer`/`BukkitPlayer`/
  `DisplayService` 等用最小 stub；classpath 为 paper-api 26.3 +
  lmili-api 26.3-R0.2（本地 jar）+ annotations，24 个 class。
- 全量源码 javac 未完成（NMS 模块与 shaded 依赖未凑齐）。
- 未做 LMili 实机运行验证。
