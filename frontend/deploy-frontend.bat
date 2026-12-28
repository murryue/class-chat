@echo off
chcp 65001 >nul
set "PATH=D:\develop\Web\nodejs;%PATH%"
cd /d "D:\develop\Projects\class-chat\frontend"
echo Building frontend production bundle...
call pnpm build
if errorlevel 1 (
    echo Build failed!
    pause
    exit /b 1
)
echo Syncing dist to Nginx html directory...
powershell -NoProfile -Command "Remove-Item 'D:\develop\Docker\nginx\html\*' -Recurse -Force -ErrorAction SilentlyContinue; Copy-Item 'D:\develop\Projects\class-chat\frontend\dist\*' 'D:\develop\Docker\nginx\html' -Recurse -Force"
echo Done! Please refresh http://localhost
pause
