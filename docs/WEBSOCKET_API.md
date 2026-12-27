# WebSocket 接口协议说明（Apifox 调试参考）

- **连接地址**：
  - 后端直连：`ws://127.0.0.1:8080/ws/chat`
  - Nginx 代理：`ws://localhost/ws/chat`

## 客户端发送事件

### 1. 上报匿名身份（`IDENTIFY`）
```json
{
  "type": "IDENTIFY",
  "payload": {
    "token": "682addab47c940e1897dcf0cef2dcdc2",
    "nickname": "晚风里的柴犬#27",
    "avatar": "🐶|#FEF3C7|#D97706"
  }
}
```

### 2. 发送聊天消息（`MESSAGE`）
```json
{
  "type": "MESSAGE",
  "payload": {
    "senderToken": "682addab47c940e1897dcf0cef2dcdc2",
    "senderName": "晚风里的柴犬#27",
    "senderAvatar": "🐶|#FEF3C7|#D97706",
    "msgType": "TEXT",
    "content": "大家好！",
    "imageUrl": null,
    "replyToId": null
  }
}
```

### 3. 切换表情回应（`REACTION`）
```json
{
  "type": "REACTION",
  "payload": {
    "messageId": 1,
    "userToken": "682addab47c940e1897dcf0cef2dcdc2",
    "emoji": "👍"
  }
}
```

### 4. 心跳保活（`PING`）
```json
{ "type": "PING" }
```

## 服务端推送事件
- `PONG`：心跳响应
- `ONLINE_COUNT`：在线人数与在线成员列表变更
- `NEW_MESSAGE`：新消息实时广播
- `REACTION_UPDATE`：某条消息的表情回应计数更新
- `ERROR`：错误提示
