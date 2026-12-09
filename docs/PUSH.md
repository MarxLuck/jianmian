# 推送到 GitHub（当前状态与命令）

## 当前状态：已推送 ✅

仓库已发布到 **https://github.com/MarxLuck/jianmian**，`main` 分支与 `v1.0` tag 均已推送，全部源码、文档、`docs/assets` 贴图与 `icon-themes` 图标主题完整。

- 许可：**Unlicense**（公有领域，无需署名）
- 提交作者：`JianMian Contributors <noreply@users.noreply.github.com>`
- 历史为干净提交：不含明文签名密码、不含个人作者名
- `keystore.jks`、`dist/*.apk`、`backup-icons/` 均被 `.gitignore` 排除

> GitHub 连接器（GitHub App）无权创建个人仓库（`403 Resource not accessible by integration`），所以仓库是在网页手动创建后，用本地 `git push` 推送的——这也是推荐方式，因为连接器的文件接口只接受文本，会损坏 PNG。

## 已完成 ✅

- **Release v1.0**：`见一面 v1.0 · 首个正式版`，附件 `JianMian_v1.0.apk`（181847 字节）
  https://github.com/MarxLuck/jianmian/releases/tag/v1.0
- **GitHub Pages**：`main` / `docs` 已发布，展示页与贴图均可访问
  https://MarxLuck.github.io/jianmian/
- **仓库 About**：中文描述已填写

无需再做任何操作。

## 备选：一键脚本推送

建好空仓库后，在项目根目录执行：

```powershell
.\push.ps1
```

脚本会校验仓库是否存在、配置 remote、推送 `main`、打 `v1.0` tag。首次会由 Git Credential Manager 弹出 GitHub 登录，完成一次即可。走的是本地 git，**二进制 PNG 和 git 历史都完整**——连接器的文件接口只接受文本，直接推图片会损坏，所以不用它推图片。

Release 正文模板见 `docs/GITHUB-RELEASE.md`；APK 请作为 Release 附件手动上传 `dist/JianMian_v1.0.apk`，不要提交进仓库。

> 包名 `com.marx.wxcall` 保留：`marx` 与 GitHub 账号名一致，不构成额外信息泄露。

## 开启项目展示页

仓库 → Settings → Pages → Source 选 `Deploy from a branch` → Branch 选 `main`、目录选 `/docs` → Save。

发布后访问 `https://MarxLuck.github.io/jianmian/`。展示页 `docs/index.html` 会自动从该地址推断仓库链接和 v1.0 Release 下载地址。这个 Pages 地址也可用于托管隐私政策，正好填应用商店要求的公开 URL。

## 仓库建议设置

| 项 | 值 |
| --- | --- |
| 描述 | 非官方 · 坐标回放 · 仅供家庭自用：点一下桌面照片，自动给家人打微信视频 |
| Topics | `android` `accessibility-service` `wechat` `appwidget` `no-gradle` `java` `family` `ui-automation` |
| License | Unlicense（已有 `LICENSE`，无署名） |
| Social preview | 上传 `docs/assets/banner.png` |

## 上传前安全检查（已完成）

- [x] 明文签名密码：原写在 `build.ps1` 与 `docs/RELEASE.md`，已改为环境变量 `JIANMIAN_STOREPASS` / `-StorePass` 传入，仓库内无密码
- [x] git 历史：重建为单提交，旧历史里的密码与 `marx` 作者名已彻底移除
- [x] 许可署名：MIT → Unlicense，无 `Copyright (c) ... marx`
- [x] 联系方式占位：隐私政策与上架材料中的邮箱/姓名占位改为「GitHub Issues 联系」或「上架前填写」
- [x] 图片元数据：全部 PNG 无文本元数据（不会夹带路径或作者）
- [x] 密钥与产物：`*.jks`、`*.keystore`、`*.apk`、`dist/`、`backup-icons/` 均被忽略
- [x] 本地绝对路径 / 用户名：全库扫描无命中
- [x] 构建验证：改用环境变量密码后重新编译通过，签名指纹不变（`08528dd3…`）

**仍需注意**：包名是 `com.marx.wxcall`，含 `marx` 字样。若你不希望公开这个标识，需要在上架前改包名——但改包名等于换一个新应用身份（已装用户要卸载重装、商店条目要重建），所以我没有擅自改。

## 提醒

- **不要把 `keystore.jks` 传上去**：一旦公开，任何人都能签发同名应用，且丢了就无法给商店应用发更新。
- APK 走 Release 附件，不要提交进仓库。
- 本项目全部由 AI 完成，README 与展示页均已标注。
