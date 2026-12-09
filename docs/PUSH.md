# 推送到 GitHub（当前状态与命令）

## 当前状态

本地仓库已就绪，**推送这一步尚未执行**——本次会话里 GitHub 连接器授权被跳过，环境也没有 `gh` CLI。代码已全部提交，工作区干净：

```
baf6d19 docs: 网页链接改为从 Pages 地址自动推断
4425346 见一面 v1.0: 全新界面、引导页、浮动标签、四套图标主题与网页展示页
57e76a3 init: WeChat one-tap video v3.18 source
```

- 分支：`main`，无 remote
- 已确认 `keystore.jks`、`dist/*.apk`、`backup-icons/` 都被 `.gitignore` 排除，不会进公开仓库

## 方式 A：让 WorkBuddy 推送（推荐）

在对话左下角「＋」→ 连接器里把 **GitHub** 授权连上，然后说一句「推送到 GitHub」即可。连上后我可以创建仓库、推送、打 tag、建 Release 并把 APK 作为附件上传。

## 方式 B：命令行手动推送

先在 GitHub 网页新建一个**空仓库**（不要勾 README / License / .gitignore），建议名 `jianmian`，然后：

```powershell
cd wechat-one-tap-video

git remote add origin https://github.com/<你的用户名>/jianmian.git
git push -u origin main

# 打 tag 并建 Release（APK 作为附件手动上传 dist\JianMian_v1.0.apk）
git tag v1.0
git push origin v1.0
```

Release 正文模板见 `docs/GITHUB-RELEASE.md`，签名指纹也已写在里面。

## 开启项目展示页

仓库 → Settings → Pages → Source 选 `Deploy from a branch` → Branch 选 `main`、目录选 `/docs` → Save。

发布后访问 `https://<用户名>.github.io/jianmian/`。展示页 `docs/index.html` 会自动从该地址推断出仓库链接和 v1.0 Release 下载地址，无需手工改 URL。

> 这个 Pages 地址同时可以用来托管 `docs/PRIVACY.md`（应用商店要求隐私政策公开 URL），建议把隐私政策内容也做成一个页面放在 `docs/` 下。

## 仓库建议设置

| 项 | 值 |
| --- | --- |
| 描述 | 非官方 · 坐标回放 · 仅供家庭自用：点一下桌面照片，自动给家人打微信视频 |
| Topics | `android` `accessibility-service` `wechat` `appwidget` `no-gradle` `java` `family` `ui-automation` |
| License | Unlicense（公有领域，已有 `LICENSE`） |
| Social preview | 上传 `docs/assets/banner.png` |

## 提醒

- **不要把 `keystore.jks` 传上去**：一旦公开，任何人都能签发同名应用，且丢了就无法给商店应用发更新。
- APK 走 Release 附件，不要提交进仓库。
- 许可为 Unlicense（公有领域），LICENSE 无署名；提交作者也已中性化，不含个人标识。
