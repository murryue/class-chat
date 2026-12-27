@echo off
chcp 65001 >nul
set PATH=D:\develop\Web\nodejs;%PATH%
cd /d D:\develop\Projects\class-chat\frontend
echo 正在构建前端生产包...
call pnpm build
if errorlevel 1 (
    echo 构建失败！
    pause
    exit /b 1
)
echo 正在同步到 Nginx 静态目录...
powershell -NoProfile -Command "Remove-Item 'D:\develop\Docker\nginx\html\*' -Recurse -Force -ErrorAction SilentlyContinue; Copy-Item 'D:\develop\Projects\class-chat\frontend\dist\*' 'D:\develop\Docker\nginx\html' -Recurse -Force"
echo 发布完成！请刷新 http://localhost 查看最新页面。
pause
