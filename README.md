<div align="center">
  <img src="docs/assets/icon.png" alt="见一面图标" width="150">
</div>

<h1 align="center">见一面</h1>

<p align="center"><strong>把视频通话，缩成一张照片。</strong></p>

<p align="center">给家人用的 Android 小工具。年轻人设置一次，之后老人只要在桌面上点一下亲人的照片，手机就自动打开微信、找到这个人、发起视频通话。</p>

<p align="center"><strong>图标是两个人见面时拥抱、脸贴着脸——因为「见一面」，见的本来就是人。</strong></p>

<div align="center">

[![version](https://img.shields.io/badge/version-1.2-2e9e6b.svg)](docs/CHANGELOG.md)
[![download](https://img.shields.io/badge/download-v1.2%20APK-2e9e6b.svg)](https://github.com/MarxLuck/jianmian/releases/latest)
[![platform](https://img.shields.io/badge/Android-8.0%2B-24211e.svg)](AndroidManifest.xml)
[![license](https://img.shields.io/badge/license-Unlicense%20(public%20domain)-8a8f99.svg)](LICENSE)
[![no network](https://img.shields.io/badge/INTERNET-none-f14c50.svg)](docs/PRIVACY.md)
[![no gradle](https://img.shields.io/badge/build-aapt2%20%2B%20javac-d69e3e.svg)](build.ps1)

[**下载 APK**](https://github.com/MarxLuck/jianmian/releases/latest) · [怎么用](#教老人打视频不用再教第二遍) · [界面一览](#打开应用一屏就能看明白) · [按牌子抄权限](#按你手机的牌子照着抄一遍) · [实现原理](#微信不留接口就手把手教它一遍) · [隐私](#它不联网也不认识你)

</div>

> ⚠️ **非官方项目**，与腾讯公司无关，「微信」为腾讯的商标。
> 本项目走 **示教录制 + 坐标回放**：换手机、改分辨率、微信大版本更新后都要重新示教。
> 仅供家庭自用与 Android 自动化技术学习，请勿用于骚扰、监控或任何未经对方同意的场景。

---

## 教老人打视频，不用再教第二遍

只教给应用一遍，之后桌面上点一张脸，剩下的它来做。

- **年轻人设置一次**：添加亲人的照片、填好微信备注名、录一遍怎么点到视频通话。
- **老人只点一下**：桌面小组件或大图卡，点哪张就打给谁，不用记步骤。
- **接通后自动调好**：音量拉满，并尽力把静音点掉——只在按钮明确写着静音含义时才点。

<div align="center">
  <img src="docs/assets/flow.png" alt="三步流程" width="82%">
</div>

## 打开应用，一屏就能看明白

引导页、应用页、权限页、品牌教程、设置页和桌面组件，六张图看完整个应用。

| 引导页 | 应用页 | 权限页 |
| :---: | :---: | :---: |
| <img src="docs/assets/screens/onboard.png" width="200"> | <img src="docs/assets/screens/list.png" width="200"> | <img src="docs/assets/screens/perm.png" width="200"> |

| 品牌教程（底部固定品牌标识） | 设置页 | 桌面组件 |
| :---: | :---: | :---: |
| <img src="docs/assets/screens/help.png" width="200"> | <img src="docs/assets/screens/settings.png" width="200"> | <img src="docs/assets/screens/widget.png" width="200"> |

🌐 网页展示版：[docs/index.html](docs/index.html)（可用 GitHub Pages 直接发布）

## 按你手机的牌子，照着抄一遍

各家系统的权限入口名字都不一样。[图文教程](docs/PERMISSIONS.md)按品牌分了六页，只写「去哪、点哪个」，不写原理。

- **小米/澎湃、vivo/iQOO、荣耀/华为、OPPO/一加、三星、其他**，每页底部固定着这一家的官方标识，翻到哪页看哪家。
- **「允许受限制的设置」是所有品牌都会遇到的一步**：Android 13+ 侧载安装的应用，无障碍开关会被系统锁灰，先在应用详情页的「⋮」里放行。
- **找不到路径就搜**：在设置顶部搜「无障碍」或「受限」，比赌具体菜单名可靠。

## 权限开没开，一眼就看得见

能弹窗解决的绝不跳设置页；必须手动开的，先讲清用途，再一键直达。

- **没获取是白色，获取后是绿色**：做完一项亮一项，进度一眼可见。
- **桌面快捷方式一步到位**：点一下直接弹系统确认框，点「添加」即可，不用进设置页翻菜单。
- **系统设置页还有一张跟随卡**（可选）：开启「显示在其他应用上层」后，跳到系统页时底部会常驻一张引导卡，指名点哪个开关；没授权就自动降级成长提示。

## 微信不留接口，就手把手教它一遍

微信没有开放「发起视频通话」的 API。这个应用走的是 **示教录制 + 坐标回放**：你手动演示一次，它记下每步点在哪，之后照着点。

```
点桌面照片 / 小组件
      │
      ▼
PendingIntent → AutoService（无障碍服务，不经 Activity）
      │
      ▼
1. 记录基准 → 拉起微信（可清栈，保证从首页开始）
2. 按脚本逐步点击 tap(x, y, delay)
     ├─ 悬浮层临时可穿透 → 注入手势 → 恢复
     ├─ 每步补发一次，回声保护防自吞
     └─ 组合步压缩间隔，通话键不被等待拖慢
3. 到通话页前关掉系统静音、把音量拉满
4. 约 12~15 秒后把本应用拉回前台
```

为什么不用别的路线（都试过了）：

| 路线 | 结果 |
| --- | --- |
| 微信私有 scheme (`weixin://…`) | 只能打开聊天页，不能发起视频通话，且随版本失效 |
| 无障碍读屏自动点（按文字找控件） | 近版本微信的节点树基本读不到内容，连「通讯录」都取不到，实测不可行 |
| 语音助手 / A2A | 官方只支持语音对话，做不了视频通话 |

> **换手机、换分辨率、微信大版本更新后，都要重示教一次。**这是坐标回放的原理决定的，不是 bug。实现细节见 [HOW-IT-WORKS.md](docs/HOW-IT-WORKS.md)。

## 权限掉了、静音没消，都记下来了

「刚刚还能用，再点就没权限了」这种事，现在能查到是哪一步掉的。

- **无障碍掉线记录**：连接、断开、覆盖安装事件写进本机，设置页能看到时间戳与当前状态。
- **开关状态精确比对**：按 `ComponentName` 判断，不再被同名服务骗过去。
- **静音只在明确时点**：微信通话页的静音键只在文字写着静音含义、或按钮处于选中态时才点；读不到就跳过，绝不盲点挂断或摄像头。

## 它不联网，也不认识你

没有 `INTERNET` 权限，没有统计或广告 SDK。数据只留在这台手机上。

- **不联网**：不上传、不上报任何数据。
- **照片不上传**：选头像走系统相册返回副本，居中裁方后只存本机。
- **备注与坐标留本机**：名字、示教脚本、开关都写在 `SharedPreferences` 里。
- **不采集屏幕**：只判断微信是否在前台这类自身状态，不读取屏幕内容。

完整说明见 [隐私政策](docs/PRIVACY.md)。

## 还有这些顺手的小功能

- **一个人一张卡**：应用页竖排大图卡，点卡片拨号，长按进详情单独配置。
- **桌面小组件**：2×2 起，点击直接拨号（不经 Activity）；一个组件绑定一个人。
- **示教录制**：录制时悬浮窗缩成左上角小框（☰ 拖动 / ↺ 撤销 / 组 / 结束），点「结束」立即保存，可接着录下一个人。
- **回放**：三档速度（稳 / 标准 / 快），首步等待 2.6s、其余 0.95s，可按倍数缩放。
- **自动清栈**：拨号前 `CLEAR_TASK` 重启微信首页，避免停在某个聊天里跑偏（通话中会跳过）。
- **统一的界面**：色值、圆角、间距、字号、动效时长集中在 `Ui.java` 一处；图标全部是自绘线性图标 `LIcon`，无第三方依赖。

## 下载安装

- 最新版 **v1.2**（versionCode 3，约 354 KB）→ [Releases 页面](https://github.com/MarxLuck/jianmian/releases/latest)
- 直接下载：[`JianMian_v1.2.apk`](https://github.com/MarxLuck/jianmian/releases/download/v1.2/JianMian_v1.2.apk)
- 系统要求 **Android 8.0+**；签名证书 SHA-256 `08528dd3…46a65a`，同一把钥匙签的，覆盖安装不会丢配置。
- 安装时系统提示「允许安装未知来源应用」放行即可。

## 不在身边时怎么帮老人弄手机（与本应用无关）

这是一条**顺手的生活技巧，和「见一面」没有关系**：本应用的权限和示教还是**当场一次设好最省事**，不用远程；远程是用来解决日常的其它手机问题的——字体太小、找不到图标、广告关不掉这类事，电话里说不清，看一眼屏幕就能指。

各家手机都自带**免费**的远程协助，**但只认自家品牌，跨品牌用不了**。按你和你爸妈的手机品牌对号入座，点品牌名可跳官方教程：

**华为 · 畅连**（华为之间，EMUI 10.1+ / HarmonyOS 2+）
1. 打开「畅连」App → 联系人里发起视频通话；
2. 通话中点「更多 → 共享屏幕」，对方同意后就能看到他的屏幕（可涂鸦标注）；
3. 部分版本有「邀请操控」，可进一步直接操作。
→ [华为官方教程](https://consumer.huawei.com/cn/support/content/zh-cn15921744/)

**荣耀 · 远程协助**（荣耀之间，MagicOS 8+）
1. 双方打开「远程协助」App（或 设置 → 更多连接 → 远程协助）；
2. 协助方输对方手机号发起邀请，对方接听；
3. 连上后可申请控制权、语音通话、屏幕涂鸦。
→ [荣耀官方教程](https://iknow-dl.service.hihonor.com/ctkbfm/applet/simulator/zh-cn15909918/index.html)

**OPPO / 一加 / realme · 屏幕共享**（三家互通，ColorOS 11+ / realme UI 4+，需登录 HeyTap 账号）
1. 设置 → 连接与共享 → 屏幕共享；
2. 点「共享我的屏幕 / 观看他人屏幕」，输对方手机号发邀请；
3. 对方接受后，在共享面板开「授权对方控制」即可操作。
→ [OPPO 官方教程](https://support.oppo.com/cn/answer/?aid=SI2105708)

**vivo / iQOO · 远程协助**（vivo/iQOO 之间，OriginOS 3+）
1. 设置 → 快捷与辅助 → 远程协助；
2. 输对方手机号，或让对方点「需要帮助」拿操作码；
3. 对方同意后即可操作屏幕，还能语音和标注。
→ [vivo 官方教程](https://accessibility.vivo.com/detail/remote)

**苹果 iPhone · FaceTime 远程控制**（Apple 之间，iOS 18+）
1. 和对方进行一对一 FaceTime 通话（须互为联系人）；
2. 点「共享 → 共享我的屏幕」；
3. 控制方点「远程控制」，对方点「允许」后即可操作。
→ [Apple 官方教程](https://support.apple.com/zh-cn/guide/iphone/iph5d70f34a3/ios)

**三星 · 暂无官方方案**：自带的 Smart Tutor 是**客服远程协助**（要打三星客服拿 PIN），不是家人互助，异地帮老人用不上。建议用下面的第三方远控。

**小米 / 红米 · 家人守护**（澎湃 OS / MIUI，双方登录小米账号）
1. 双方手机「设置 → 小米账号 → 家人服务」，组织者点「开启家人服务」并邀请老人加入；
2. 可查看实时位置、设安全围栏，看应用使用时长并设限制；
3. 还能远程卸载风险应用、拦截骚扰电话与诈骗短信。
→ [小米官方教程](https://account.xiaomi.com/helpcenter/faq/zh_CN/04.other/05.family/faq-2)

　　管的是「安全与状态」，**不能远程操控屏幕**；要替老人点手机，仍用下面的第三方远控。另：「小米通话」已于 2025-12-03 停服，妙享桌面只支持近场。

**跨品牌 / 三星 / 小米异地，用第三方远控**（都是国产大厂、本地化好）：

- **网易 UU远程**（推荐）：网易出品，基础远控**免费、不限次不限时、无广告**，安卓被控**免 root**，支持手机互控和无人值守，同账号设备列表点一下就连。
  → [UU远程官网](https://uuyc.163.com)
- **向日葵**：贝锐（Oray）老牌国产，免费版不限时长、可绑 100 台设备，安卓被控免 root，信任度和本地化都够。
  → [向日葵官网](https://sunlogin.oray.com)
- **ToDesk**：免费版能远程**看屏 + 语音**，口头教老人自己点够用；要**替他操作手机**则需买「免Root控制安卓」插件（约 ¥25/月）或专业版（¥158/年含 1 台）。
  → [ToDesk 官网](https://www.todesk.com)

> 只是"看着屏幕、用语音教老人自己点"，三家免费版都够；要"我这边直接替他点"，UU远程和向日葵的免费版就能控安卓，ToDesk 才需要付费。

**安全提醒**：远程协助权限很高，只连家人、只从官方应用商店或上面这些官网下载；协助时全程可见、随时能断开，不要把连接码给陌生人。

## 它还做不到这些

- **坐标回放天生脆弱**：换分辨率、改字体大小、微信改版、系统深色模式导致布局位移，都可能要重录。同一台手机上很稳，跨机型基本要重录。
- **覆盖安装后无障碍常被系统作废**（显示「此服务出现故障 / 无法运行」）：关总开关 → 退出重进 → 重开；不行就应用信息里强制停止，再不行卸载重装（数据会丢）。
- **微信里的「静音」按钮**是微信自身状态，系统反射改不了。v1.1 加了一步「尝试点静音键」，但只在按钮明确写着静音含义时才点，读不到就跳过——如果真的没声音，仍需在通话页手动点一次。
- 部分机型首次注入会被系统拦（未开启「USB 调试（安全设置）」之类），表现为点了没反应，日志里能看到失败原因。
- **UI 自动化可能违反微信用户协议**，账号风险自负。

## 怎么用

1. 安装 APK，打开应用，先过「权限」页。点每一项会先弹一张说明卡讲清用途，再点「去开启」：
   - **解除受限设置**（Android 13+ 侧载 APK 的通用限制，各家叫法不同：澎湃叫「允许应用获取权限」，其他品牌叫「允许受限制的设置」）。不打开的话无障碍开关是灰的
   - **无障碍**：入口名字各家不一样，点「打开图文教程」挑你这台手机的牌子，照着抄一遍（每页还标了常见坑）
   - **桌面快捷方式**：不用进设置页，点一下直接弹系统确认框 → 点「添加」即可
   - 可选：开「显示在其他应用上层」，之后跳系统页时底部会跟一张引导卡，省得找；省电策略等按需
2. 「应用」页 → 点「＋ 添加联系人」→ 选一张照片、填**微信备注名**（必须和微信里显示的名字完全一致）。
3. 点「开始示教」：应用会先清掉微信后台、回到微信首页，然后你在微信里正常操作——搜索联系人 → 点头像 → 点「视频通话」→ 等通话页出现。**每点一下记一步**，最后点悬浮框的「结束」。
4. 回到应用，点「拨一下」试跑；没问题就到详情页「放到桌面」放一个小组件。
5. 教老人：点这张脸就行。

## 从源码构建

只需要 JDK 17 + Android SDK，**不需要 Gradle / Android Studio**。

```powershell
$env:JAVA_HOME        = "C:\Program Files\Java\jdk-17"
$env:ANDROID_SDK_ROOT = "$env:LOCALAPPDATA\Android\Sdk"   # 需含 build-tools;34.0.0 与 platforms;android-34

.\build.ps1
# 产物：dist\JianMian_v<versionName>.apk
```

参数：`-BuildTools "35.0.0"`、`-Sdk "D:\Android\Sdk"`、`-Keystore "D:\keys\my.jks" -StorePass "…"`。版本号只改 `AndroidManifest.xml`，脚本自动读取。
脚本**不会**自己生成临时签名：仓库里没有 `keystore.jks`（已被 `.gitignore` 排除），第一次构建请把自己的密钥放到项目根目录，或传 `-Keystore`；签名密码走环境变量 `JIANMIAN_STOREPASS` 或 `-StorePass`，不写进仓库。

> 只有 PowerShell 脚本，没有 `gradlew`。想在 macOS/Linux 构建，按 `build.ps1` 里的 7 步用 `aapt2 / javac / d8 / zipalign / apksigner` 走一遍即可。

## 目录结构

```
├─ AndroidManifest.xml
├─ build.ps1                     # 不依赖 Gradle 的一键构建
├─ src/com/marx/wxcall/
│   ├─ ConfigActivity.java       # 全部界面：四页签、人卡列表、详情、权限引导、设置
│   ├─ AutoService.java          # 无障碍服务：示教录制、手势注入、坐标回放、免提、清栈、掉线诊断
│   ├─ CallActivity.java         # 透明跳板（供外部 Intent 直接拨号）
│   ├─ WxWidgetProvider.java     # 桌面小组件，按 widgetId 绑定人
│   ├─ ShortcutHelper.java       # 桌面快捷方式（备选入口）
│   ├─ HelpActivity.java         # 六品牌图文教程，底部固定品牌标识
│   ├─ GuideOverlay.java         # 系统设置页的贴底引导浮层（可选悬浮窗）
│   ├─ PermSheet.java            # 权限用途说明卡
│   ├─ Ui.java                   # 唯一设计 token：色值 / 圆角 / 间距 / 字号 / 动效
│   ├─ LIcon.java                # 自绘线性图标
│   ├─ ImgUtil.java              # 头像居中裁方 + 圆角
│   ├─ Prefs.java                # SharedPreferences 封装（名单 / 脚本 / 开关）
│   ├─ MiuiPerm.java             # 各家 ROM 的权限页跳转
│   └─ PinReceiver.java          # 快捷方式创建回调
├─ res/                          # 布局、字符串、品牌 logo、无障碍与小组件配置
└─ docs/
   ├─ HOW-IT-WORKS.md            # 手势注入、回声保护、脚本格式细节
   ├─ PERMISSIONS.md             # 各品牌开权限路径 + Android 13+ 受限设置通用解法
   ├─ PRIVACY.md                 # 隐私政策（不联网）
   ├─ STORE-LISTING.md           # 商店上架文案
   ├─ CHANGELOG.md               # 更新记录
   ├─ assets/screens/            # README 与展示页用的界面示意图
   └─ index.html                 # 项目展示页（GitHub Pages）
```

## 开源与致谢

> 🤖 **本项目全部由 AI 完成**：代码、界面、图标、文档与网页均由 AI 生成，人只负责提出需求与做决定。代码按原样开放，欢迎审阅、复用与改进。

本项目采用 [Unlicense（公有领域）](LICENSE)，无需署名。使用本工具产生的任何账号风险、沟通误差由使用者自行承担。

## License

[Unlicense（公有领域）](LICENSE)
