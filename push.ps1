# 一键推送到 GitHub（走本地 git，二进制资源与 git 历史都完整）
# 前提：先在 GitHub 网页建一个名为 jianmian 的 Public 空仓库，不要勾 README / .gitignore / License
# 用法：在项目根目录执行  .\push.ps1
# 首次会由 Git Credential Manager 弹出 GitHub 登录，完成一次即可

param(
    [string]$Owner = "MarxLuck",
    [string]$Repo  = "jianmian"
)

$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

$remote = "https://github.com/$Owner/$Repo.git"

# 校验仓库是否已创建
Write-Output "Checking $Owner/$Repo ..."
git ls-remote $remote 2>&1 | Out-Null
if ($LASTEXITCODE -ne 0) {
    throw "仓库不存在或无权限。请先到 https://github.com/new 建一个名为 $Repo 的 Public 空仓库（不要勾选任何初始化文件），再运行本脚本。"
}

git remote remove origin 2>$null | Out-Null
git remote add origin $remote

Write-Output "Pushing ... (若弹出 GitHub 登录窗口，请完成授权)"
git push -u origin main
if ($LASTEXITCODE -ne 0) { throw "push 失败" }

if (-not (git tag -l v1.0)) { git tag v1.0 }
git push origin v1.0

Write-Output ""
Write-Output "OK -> https://github.com/$Owner/$Repo"
Write-Output "接着：网页建 Release v1.0，把 dist\JianMian_v1.0.apk 作为附件上传（不要提交进仓库）。"
Write-Output "Pages：Settings -> Pages -> Deploy from a branch -> main + /docs"
