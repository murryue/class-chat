export interface Identity {
  token: string;
  nickname: string;
  avatar: string; // format: "emoji|bgHex|fgHex"
}

export interface ReactionSummary {
  emoji: string;
  count: number;
  users: string[];
}

export interface ReplyPreview {
  id: number;
  senderName: string;
  msgType: 'TEXT' | 'IMAGE' | string;
  content: string | null;
  imageUrl: string | null;
}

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

export interface HistoryResponse {
  items: ChatMessage[];
  hasMore: boolean;
}

export interface OnlineStatus {
  count: number;
  users: Identity[];
}
