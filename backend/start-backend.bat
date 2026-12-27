@echo off
chcp 65001 >nul
set JAVA_HOME=D:\develop\Java\jdk-25
set PATH=%JAVA_HOME%\bin;%PATH%
cd /d D:\develop\Projects\class-chat\backend
echo 正在启动班级匿名公共群聊后端服务 (http://127.0.0.1:8080)...
java -jar target\class-chat-backend-1.0.0.jar
pause
