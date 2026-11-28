# 高级设置 · advsettings

作者：SZTM

把系统里散落或缺失的几项高级设置集中到一个 App 里，并**让同一个 APK 兼任 LSPosed 模块**：它会在系统「设置」首页插入一栏「高级设置」，点进去就是 App 自己的卡片主页。

- 包名 `com.eta.advsettings`
- 目标：Android 11+（minSdk 28 / targetSdk 33），arm64
- 形态：普通 App + LSPosed 模块（作用域 `com.android.settings`）
- 底层能力由配套的 KernelSU 模块提供（手写笔电量节点放行、守护进程拉起与看护、分辨率缩放 CLI 与档位）

## 功能

- **触控笔电量弹窗**：读取系统 `power_supply` 手写笔节点，在吸附/取下时弹出胶囊状悬浮窗显示电量；停留时长 1–10 s、距顶 0–20 dp、摘下提示与延迟 0–10 s 可调。灭屏与锁屏时停止轮询，亮屏解锁后补采一次。
- **触控笔设置页注入**：在系统「设置 → 触控笔」页顶部加入一个分类，显示实时电量摘要并提供同一套开关。
- **分辨率缩放**：读写 `wm size` / `wm density`，按档位（native / 70 / 72 / 75 / 80 / 85 / 90 / 95 %）缩放，dp 尺寸不变。
- **刷新率切换**：在 60 / 120 Hz 物理模式之间切换（备份并还原 `min_refresh_rate` / `peak_refresh_rate`），写完自动校验实际模式，不一致则重读自纠。
- **运行状态**：逐项检测 root 授权、KSU 模块、悬浮窗权限、通知权限、电池白名单、手写笔节点、守护进程，异常项可点击跳转修复。
- **模块管理**：App 内安装/更新内置的 KSU 模块，成功后一键重启。
- 模块未安装或被禁用时，「触控笔」「分辨率」自动置灰，`onResume` 复检。

## 界面

全部界面为装饰艺术（Art Deco）风格，落在 `Deco.java` + `Ui.java` 两个类里，没有 XML 布局。

- 配色：深夜蓝 `#1a1a2e` 底、石板蓝 `#2d2d44` 卡片、象牙 `#f5f5dc` 正文、金 `#d4af37` 与暗金 `#c9a227` 描边。
- 字体：拉丁与数字用 Cinzel（`assets/Cinzel.ttf`，可变字重），中文走系统衬线字体；`Ui.font()` 按是否含 CJK 自动选，动态改文本需走 `Ui.put()` 才会同步字体。
- 零圆角：卡片、按钮、输入框、对话框一律直角。页面外层金线外框、卡片顶部扇形、区块间放射纹、分区标签两侧金线。
- 自适应布局按 Material 3 断点：compact / medium / expanded / large / xlarge 五档，页边距与单栏内容上限随之变化，首页用自适应卡片网格（最小卡宽 320 dp），大屏上按钮与滑杆限宽居中；字号按屏宽放大 1.0–1.24 倍。
- 注入到系统「设置」首页的入口图标同步使用该配色（深夜蓝底 + 金色齿轮）。

## 构建

需要 JDK 11+、Android SDK build-tools（aapt2 / zipalign / apksigner）、`r8.jar`（提供 D8），以及两个 compileOnly 依赖：Xposed API 82、androidx.preference 1.2.x（运行时由系统「设置」提供）。

```sh
ANDROID_JAR=$SDK/platforms/android-33/android.jar \
R8_JAR=tools/r8.jar \
XPOSED_API_JAR=tools/api-82.jar \
ANDROIDX_PREF_JAR=tools/androidx-preference-1.2.1.jar \
KEYSTORE=ksign.jks KS_ALIAS=release KS_PASS=****** \
./build.sh          # → build/advsettings.apk
```

签名口令只通过 `KS_PASS` 环境变量传入（apksigner 的 `env:` 方式），不会出现在命令行与仓库中；keystore 与构建产物均已在 `.gitignore` 中排除。

`assets/eta_advsettings.zip` 是配套的 KSU 模块包（模块 id `eta_advsettings` 1.3），App 的「模块」页可直接安装它。它由 [GaoKun-advsettings-module](https://github.com/SZTMBABY/GaoKun-advsettings-module) 构建产出，**含 GPL-2.0 派生组件**（`gk3pend` 派生自 vahiru/gaokun-android，该文件头部声明 GPL-2.0；`solver.h` 版权归 Detach2233），随 APK 以独立 zip 形式聚合分发，完整对应源码在该模块仓库。缺失时构建仍可完成，只是「模块」页没有可安装的包。

## 目录结构

```
AndroidManifest.xml      应用清单（含 LSPosed 模块元数据与作用域声明）
build.sh                 aapt2 → javac → d8 → 打包 → 对齐 → 签名
res/                     资源：字符串、样式、图标、对话框底
assets/                  xposed_init 入口、Cinzel 字体、内置 KSU 模块包
src/com/eta/advsettings/
  MainActivity            卡片主页
  PenSettingsActivity     触控笔详情
  ResolutionActivity      分辨率详情
  RefreshRateActivity     刷新率详情
  StatusActivity          运行状态检测
  ModuleActivity          内置 KSU 模块安装
  PencilService           电量轮询与悬浮窗
  PenCardView             电量弹窗自绘
  PrefsProvider           设置读写（ContentProvider）
  BootReceiver            开机与覆盖安装后拉起服务
  HookEntry               LSPosed 入口：设置首页注入与图标处理
  Root / Ui / Deco        提权工具、页面骨架与控件、风格底座
tools/measure_popup.py    量取弹窗卡片留白的小脚本（Pillow）
```

## 运行时约定

- 需要 root（KernelSU / Magisk）执行 `wm`、读写模块状态与手写笔节点；模块相关的路径由配套 KSU 模块提供。
- 分辨率的缩放脚本与档位安装在 `/data/adb/resoadapt/` 下（App 内为固定路径约定），状态文件为同目录 `state`。
- 设置项通过 `content://com.eta.advsettings.prefs` 读写，便于脚本查询与自动化测试。

## 已知限制

- 手写笔充电上限无法由软件控制：主机侧只有查询类命令，笔本身没有可控的充电通道。
- 手写笔非吸附时不更新电量，因此低电量预警不可行。
- 若设备正在运行系统「设置」，第三方悬浮窗会被窗口管理器强制隐藏——弹窗在设置前台时不显示属于系统行为，不是失效。
- 刷新率切换不是无缝的：HWC 重配置会重新初始化触控/手写笔控制器，切换时有极短中断。

## 说明

本项目面向特定设备与系统组合开发（华为平板类设备 + KernelSU + LSPosed），其他设备上部分功能依赖的节点与路径可能不存在，此时相关卡片会置灰或提示失败，不会崩溃。仓库不包含签名私钥、设备标识或任何凭据。

## 许可

图标与自绘图形、源代码由作者 SZTM 编写。`assets/Cinzel.ttf` 为 Cinzel 字体，采用 SIL Open Font License 1.1（字体名称与许可归原作者所有）。
