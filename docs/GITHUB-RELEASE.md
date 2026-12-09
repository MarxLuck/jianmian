# GitHub 公布材料（见一面 v1.0）

## 一、仓库基础信息

| 字段 | 建议值 |
| --- | --- |
| 仓库名 | `jianmian` 或 `jianmian-android` |
| 短描述 | 非官方 · 坐标回放 · 仅供家庭自用：点一下桌面照片，自动给家人打微信视频 |
| 可见性 | Public（要公布就公开；若只想小范围，Private 亦可） |
| License | Unlicense（公有领域，无需署名；仓库已有 `LICENSE`） |
| 默认分支 | `main` |
| Topics | `android` `accessibility-service` `wechat` `appwidget` `no-gradle` `java` `family` `ui-automation` |

> 短描述里务必保留「非官方、坐标回放、仅供家庭自用」——这三个词能挡掉大部分「为什么我的手机用不了」「是不是官方」类 issue。

## 二、置顶声明（建议放在 README 最上方）

```markdown
> ⚠️ **非官方项目**，与腾讯公司无关，「微信」为腾讯的商标。
> 本应用走的是**示教录制 + 坐标回放**：换手机、改分辨率、微信大版本更新后都要重新示教。
> 仅供家庭自用与 Android 自动化技术学习，请勿用于骚扰、监控或任何未经对方同意的场景。
```

## 三、Release v1.0 说明

**Tag**：`v1.0`
**标题**：`见一面 v1.0 · 首个正式版`

正文：

```markdown
## 见一面 v1.0

给家人用的 Android 小工具：年轻人设置一次，之后老人只需点一下桌面上的亲人照片，
手机便自动打开微信、找到这个人、发起视频通话。

### 本版内容
- 全新界面：白底 + 绿色主色，五个页面统一带图标与分组
- 首次进入引导页：三步演示，可自动轮播 / 手动滑动 / 点圆点切换，并支持「先跳过，自己看看」
- 输入框浮动标签 + 常驻帮助文字
- 配置完成后直接引导「添加到桌面组件」
- 直观的「头像 + 摄像头」启动器图标
- 正式发布签名

### 安装
下载附件 `JianMian_v1.0.apk`，Android 8.0 及以上。
安装后需手动开启无障碍服务（小米还需「允许应用获取权限」），详见 `docs/PERMISSIONS.md`。

### 签名核对
SHA-256: `08528dd3f609f9586d518cce31882029d9ec6501c9f1f87af5bf33801846a65a`

### 已知限制
- 坐标回放天生脆弱，换机型 / 改字体 / 微信改版后需重录
- 覆盖安装后无障碍可能失效，关开一次或重装
- UI 自动化可能违反微信用户协议，账号风险自负

详见 [README](../../README.md)、[已知限制](../../README.md#已知限制)、[隐私政策](../../docs/PRIVACY.md)。

> 非官方项目，与腾讯公司无关。仅供家庭自用与技术学习。
```

**附件**：把 `dist/JianMian_v1.0.apk` 拖到 Release 的附件区。**不要**把它提交进仓库（`.gitignore` 已排除 `dist/` 与 `*.apk`）。

## 四、发布前的仓库文件清单

应该进仓库的（29 个源码/资源 + 文档）：

```
.gitignore
LICENSE
README.md
AndroidManifest.xml
build.ps1
docs/CHANGELOG.md
docs/HOW-IT-WORKS.md
docs/PERMISSIONS.md
docs/PRIVACY.md        ← 新增
docs/RELEASE.md
docs/STORE-LISTING.md  ← 新增
docs/GITHUB-RELEASE.md ← 本文件
res/                   （drawable/layout/mipmap/values/xml，共 14 个）
src/com/marx/wxcall/   （12 个 Java，含新增 FloatLabelEdit.java）
```

**绝不能进仓库**：
- `keystore.jks`、`keystore_old_wxcall.jks`（`.gitignore` 的 `*.jks` 已挡）
- `dist/*.apk`、`build/`（已挡）
- `backup-icons/`（旧图标与旧签名备份，已单独加入忽略）

发布前跑一遍确认：

```powershell
git status --short
git check-ignore -v keystore.jks dist/JianMian_v1.0.apk
```

## 五、推送步骤

仓库目前是本地 `git init` 后的一次初始提交，之后的所有改动**尚未提交**。按下面顺序：

```powershell
cd 项目根目录
git add .
git status --short          # 再确认一遍没有 .jks / .apk / backup-icons
git commit -m "见一面 v1.0: 全新界面、引导页、浮动标签、正式签名"

# 在 GitHub 网页新建空仓库（不要勾 README / License / .gitignore），然后：
git remote add origin https://github.com/<你的用户名>/jianmian.git
git push -u origin main

# 打 tag 并建 Release（附件传 APK）
git tag v1.0
git push origin v1.0
```

## 六、公布时的几点提醒

1. **别把签名密钥传上去**：keystore 一旦公开，任何人都能签发同名应用；且丢了就无法给商店应用发更新。
2. **许可**：已改用 Unlicense（公有领域奉献），LICENSE 里没有任何署名，不需要填姓名。
3. **包名**：仍是 `com.marx.wxcall`（含个人名）。若要公开且介意，可在上架前改成 `com.marx.jianmian` 之类——但改包名等于新应用身份，已装用户需卸载重装。
4. **审核风险**：项目依赖无障碍服务模拟点击微信，`docs/STORE-LISTING.md` 与 `docs/RELEASE.md` 已写明商店过审风险，公开仓库时建议在 README 显眼处也保留免责声明。
5. **Issue 预期**：绝大多数会是「我的手机用不了」——在 README 已知限制和仓库描述里写清「坐标回放、非官方、仅供家庭自用」能有效减少这类提问。
