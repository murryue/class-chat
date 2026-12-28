import { CornerUpLeft, SmilePlus } from 'lucide-react';
import { useState } from 'react';
import type { ChatMessage } from '../types';
import { formatTime, QUICK_REACTIONS } from '../utils';
import { AvatarBadge } from './AvatarBadge';

interface MessageItemProps {
  /** 单条聊天消息数据 */
  message: ChatMessage;
  /** 是否为当前用户自己发送的消息（决定左右布局与气泡配色） */
  isSelf: boolean;
  /** 当前用户的匿名 token（用于高亮自己点过的表情回应） */
  myToken: string;
  /** 是否处于被引用跳转后的高亮闪烁状态 */
  highlighted: boolean;
  /** 点击“引用回复”回调 */
  onReply: (msg: ChatMessage) => void;
  /** 点击表情回应（点赞/取消）回调 */
  onToggleReaction: (messageId: number, emoji: string) => void;
  /** 点击引用预览条跳转到原消息回调 */
  onJumpToMessage: (messageId: number) => void;
  /** 点击图片放大查看回调 */
  onPreviewImage: (url: string) => void;
}

/**
 * 单条群聊消息气泡组件：支持文本/图片展示、引用预览、悬停操作栏与表情回应胶囊。
 */
export function MessageItem({
  message,
  isSelf,
  myToken,
  highlighted,
  onReply,
  onToggleReaction,
  onJumpToMessage,
  onPreviewImage,
}: MessageItemProps) {
  // 控制快捷表情选择浮层显隐
  const [showReactBar, setShowReactBar] = useState(false);

  return (
    <div
      id={`msg-${message.id}`}
      className={`group flex items-start gap-2.5 px-2 py-1.5 transition-colors ${
        isSelf ? 'flex-row-reverse' : 'flex-row'
      } ${highlighted ? 'msg-highlight' : ''}`}
      onMouseLeave={() => setShowReactBar(false)}
    >
      <AvatarBadge avatar={message.senderAvatar} size="md" className="mt-0.5" />

      <div className={`flex flex-col max-w-[78%] sm:max-w-[70%] ${isSelf ? 'items-end' : 'items-start'}`}>
        {/* 发送者花名与时间 */}
        <div className={`flex items-center gap-2 mb-1 px-1 ${isSelf ? 'flex-row-reverse' : 'flex-row'}`}>
          <span className="text-xs font-medium text-slate-600">{message.senderName}</span>
          <span className="text-[11px] text-slate-400">{formatTime(message.createdAt)}</span>
        </div>

        {/* 消息气泡与悬停操作按钮行 */}
        <div className={`relative flex items-center gap-1.5 ${isSelf ? 'flex-row-reverse' : 'flex-row'}`}>
          <div
            className={`rounded-2xl px-3.5 py-2.5 text-[14.5px] leading-relaxed break-words shadow-xs ${
              isSelf
                ? 'bg-blue-500 text-white rounded-tr-sm'
                : 'bg-white text-slate-800 border border-slate-200/80 rounded-tl-sm'
            }`}
          >
            {/* 引用回复的原消息预览卡片 */}
            {message.replyPreview && (
              <button
                type="button"
                onClick={() => onJumpToMessage(message.replyPreview!.id)}
                className={`mb-2 w-full text-left rounded-xl px-2.5 py-1.5 text-xs border-l-2 transition-opacity hover:opacity-90 ${
                  isSelf
                    ? 'bg-blue-600/50 border-blue-200 text-blue-50'
                    : 'bg-slate-50 border-blue-400 text-slate-600'
                }`}
              >
                <div className="font-medium truncate">{message.replyPreview.senderName}</div>
                <div className="truncate opacity-85">
                  {message.replyPreview.msgType === 'IMAGE'
                    ? '[图片]'
                    : message.replyPreview.content || ''}
                </div>
              </button>
            )}

            {/* 图片消息或纯文本消息渲染 */}
            {message.msgType === 'IMAGE' && message.imageUrl ? (
              <div className="space-y-1.5">
                <img
                  src={message.imageUrl}
                  alt="聊天图片"
                  loading="lazy"
                  onClick={() => onPreviewImage(message.imageUrl!)}
                  className="max-h-64 max-w-full rounded-xl object-cover cursor-zoom-in border border-black/5 hover:opacity-95 transition-opacity"
                />
                {message.content && <p className="whitespace-pre-wrap">{message.content}</p>}
              </div>
            ) : (
              <p className="whitespace-pre-wrap">{message.content}</p>
            )}
          </div>

          {/* 悬停快捷操作栏：引用回复 + 表情回应 */}
          <div
            className={`relative flex items-center gap-0.5 opacity-0 group-hover:opacity-100 focus-within:opacity-100 transition-opacity ${
              showReactBar ? '!opacity-100' : ''
            }`}
          >
            <button
              type="button"
              onClick={() => onReply(message)}
              title="引用回复"
              className="p-1.5 rounded-full text-slate-400 hover:text-blue-600 hover:bg-blue-50 transition-colors cursor-pointer"
            >
              <CornerUpLeft className="w-3.5 h-3.5" />
            </button>
            <button
              type="button"
              onClick={() => setShowReactBar((v) => !v)}
              title="表情回应"
              className="p-1.5 rounded-full text-slate-400 hover:text-amber-500 hover:bg-amber-50 transition-colors cursor-pointer"
            >
              <SmilePlus className="w-3.5 h-3.5" />
            </button>

            {showReactBar && (
              <div
                className={`absolute bottom-full mb-1.5 z-20 flex items-center gap-1 bg-white border border-slate-200/90 shadow-lg rounded-full px-2 py-1 ${
                  isSelf ? 'right-0' : 'left-0'
                }`}
              >
                {QUICK_REACTIONS.map((emoji) => (
                  <button
                    key={emoji}
                    type="button"
                    onClick={() => {
                      onToggleReaction(message.id, emoji);
                      setShowReactBar(false);
                    }}
                    className="w-7 h-7 flex items-center justify-center rounded-full hover:bg-slate-100 hover:scale-115 transition-transform text-base cursor-pointer"
                  >
                    {emoji}
                  </button>
                ))}
              </div>
            )}
          </div>
        </div>

        {/* 气泡下方的表情回应统计胶囊 */}
        {message.reactions && message.reactions.length > 0 && (
          <div className={`flex flex-wrap gap-1.5 mt-1.5 px-1 ${isSelf ? 'justify-end' : 'justify-start'}`}>
            {message.reactions.map((r) => {
              const reactedByMe = r.users.includes(myToken);
              return (
                <button
                  key={r.emoji}
                  type="button"
                  onClick={() => onToggleReaction(message.id, r.emoji)}
                  className={`inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-xs border transition-colors cursor-pointer ${
                    reactedByMe
                      ? 'bg-blue-50 border-blue-300 text-blue-600 font-medium'
                      : 'bg-white border-slate-200 text-slate-600 hover:bg-slate-50'
                  }`}
                >
                  <span>{r.emoji}</span>
                  <span>{r.count}</span>
                </button>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
}
