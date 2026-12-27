# 班级匿名公共群聊 — 后端服务 (`class-chat-backend`)

## 技术栈
- JDK 25 (LTS)
- Spring Boot 4.1.4
- MyBatis-Plus 3.5.19
- Spring WebSocket
- MySQL 9.7 + Redis 8

## 本地运行
1. 确保 Docker 中的 `mysql9`（`3306`）和 `redis`（`6379`）已启动。
2. 首次启动会自动建表（建表脚本亦归档在 `sql/init.sql`）。
3. 构建并启动：
   ```powershell
   mvn clean package -DskipTests
   java -jar target\class-chat-backend-1.0.0.jar
   ```
   或直接双击 `start-backend.bat`。

## 接口文档（Apifox）
- REST 接口：`docs/openapi.yaml`（直接导入 Apifox 即可）
- WebSocket 协议：`docs/WEBSOCKET_API.md`
