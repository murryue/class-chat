/** 匿名用户身份信息 */
export interface Identity {
  /** 浏览器持久化的唯一匿名会话标识 */
  token: string;
  /** 随机分配的校园匿名花名 */
  nickname: string;
  /** 头像配置串，格式为 "表情|背景色|前景色" */
  avatar: string;
}

/** 单条消息下某个表情的点赞统计 */
export interface ReactionSummary {
  emoji: string;
  count: number;
  /** 点过该表情的用户 token 列表，用于判断当前用户是否已点 */
  users: string[];
}

/** 被引用原消息的精简预览 */
export interface ReplyPreview {
  id: number;
  senderName: string;
  msgType: 'TEXT' | 'IMAGE' | string;
  content: string | null;
  imageUrl: string | null;
}

/** 聊天消息完整数据结构 */
export interface ChatMessage {
  id: number;
  senderToken: string;
  senderName: string;
  senderAvatar: string;
  msgType: 'TEXT' | 'IMAGE' | string;
  content: string | null;
  imageUrl: string | null;
  replyToId: number | null;
  replyPreview: ReplyPreview | null;
  createdAt: string;
  reactions: ReactionSummary[];
}

/** 历史消息游标分页返回结构 */
export interface HistoryResponse {
  items: ChatMessage[];
  hasMore: boolean;
}

/** 实时在线状态（人数与在线成员列表） */
export interface OnlineStatus {
  count: number;
  users: Identity[];
}
