# 班级匿名公共群聊 Web 项目 (`class-chat`)

前后端分离 + Docker 容器化中间件（MySQL 9.7 + Redis 8 + Nginx）的极简校园风实时匿名群聊应用。

## 目录结构

```text
class-chat/
├── backend/     # JDK 25 + Spring Boot 4.1.4 + MyBatis-Plus 3.5.19 + WebSocket + Redis
├── frontend/    # React 19 + TypeScript + Vite 8 + Tailwind CSS v4
├── docs/        # Apifox 接口文档 (openapi.yaml) 与 WebSocket 协议说明
├── sql/         # MySQL 9.7 数据库建表脚本 (init.sql)
└── nginx/       # Nginx 反向代理配置备份 (default.conf)
```

## 快速启动

1. **启动基础设施**：确保 Docker Desktop 中的 `mysql9`（`3306`）、`redis`（`6379`）、`nginx`（`80`）处于运行状态。
2. **启动后端**：双击 `backend/start-backend.bat`，或在 IntelliJ IDEA 中打开 `backend/` 目录运行 `ClassChatApplication`。
3. **前端开发 / 发布**：
   - 开发调试：在 `frontend/` 目录运行 `pnpm install && pnpm dev`（`http://localhost:5173`）
   - 一键发布到 Nginx：双击 `frontend/deploy-frontend.bat`，访问 `http://localhost`

## Apifox 接口文档导入

在 Apifox 中选择 **项目设置 -> 导入数据 -> OpenAPI/Swagger**，导入 `docs/openapi.yaml` 即可。WebSocket 调试协议见 `docs/WEBSOCKET_API.md`。
