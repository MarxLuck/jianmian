# 见一面（wechat-one-tap-video）· 项目交接文档

> 供接手的 AI / 开发者快速接盘。初写于版本仍为 `1.0`、大量改动**尚未提交推送**的节点；**当前状态以第 5 节为准（已发布 v1.2）**。
> 交接当时请**先读第 0 节的硬约束**，再动任何代码。

---

## 0. 交付前必读：三条硬约束

1. **推送与版本号由用户拍板（已于 2026-12-10 完成 1.1 上线）。**
   用户的节奏是："等确认完之后我会告诉你更新版本号了，你再往 GitHub 上推。"
   2026-12-10 用户验收通过并给出 1.1，已升 `versionCode=2 / versionName=1.1`、提交并推送 `main` + tag `v1.1`。
   2026-12-12 用户确认 1.2，已升 `versionCode=3 / versionName=1.2`、提交 `82d0411` 推送 `main` + tag `v1.2`，建 Release 并上传 APK。
   **下一轮起重新回到这条规矩**：没拿到用户明确的新版本号之前，不要 commit / push / 升版本。

2. **应用内主色是绿色，不做黑色按钮、不改色号、不做大改版。**
   用户已明确否决"近黑主按钮（不够温暖）"和"暖纸白大改"，要求：保留绿色、只做颜色统一。
   色号已集中在 `Ui.java`，**一个色号都没改过**。不要重新引入被删掉的渐变浅端 `#4BB98A`。

3. **不要考虑适老化设计。**
   用户明确纠正："老年人只需要使用结果就行，设计一般都是年轻人用的，目前没考虑老年人使用。"
   不要把 12sp、紧凑间距、长说明当问题去"修复"。

---

## 1. 关键地址（本地路径 + 仓库）

| 用途 | 地址 |
| --- | --- |
| 项目根目录 | `C:\Users\marx\WorkBuddy\2026-12-09-13-56-58\wechat-one-tap-video` |
| GitHub 仓库 | `https://github.com/MarxLuck/jianmian.git` |
| 仓库主页 / Pages | `https://marxluck.github.io/jianmian/`（源码 `docs/index.html`） |
| 总说明 README | `<根>/README.md` |
| **权限图文教程** | `<根>/docs/PERMISSIONS.md` |
| 实现原理 | `<根>/docs/HOW-IT-WORKS.md` |
| 隐私政策 | `<根>/docs/PRIVACY.md` |
| 商店上架说明 | `<根>/docs/STORE-LISTING.md` |
| 静态展示页 | `<根>/docs/index.html` |
| Release 指引 | `<根>/docs/GITHUB-RELEASE.md`、`RELEASE.md`、`PUSH.md` |
| 更新记录 | `<根>/docs/CHANGELOG.md` |
| 当前 APK | `<根>\dist\JianMian_v1.2.apk`（362,640 字节，已签名，SHA-256 `72F3FCE8…B2C8`） |
| 审计文档（仓库外） | `C:\Users\marx\WorkBuddy\2026-12-09-13-56-58\AUDIT-P0.md`、`AUDIT-P1.md` |
| 工作日志（仓库外） | `C:\Users\marx\WorkBuddy\2026-12-09-13-56-58\.workbuddy\memory\2026-12-10.md`（记录每轮改动细节，强烈建议接手前通读） |

---

## 2. 项目是什么 / 核心原理

给家人用的 Android 小工具：年轻人设置一次，老人只需点桌面上的亲人照片，就自动打开微信、找到该联系人、发起视频通话，并拉满音量、尽力取消静音。

微信没有"发起视频通话"的 API，本项目走 **示教录制 + 坐标回放**：用户手动演示一次点按流程，脚本记下每步坐标，无障碍服务用 `dispatchGesture` 把点击注入系统。**换手机 / 改分辨率 / 微信大版本更新后必须重录。**

- **非官方项目**，与腾讯无关；仅供家庭自用与技术学习；UI 自动化可能违反微信用户协议，账号风险自负。
- **不联网**：无 `INTERNET` 权限，照片/备注名/示教坐标只存本机 `SharedPreferences`。
- 入口有两条：应用页卡片，和桌面小组件（小组件不经 Activity，可绕开"后台弹出界面"限制）。

关键实现难点（细节看 `docs/HOW-IT-WORKS.md`）：悬浮层临时 `FLAG_NOT_TOUCHABLE` 让手势穿透 → 注入 → 恢复；每步补发 + "回声保护"防自吞；组合步压缩间隔避免通话键被等待拖慢；拨号前 `CLEAR_TASK` 清栈。

---

## 3. 技术栈与构建

- **Java + Android SDK，无 Gradle、无第三方依赖**，图标全部自绘（`LIcon`）。
- 构建：`build.ps1`（PowerShell，7 步：`aapt2 / javac / d8 / zipalign / apksigner`）。版本号只改 `AndroidManifest.xml`，脚本自动读取。
- 环境：`JDK 17` + Android SDK（需 `build-tools;34.0.0` 与 `platforms;android-34`）。

```powershell
$env:JAVA_HOME        = "C:\Program Files\Java\jdk-17"
$env:ANDROID_SDK_ROOT = "$env:LOCALAPPDATA\Android\Sdk"
.\build.ps1   # 产物：dist\JianMian_v<versionName>.apk
```

- 签名用项目根 `keystore.jks`（已被 `.gitignore` 排除，仅本地）。改代码后编译签名**保持不变**。
- **Git TLS 坑**：推送若报 `unable to get local issuer certificate`，本地已配 `http.sslBackend schannel`，优先沿用；代理问题时会出现 `502 CONNECT tunnel failed`，属网络通道问题，不要用 MCP 强行 push 造成历史分叉。

---

## 4. 目录结构与文件职责

```
src/com/marx/wxcall/
├─ ConfigActivity.java    # 全部界面：四页签、权限引导页、人卡、添加页、设置、帮助入口（113KB，主战场）
├─ AutoService.java       # 无障碍服务：示教录制、手势注入、坐标回放、免提、清栈、掉线诊断（65KB）
├─ CallActivity.java      # 透明跳板（外部 Intent 直接拨号）
├─ WxWidgetProvider.java  # 桌面小组件，按 widgetId 绑定人
├─ ShortcutHelper.java    # 桌面快捷方式（备选入口）
├─ LIcon.java             # 自绘线性图标
├─ ImgUtil.java           # 头像居中裁方 + 圆角
├─ Prefs.java             # SharedPreferences 封装（名单/脚本/开关）注意 getStr 只有 2 参数
├─ MiuiPerm.java          # 系统权限跳转（已品牌无关化）
├─ HelpActivity.java      # 应用内图文教程：六个品牌 tab（小米/vivo/荣耀/OPPO/三星/其他）
├─ GuideOverlay.java      # 系统设置页贴底引导浮层（可选悬浮窗，TYPE_APPLICATION_OVERLAY）
├─ PermSheet.java         # 应用内底部授权说明弹窗
├─ PinReceiver.java       # 快捷方式创建回调
├─ FloatLabelEdit.java    # 浮动标签输入框
└─ Ui.java                # 【唯一设计 token 源】色值/尺寸/字号/动效时长 —— 新增文件，尚未提交
res/                      # 布局、字符串、无障碍与小组件配置
docs/                     # 全部文档与静态主页（见第 1 节）
```

---

## 5. 当前状态（交接节点，最重要）

- **版本**：`versionCode=3 / versionName=1.2`（2026-12-12 按用户确认升级）。
- **APK**：`dist/JianMian_v1.2.apk`（354 KB / 362,640 字节，已签名，证书指纹与旧版一致）。
- **编译**：2026-12-12 重新编译签名通过（手动执行 7 步等价流程，因 javac 的过时 API 提示触发 PowerShell `$ErrorActionPreference='Stop'` 中断，非编译错误）。
- **Git**：分支 `main`，提交 `82d0411` 已推送 `origin/main`，tag `v1.2` 已推送；工作区干净。
- **Release**：`https://github.com/MarxLuck/jianmian/releases/tag/v1.2`，标题「见一面 v1.2 · 设置瘦身、不锁死与拨号稳定性」，附件 `JianMian_v1.2.apk`（362,640 字节，SHA-256 `72f3fce8e5451838c5c6ce0fba9451872cd00bf75ba4c345de8df6b28ee9b2c8`；下载回读与本地一致，v2/v3 签名校验通过，证书 `08528dd3…46a65a`）。
- **工作区**：干净（`dist/`、`keystore.jks` 被 `.gitignore` 排除，不进仓库）。

> 历史节点留档：交接当时本地领先远端 1 个提交 `22b5fa4`，另有 14 个已修改文件 + 未跟踪的 `Ui.java`，全部未提交。下列清单即那批改动的原始快照。

```
M  README.md
M  docs/HOW-IT-WORKS.md
M  docs/PERMISSIONS.md
M  src/com/marx/wxcall/AutoService.java
M  src/com/marx/wxcall/CallActivity.java
M  src/com/marx/wxcall/ConfigActivity.java
M  src/com/marx/wxcall/FloatLabelEdit.java
M  src/com/marx/wxcall/GuideOverlay.java
M  src/com/marx/wxcall/HelpActivity.java
M  src/com/marx/wxcall/LIcon.java
M  src/com/marx/wxcall/MiuiPerm.java
M  src/com/marx/wxcall/PermSheet.java
M  src/com/marx/wxcall/PinReceiver.java
?? src/com/marx/wxcall/Ui.java
```

**当前遗留**：无。2026-12-12 已完成 v1.2 全流程：提交 `82d0411`、推送 `main`、打 tag `v1.2`、建 Release 并上传 `JianMian_v1.2.apk`（下载回读 SHA-256 与签名证书均与本地一致）。

---

## 6. 已完成改动清单（按轮次；v1.1 / v1.2 均已提交推送）

1. **权限引导重做**（已推送部分）：参考网易样式做"应用内大引导页 + 系统设置页贴底浮层"。新增 `SYSTEM_ALERT_WINDOW`（可选，未授权降级为长 Toast）；新增 `GuideOverlay.java`。
2. **授权流程简化**（提交 `22b5fa4`，未推送）：能弹窗的绝不跳设置页。桌面快捷方式改 `requestPinShortcut()` 直接弹系统确认框；其余权限先弹 `PermSheet` 说明用途再跳。新增 `PermSheet.java`。
3. **全应用 UI 统一**：新增 `Ui.java` 作唯一 token 源；圆角/间距/字号/图标尺寸/动效统一；主按钮改纯绿。
4. **权限状态配色**：权限未获取=白底描边、已获取=绿实心；添加页卡片"待完成白 / 已完成浅绿"。取消照片下方小展示框；照片占位区加浅边框+提示。
5. **无障碍掉权限诊断**：`AutoService` 新增 `record()/diagText()`，连接/断开/覆盖安装事件写入 `SharedPreferences("acc_diag")`（保留 30 条）；设置页加"无障碍掉线记录"入口；两处 `isAutoOn()` 从 `contains` 改为 `ComponentName` 精确比对。
6. **静音键尝试**：新增 `S_UNMUTE=11` 步，`findMuteButton()` 仅当节点明确含"已静音/取消静音/unmute"等或 checked/selected 时才点，硬性排除挂断/摄像头/免提等危险按钮，读不到就跳过。**系统反射改不了微信内部静音，只能尽力尝试，不保证成功。**
7. **设计审计（P0/P1/P2 全部用户确认后执行）**：P0 #3/#4/#6（纯绿）；P1 #5/#7/#8（**保留轮播**，只收敛动效时长）；P2 #10/#11 按建议改。色号一个没改。
8. **权限图文教程核实更新**：纠正"受限设置"不是小米私有而是 Android 13+ 侧载 APK 通用机制；修正 vivo/OPPO/荣耀/华为/三星路径；六个品牌 tab 全重写；小米路径以用户真机为准未动。
9. **v1.2 改动**：设置页收纳二级「自检与诊断」；权限页 / 引导页加返回条、添加联系人不锁死；桌面小组件照片与文字分区不遮挡；拨号搜索 `ACTION_SET_TEXT` 兜底；展示页瘦身 + 远程技巧节。随 v1.2 已提交推送。

---

## 7. 已确认决策（接手不要推翻）

- 主色绿色、纯色按钮；色号统一但不变；删掉的渐变浅端不要加回。
- 保留引导页轮播（用户理由：轮播才能完整展示流程）。
- 桌面快捷方式走系统确认弹窗，非跳设置页。
- 静音功能"保留并尝试点微信静音键"，不删除、不只改文案。
- 教程里品牌名用通用叫法（如"荣耀/华为""vivo/iQOO"），提示文案品牌无关化。
- 不做适老化、不做黑色按钮、不做大改版。

---

## 8. 未完成 / 待办（交给下一位 AI）

### 8.1 应用内教程底部固定品牌 Logo【已完成，2026-12-10】
- **用户原话**："我希望在图文教程的最下固定一个品牌 logo，方便别人快速识别对应的品牌。"
- **已确认的两点**：
  - 位置：**应用内教程页面**，即 `HelpActivity.java` 那六个品牌 tab 的教程页；**不是** `docs/index.html`，也**不是** `docs/PERMISSIONS.md`。
  - 形式：**官方品牌 logo**（各手机厂商真实 logo 图片）。
- **已落地**：
  - 素材：`res/drawable-nodpi/logo_{xiaomi,vivo,honor,huawei,oppo,samsung}.png`（官方 SVG 栅格化，180px 高、透明底、6 张合计 170 KB）。
  - 代码：`HelpActivity` 新增 `int[][] LOGO`（顺序同 `BRANDS`，一页可挂多张；"其他"=空数组）；ScrollView 之后加**常驻底部条**——1px `Ui.LINE` 分割线 + 横向 `logoRow`，`show(idx)` 里按数组重建 ImageView：单标 160×34dp，"荣耀/华为"两张并排各 146×26dp（左右 margin 6dp），全部 `FIT_CENTER`，无图时整条 `GONE`。
  - 采用"常驻底栏"而非"content 末尾"，因为用户原话是"最下**固定**"；若想改回跟随内容末尾，把 `root.addView(footer)` 改成 `content.addView(logoRow)` 即可。
- **说明**：`其他` 页无统一标识，底部条隐藏。荣耀/华为共页放 **HONOR + 华为** 两张官方标（用户 12-10 明确要求"一起放"）。商标使用由用户自行确认。

### 8.2 上线（v1.1 / v1.2 均已完成）
1. ✅ 用户校验教程与 APK 通过（"测试过了 没问题"）。
2. ✅ 新版本号 1.1 → `versionCode=2 / versionName=1.1`。
3. ✅ 一次性提交全部改动（含 `Ui.java`、6 张 logo PNG、HANDOFF.md）+ 推送 `main`（SSL 用 schannel，凭据走 wincred）+ tag `v1.1`。
4. ✅ Release 已建：`v1.1`，标题「见一面 v1.1 · 授权流程与界面统一」，附件 `JianMian_v1.1.apk`（上传后回读校验 SHA-256 与本地一致）。
5. ✅ 用户确认版本号 1.2 → `versionCode=3 / versionName=1.2`；重新签名 `dist/JianMian_v1.2.apk`（362,640 字节）。
6. ✅ 提交 `82d0411` 推送 `main` + tag `v1.2`。
7. ✅ Release 已建：`https://github.com/MarxLuck/jianmian/releases/tag/v1.2`，附件 `JianMian_v1.2.apk`（SHA-256 `72f3fce8…b2c8`，下载回读与本地一致，签名证书 `08528dd3…46a65a`）。

---

## 9. 给接手 AI 的建议工作流

1. 读第 0 节三条硬约束 + `.workbuddy/memory/2026-12-10.md`（每轮改动的来龙去脉）。
2. 需要看整体效果：直接装 `dist/JianMian_v1.2.apk`；需要改代码：从 `ConfigActivity.java` 和 `Ui.java` 入手。
3. 每次改动后跑 `.\build.ps1` 验证 7 步通过、签名不变。构建环境：`JAVA_HOME=C:\Users\marx\jdk17\jdk-17.0.13+11`、`ANDROID_SDK_ROOT=%LOCALAPPDATA%\Android\Sdk`、`JIANMIAN_STOREPASS` 用本地私存的签名密码（**不要写进仓库**）。
4. **除非用户明确给新版本号，否则不要 commit / push / 升版本 / 换 Release 附件。**
5. 本机 PowerShell PATH 里没有 `git`，用便携版 `D:\workbuddy\versions\5.13.1\resources\vendor\PortableGit\mingw64\bin\git.exe`（Bash 里 `git` 可用）；凭据走 wincred，Release API 复用同一 PAT + `Invoke-RestMethod`。
6. 品牌 logo 用官方素材（`res/drawable-nodpi/logo_*.png`），不要用自绘文字标识代替。
