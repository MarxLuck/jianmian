<div align="center">
  <img src="docs/assets/banner.png" alt="见一面 · 点一下照片，就能给家人打视频电话" width="100%">
</div>

<div align="center">

[![version](https://img.shields.io/badge/version-1.1-2e9e6b.svg)](docs/CHANGELOG.md)
[![download](https://img.shields.io/badge/download-v1.1%20APK-2e9e6b.svg)](https://github.com/MarxLuck/jianmian/releases/latest)
[![platform](https://img.shields.io/badge/Android-8.0%2B-24211e.svg)](AndroidManifest.xml)
[![license](https://img.shields.io/badge/license-Unlicense%20(public%20domain)-8a8f99.svg)](LICENSE)
[![no network](https://img.shields.io/badge/INTERNET-none-f14c50.svg)](docs/PRIVACY.md)
[![no gradle](https://img.shields.io/badge/build-aapt2%20%2B%20javac-d69e3e.svg)](build.ps1)

</div>

> ⚠️ **非官方项目**，与腾讯公司无关，「微信」为腾讯的商标。
> 本应用走的是**示教录制 + 坐标回放**：换手机、改分辨率、微信大版本更新后都要重新示教。
> 仅供家庭自用与 Android 自动化技术学习，请勿用于骚扰、监控或任何未经对方同意的场景。

给家人用的 Android 小工具：年轻人先设置好，之后老人只需在桌面**点一下**亲人的照片，手机就自动打开微信、找到这个人、发起视频通话，并把通话音量拉满、尽力取消麦克风静音。

> 微信没有开放「发起视频通话」的 API，这个项目走的是 **示教录制 + 坐标回放**：你自己在微信里手动演示一次「怎么从桌面点到视频通话页」，脚本记下每一步点在哪，之后由无障碍服务把同样的点击注入系统。**换手机、换分辨率、微信大版本更新后要重录一次。**

## 下载

- 最新版 **v1.1**（versionCode 2，约 354 KB）→ [Releases 页面](https://github.com/MarxLuck/jianmian/releases/latest)
- 直接下载：[`JianMian_v1.1.apk`](https://github.com/MarxLuck/jianmian/releases/download/v1.1/JianMian_v1.1.apk)
- 系统要求 **Android 8.0+**；签名证书 SHA-256 `08528dd3…46a65a`，同一把钥匙签的，覆盖安装不会丢配置。

<div align="center">
  <img src="docs/assets/flow.png" alt="三步流程" width="82%">
</div>

**界面一览**（引导页 / 应用页 / 权限页 / 品牌教程 / 设置页 / 桌面组件）：

| 引导页 | 应用页 | 权限页 |
| :---: | :---: | :---: |
| <img src="docs/assets/screens/onboard.png" width="200"> | <img src="docs/assets/screens/list.png" width="200"> | <img src="docs/assets/screens/perm.png" width="200"> |

| 品牌教程（底部固定品牌标识） | 设置页 | 桌面组件 |
| :---: | :---: | :---: |
| <img src="docs/assets/screens/help.png" width="200"> | <img src="docs/assets/screens/settings.png" width="200"> | <img src="docs/assets/screens/widget.png" width="200"> |

<details>
<summary><b>四套图标主题</b>（点开看）</summary>

<div align="center">
  <img src="docs/assets/themes.png" alt="四套图标主题" width="88%">
</div>

两版结构（带眼 / 纯净版）× 两版配色（绿底 / 纸底），资源都在 `icon-themes/`。当前默认启动器图标是**纸底 · 纯净版**。

</details>

🌐 **项目展示页**：[docs/index.html](docs/index.html)（可用 GitHub Pages 直接发布）

> 🤖 **本项目全部由 AI 完成**：代码、界面、图标、文档与网页均由 AI 生成，人只负责提出需求与做决定。代码按原样开放，欢迎审阅、复用与改进。

---

## 它适合谁

- 家里有不太会用智能手机的老人，视频通话要打三四个电话才能教会；
- 你自己每天固定给同几个人打视频，懒得一层层点；
- 想研究「无障碍服务 + 手势注入」这类 UI 自动化怎么写。

## 它不做什么

- 不是微信插件，不读取聊天记录，不联网，没有 `INTERNET` 权限；
- 不能保证微信改版后仍然可用（见「已知限制」）；
- 不是官方产品，与腾讯公司无关；主打家庭自用与 Android 自动化技术学习。

---

## 核心原理

```
点桌面照片/小组件
      │
      ▼
PendingIntent → AutoService（无障碍服务，不用 Activity，所以不需要「后台弹出界面」权限）
      │
      ▼
1. 记录时间基准 → 拉起微信（可选 CLEAR_TASK，保证从微信首页开始）
2. 按脚本逐步点击：tap(x, y, delay)
     ├─ 全屏悬浮层临时改成 FLAG_NOT_TOUCHABLE（约 40ms）→ dispatchGesture 注入 → 130ms 后恢复可触摸
     ├─ 每一下都再补发一次，并用「回声保护」判断这一下是不是被自己的层吃掉了，是就重发（最多 2 次）
     └─ 组合步：录制时按「组」，组内多次点击合成一步，间隔压缩到 ≤700ms，通话键不会被中间的等待拖慢
3. 到达视频通话页之前，反复把麦克风静音反射关掉、把媒体/通话音量拉满
4. 12~15 秒后把本应用拉回前台（可选），方便马上给下一个人打
```

为什么不用别的路线（都试过了）：

| 路线 | 结果 |
| --- | --- |
| 微信私有 scheme (`weixin://…`) | 只能打开聊天页，不能发起视频通话，且随版本失效 |
| 无障碍读屏自动点（按文字找控件） | 近版本微信首页与联系人页的节点树基本读不到内容，连「通讯录」都取不到，实测不可行 |
| 语音助手 / A2A | 官方只支持语音对话，做不了视频通话 |

## 功能

- **一个人一张卡**：应用页是竖排大图卡（照片 + 名字 + 已录步数 + 「拨一下」），点卡片拨号，长按进详情单独配置
- **权限引导**：首次进入先过大引导页；每一项先弹说明卡讲清用途，再一键跳到系统页。开了「显示在其他应用上层」后，系统设置页底部还会跟一张贴底引导卡，指名点哪个开关（没授权就降级成长提示）
- **图文教程 · 六品牌**：小米/澎湃、vivo/iQOO、荣耀/华为、OPPO/一加、三星、其他各一页，只写「去哪、点哪个」；页面底部固定该品牌的官方标识，翻到哪页看哪家
- **桌面小组件**：2×2 起，点击直接拨号（不经 Activity）；一个组件绑定一个人，放多张就是多个亲人
- **示教录制**：录制时悬浮窗缩成左上角小框（☰ 拖动 / ↺ 撤销 / 组 / 结束），点「结束」立即保存并可接着录下一个人
- **回放**：三档速度（稳 / 标准 / 快），首步等待 2.6s、其余 0.95s，可按倍数缩放
- **免提与音量**：反射关闭麦克风静音、媒体与通话音量拉满；到了通话页会**尝试**点微信自己的静音键（只在按钮明确标注静音含义时才点，读不到就跳过）
- **自动清栈**：拨号前 `CLEAR_TASK` 重启微信首页，避免停在某个聊天里跑偏（通话中会跳过）
- **掉线诊断**：无障碍的连接 / 断开 / 覆盖安装事件写进本机记录，设置页「无障碍掉线记录」可查；无障碍开关状态改为按 `ComponentName` 精确比对，不再被同名服务骗过
- **界面**：底部四页签（应用 / 添加 / 设置 / 帮助），左右滑动切页，最左页继续右滑退出应用；色值、圆角、间距、字号、动效时长统一收敛在 `Ui.java` 一处，图标全部是自绘线性图标 `LIcon`，无第三方依赖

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

## 构建

只需要 JDK 17 + Android SDK，**不需要 Gradle / Android Studio**。

```powershell
$env:JAVA_HOME        = "C:\Program Files\Java\jdk-17"
$env:ANDROID_SDK_ROOT = "$env:LOCALAPPDATA\Android\Sdk"   # 需含 build-tools;34.0.0 与 platforms;android-34

.\build.ps1
# 产物：dist\JianMian_v<versionName>.apk
```

参数：`-BuildTools "35.0.0"`、`-Sdk "D:\Android\Sdk"`、`-Keystore "D:\keys\my.jks" -StorePass "…"`。
版本号只改 `AndroidManifest.xml`，脚本自动读取。
脚本**不会**自己生成临时签名：仓库里没有 `keystore.jks`（已被 `.gitignore` 排除），第一次构建请把自己的密钥放到项目根目录，或传 `-Keystore`；签名密码走环境变量 `JIANMIAN_STOREPASS` 或 `-StorePass`，不写进仓库。

> 只有 PowerShell 脚本，没有 `gradlew`。想在 macOS/Linux 构建，按 `build.ps1` 里的 7 步用 `aapt2 / javac / d8 / zipalign / apksigner` 走一遍即可。

## 使用

1. 安装 APK，打开应用，先过「权限」页。点每一项会先弹一张说明卡讲清用途，再点「去开启」：
   - **解除受限设置**（Android 13+ 侧载 APK 的通用限制，各家叫法不同：澎湃叫「允许应用获取权限」，其他品牌叫「允许受限制的设置」）。不打开的话无障碍开关是灰的
   - **无障碍**：入口名字各家不一样，点「打开图文教程」挑你这台手机的牌子，照着抄一遍（每页还标了常见坑）
   - **桌面快捷方式**：不用进设置页，点一下直接弹系统确认框 → 点「添加」即可
   - 可选：开「显示在其他应用上层」，之后跳系统页时底部会跟一张引导卡，省得找；省电策略等按需
2. 「应用」页 → 点「＋ 添加联系人」→ 选一张照片、填**微信备注名**（必须和微信里显示的名字完全一致）。
3. 点「开始示教」：应用会先清掉微信后台、回到微信首页，然后你在微信里正常操作——搜索联系人 → 点头像 → 点「视频通话」→ 等通话页出现。**每点一下记一步**，最后点悬浮框的「结束」。
4. 回到应用，点「拨一下」试跑；没问题就到详情页「放到桌面」放一个小组件。
5. 教老人：点这张脸就行。

## 已知限制

- **坐标回放天生脆弱**：换分辨率、改字体大小、微信改版、系统深色模式导致布局位移，都可能要重录。同一台手机上很稳，跨机型基本要重录。
- **覆盖安装后无障碍常被系统作废**（显示「此服务出现故障 / 无法运行」）：关总开关 → 退出重进 → 重开；不行就应用信息里强制停止，再不行卸载重装（数据会丢）。
- **微信里的「静音」按钮**是微信自身状态，系统反射改不了。v1.1 加了一步「尝试点静音键」，但只在按钮明确写着静音含义时才点，读不到就跳过——如果真的没声音，仍需在通话页手动点一次。
- 部分机型首次注入会被系统拦（未开启「USB 调试（安全设置）」之类），表现为点了没反应，日志里能看到失败原因。
- **UI 自动化可能违反微信用户协议**，账号风险自负。

## 隐私

- 没有 `INTERNET` 权限，不联网、不上报任何数据。
- 照片、备注名、示教坐标只存在本机 `SharedPreferences` 里。
- 除了「读屏幕找微信首页是否在前台」这类自身状态判断，不采集屏幕内容。

## 免责声明

本项目仅供家庭自用与 Android 自动化技术学习，与腾讯公司无关，「微信」为腾讯的商标。使用本工具产生的任何账号风险、沟通误差由使用者自行承担。请勿用于骚扰、监控或任何未经对方同意的场景。

## License

[Unlicense（公有领域）](LICENSE)
