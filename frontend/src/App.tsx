import {
  ArrowDown,
  Image as ImageIcon,
  Loader2,
  RefreshCw,
  SendHorizontal,
  Smile,
  Sparkles,
  Users,
  WifiOff,
  X,
} from 'lucide-react';
import { useCallback, useEffect, useRef, useState } from 'react';
import { buildWsUrl, fetchHistory, fetchRandomIdentity, uploadImage } from './api';
import { AvatarBadge } from './components/AvatarBadge';
import { MessageItem } from './components/MessageItem';
import type { ChatMessage, Identity, OnlineStatus, ReactionSummary } from './types';
import { EMOJI_PICKER_LIST, formatDividerTime, shouldShowDivider } from './utils';

const STORAGE_KEY = 'class_chat_identity_v1';

export default function App() {
  const [identity, setIdentity] = useState<Identity | null>(null);
  const [switchingIdentity, setSwitchingIdentity] = useState(false);

  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [hasMore, setHasMore] = useState(false);
  const [loadingInitial, setLoadingInitial] = useState(true);
  const [loadingMore, setLoadingMore] = useState(false);

  const [onlineStatus, setOnlineStatus] = useState<OnlineStatus>({ count: 1, users: [] });
  const [showOnlineList, setShowOnlineList] = useState(false);
  const [wsConnected, setWsConnected] = useState(false);

  const [draft, setDraft] = useState('');
  const [replyTarget, setReplyTarget] = useState<ChatMessage | null>(null);
  const [showEmojiPicker, setShowEmojiPicker] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [toast, setToast] = useState<string | null>(null);
  const [previewImageUrl, setPreviewImageUrl] = useState<string | null>(null);
  const [highlightedId, setHighlightedId] = useState<number | null>(null);
  const [unreadCount, setUnreadCount] = useState(0);

  const wsRef = useRef<WebSocket | null>(null);
  const identityRef = useRef<Identity | null>(null);
  const listRef = useRef<HTMLDivElement | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const textareaRef = useRef<HTMLTextAreaElement | null>(null);
  const isNearBottomRef = useRef(true);

  identityRef.current = identity;

  const showToast = useCallback((msg: string) => {
    setToast(msg);
    window.setTimeout(() => {
      setToast((prev) => (prev === msg ? null : prev));
    }, 3000);
  }, []);

  const scrollToBottom = useCallback((smooth = true) => {
    const el = listRef.current;
    if (!el) return;
    el.scrollTo({
      top: el.scrollHeight,
      behavior: smooth ? 'smooth' : 'auto',
    });
    setUnreadCount(0);
  }, []);

  // 1. Initialize anonymous identity from localStorage or backend
  useEffect(() => {
    let cancelled = false;
    async function init() {
      try {
        const raw = localStorage.getItem(STORAGE_KEY);
        if (raw) {
          const parsed = JSON.parse(raw) as Identity;
          if (parsed?.token && parsed?.nickname && parsed?.avatar) {
            if (!cancelled) setIdentity(parsed);
            return;
          }
        }
        const created = await fetchRandomIdentity();
        localStorage.setItem(STORAGE_KEY, JSON.stringify(created));
        if (!cancelled) setIdentity(created);
      } catch {
        showToast('初始化匿名身份失败，请检查后端服务');
      }
    }
    init();
    return () => {
      cancelled = true;
    };
  }, [showToast]);

  // 2. Load initial message history
  useEffect(() => {
    let cancelled = false;
    async function load() {
      try {
        const data = await fetchHistory(undefined, 30);
        if (!cancelled) {
          setMessages(data.items);
          setHasMore(data.hasMore);
          requestAnimationFrame(() => scrollToBottom(false));
        }
      } catch {
        if (!cancelled) showToast('加载历史消息失败');
      } finally {
        if (!cancelled) setLoadingInitial(false);
      }
    }
    load();
    return () => {
      cancelled = true;
    };
  }, [scrollToBottom, showToast]);

  // 3. WebSocket connection with heartbeat & automatic reconnect
  useEffect(() => {
    let disposed = false;
    let reconnectTimer: number | null = null;
    let pingTimer: number | null = null;
    let retryDelay = 1000;

    function connect() {
      if (disposed) return;
      const ws = new WebSocket(buildWsUrl());
      wsRef.current = ws;

      ws.onopen = () => {
        setWsConnected(true);
        retryDelay = 1000;
        if (identityRef.current) {
          ws.send(JSON.stringify({ type: 'IDENTIFY', payload: identityRef.current }));
        }
        pingTimer = window.setInterval(() => {
          if (ws.readyState === WebSocket.OPEN) {
            ws.send(JSON.stringify({ type: 'PING' }));
          }
        }, 25000);
      };

      ws.onmessage = (event) => {
        try {
          const data = JSON.parse(event.data);
          if (data.type === 'NEW_MESSAGE' && data.payload) {
            const incoming = data.payload as ChatMessage;
            setMessages((prev) => {
              if (prev.some((m) => m.id === incoming.id)) return prev;
              return [...prev, incoming];
            });
            const isMine = incoming.senderToken === identityRef.current?.token;
            if (isMine || isNearBottomRef.current) {
              requestAnimationFrame(() => scrollToBottom(true));
            } else {
              setUnreadCount((c) => c + 1);
            }
          } else if (data.type === 'REACTION_UPDATE' && data.payload) {
            const { messageId, reactions } = data.payload as {
              messageId: number;
              reactions: ReactionSummary[];
            };
            setMessages((prev) =>
              prev.map((m) => (m.id === messageId ? { ...m, reactions } : m))
            );
          } else if (data.type === 'ONLINE_COUNT' && data.payload) {
            setOnlineStatus(data.payload as OnlineStatus);
          } else if (data.type === 'ERROR' && data.payload?.message) {
            showToast(data.payload.message);
          }
        } catch {
          // ignore malformed frames
        }
      };

      ws.onclose = () => {
        setWsConnected(false);
        if (pingTimer) {
          clearInterval(pingTimer);
          pingTimer = null;
        }
        if (!disposed) {
          reconnectTimer = window.setTimeout(connect, retryDelay);
          retryDelay = Math.min(retryDelay * 2, 10000);
        }
      };

      ws.onerror = () => {
        ws.close();
      };
    }

    connect();

    return () => {
      disposed = true;
      if (reconnectTimer) clearTimeout(reconnectTimer);
      if (pingTimer) clearInterval(pingTimer);
      wsRef.current?.close();
    };
  }, [scrollToBottom, showToast]);

  // Re-identify whenever identity changes (initial load or switch alias)
  useEffect(() => {
    if (identity && wsRef.current?.readyState === WebSocket.OPEN) {
      wsRef.current.send(JSON.stringify({ type: 'IDENTIFY', payload: identity }));
    }
  }, [identity]);

  // Switch anonymous alias ("换马甲")
  const handleSwitchIdentity = async () => {
    if (switchingIdentity) return;
    setSwitchingIdentity(true);
    try {
      const next = await fetchRandomIdentity(identity?.token);
      localStorage.setItem(STORAGE_KEY, JSON.stringify(next));
      setIdentity(next);
      showToast(`已切换新马甲：${next.nickname}`);
    } catch {
      showToast('换马甲失败，请稍后重试');
    } finally {
      setSwitchingIdentity(false);
    }
  };

  // Load older history messages while preserving scroll position
  const handleLoadMore = async () => {
    if (loadingMore || !hasMore || messages.length === 0) return;
    const oldestId = messages[0].id;
    const el = listRef.current;
    const prevHeight = el?.scrollHeight ?? 0;

    setLoadingMore(true);
    try {
      const data = await fetchHistory(oldestId, 30);
      setMessages((prev) => {
        const existing = new Set(prev.map((m) => m.id));
        const fresh = data.items.filter((m) => !existing.has(m.id));
        return [...fresh, ...prev];
      });
      setHasMore(data.hasMore);
      requestAnimationFrame(() => {
        if (el) {
          el.scrollTop = el.scrollHeight - prevHeight;
        }
      });
    } catch {
      showToast('加载更早消息失败');
    } finally {
      setLoadingMore(false);
    }
  };

  const handleScroll = () => {
    const el = listRef.current;
    if (!el) return;
    const distanceFromBottom = el.scrollHeight - el.scrollTop - el.clientHeight;
    isNearBottomRef.current = distanceFromBottom < 90;
    if (isNearBottomRef.current && unreadCount > 0) {
      setUnreadCount(0);
    }
    if (el.scrollTop < 40 && hasMore && !loadingMore) {
      handleLoadMore();
    }
  };

  // Send text message
  const handleSendText = () => {
    const text = draft.trim();
    if (!text || !identity) return;
    if (wsRef.current?.readyState !== WebSocket.OPEN) {
      showToast('连接正在恢复，请稍后再发');
      return;
    }

    wsRef.current.send(
      JSON.stringify({
        type: 'MESSAGE',
        payload: {
          senderToken: identity.token,
          senderName: identity.nickname,
          senderAvatar: identity.avatar,
          msgType: 'TEXT',
          content: text,
          imageUrl: null,
          replyToId: replyTarget?.id ?? null,
        },
      })
    );

    setDraft('');
    setReplyTarget(null);
    setShowEmojiPicker(false);
    if (textareaRef.current) {
      textareaRef.current.style.height = 'auto';
    }
  };

  // Upload and send image message
  const handleImageFile = async (file: File) => {
    if (!identity) return;
    if (wsRef.current?.readyState !== WebSocket.OPEN) {
      showToast('连接正在恢复，请稍后再发图片');
      return;
    }
    if (!file.type.startsWith('image/')) {
      showToast('仅支持发送图片文件');
      return;
    }
    if (file.size > 5 * 1024 * 1024) {
      showToast('单张图片大小不能超过 5MB');
      return;
    }

    setUploading(true);
    try {
      const uploaded = await uploadImage(file);
      wsRef.current.send(
        JSON.stringify({
          type: 'MESSAGE',
          payload: {
            senderToken: identity.token,
            senderName: identity.nickname,
            senderAvatar: identity.avatar,
            msgType: 'IMAGE',
            content: null,
            imageUrl: uploaded.url,
            replyToId: replyTarget?.id ?? null,
          },
        })
      );
      setReplyTarget(null);
    } catch (e) {
      showToast(e instanceof Error ? e.message : '图片发送失败');
    } finally {
      setUploading(false);
    }
  };

  // Toggle emoji reaction on a message
  const handleToggleReaction = (messageId: number, emoji: string) => {
    if (!identity || wsRef.current?.readyState !== WebSocket.OPEN) return;
    wsRef.current.send(
      JSON.stringify({
        type: 'REACTION',
        payload: {
          messageId,
          userToken: identity.token,
          emoji,
        },
      })
    );
  };

  // Jump to replied message
  const handleJumpToMessage = (messageId: number) => {
    const targetEl = document.getElementById(`msg-${messageId}`);
    if (targetEl) {
      targetEl.scrollIntoView({ behavior: 'smooth', block: 'center' });
      setHighlightedId(messageId);
      window.setTimeout(() => setHighlightedId((id) => (id === messageId ? null : id)), 1700);
    } else {
      showToast('原消息较早，可向上滚动加载更多查看');
    }
  };

  return (
    <div className="h-full w-full flex items-center justify-center sm:p-4 md:p-6 bg-gradient-to-br from-[#F4F7FB] via-[#F8FAFC] to-[#EEF4FF]">
      {/* Main campus light card */}
      <div className="relative flex flex-col w-full h-full sm:max-w-4xl sm:h-[92vh] bg-white sm:rounded-3xl sm:shadow-xl sm:shadow-slate-200/70 sm:border sm:border-slate-200/80 overflow-hidden">
        {/* Top Header */}
        <header className="shrink-0 flex items-center justify-between px-4 sm:px-6 py-3.5 bg-white/95 backdrop-blur border-b border-slate-100 z-20">
          <div className="flex items-center gap-3 min-w-0">
            <div className="w-10 h-10 rounded-2xl bg-blue-50 text-blue-600 flex items-center justify-center shrink-0">
              <Sparkles className="w-5 h-5" />
            </div>
            <div className="min-w-0">
              <div className="flex items-center gap-2">
                <h1 className="text-base sm:text-lg font-semibold text-slate-800 truncate">
                  班级匿名树洞
                </h1>
                <button
                  type="button"
                  onClick={() => setShowOnlineList((v) => !v)}
                  className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-medium bg-emerald-50 text-emerald-700 border border-emerald-200/70 hover:bg-emerald-100/70 transition-colors cursor-pointer shrink-0"
                >
                  <span className="w-1.5 h-1.5 rounded-full bg-emerald-500 animate-pulse" />
                  <span>{onlineStatus.count} 人在线</span>
                </button>
              </div>
              <p className="text-xs text-slate-400 truncate">免口令匿名畅聊 · 友善分享校园日常</p>
            </div>
          </div>

          {/* Current user identity + Switch Alias */}
          {identity && (
            <div className="flex items-center gap-2 shrink-0">
              <div className="hidden sm:flex items-center gap-2 bg-slate-50 border border-slate-200/70 rounded-full pl-1.5 pr-3 py-1">
                <AvatarBadge avatar={identity.avatar} size="sm" />
                <span className="text-xs font-medium text-slate-700 max-w-[130px] truncate">
                  {identity.nickname}
                </span>
              </div>
              <button
                type="button"
                onClick={handleSwitchIdentity}
                disabled={switchingIdentity}
                title="随机换一个新匿名花名与头像"
                className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full text-xs font-medium text-blue-600 bg-blue-50 hover:bg-blue-100 border border-blue-200/70 transition-colors cursor-pointer disabled:opacity-50"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${switchingIdentity ? 'animate-spin' : ''}`} />
                <span>换马甲</span>
              </button>
            </div>
          )}
        </header>

        {/* Online users popover */}
        {showOnlineList && (
          <div className="absolute top-16 left-4 sm:left-6 z-30 w-64 max-h-72 overflow-y-auto bg-white rounded-2xl shadow-xl border border-slate-200/90 p-3">
            <div className="flex items-center justify-between mb-2 pb-1.5 border-b border-slate-100">
              <span className="text-xs font-semibold text-slate-600 flex items-center gap-1.5">
                <Users className="w-3.5 h-3.5 text-emerald-600" />
                当前在线 ({onlineStatus.count})
              </span>
              <button
                type="button"
                onClick={() => setShowOnlineList(false)}
                className="p-0.5 text-slate-400 hover:text-slate-600 cursor-pointer"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            </div>
            <div className="space-y-1.5">
              {onlineStatus.users.length === 0 ? (
                <p className="text-xs text-slate-400 py-2 text-center">暂无在线列表</p>
              ) : (
                onlineStatus.users.map((u) => (
                  <div key={u.token} className="flex items-center gap-2 py-1 px-1.5 rounded-xl hover:bg-slate-50">
                    <AvatarBadge avatar={u.avatar} size="sm" />
                    <span className="text-xs text-slate-700 truncate flex-1">
                      {u.nickname}
                      {u.token === identity?.token && (
                        <span className="ml-1 text-[10px] text-blue-500">(我)</span>
                      )}
                    </span>
                  </div>
                ))
              )}
            </div>
          </div>
        )}

        {/* Reconnecting banner */}
        {!wsConnected && (
          <div className="shrink-0 flex items-center justify-center gap-2 py-1.5 bg-amber-50 border-b border-amber-100 text-amber-700 text-xs">
            <WifiOff className="w-3.5 h-3.5" />
            <span>正在连接群聊服务器...</span>
          </div>
        )}

        {/* Message List */}
        <main
          ref={listRef}
          onScroll={handleScroll}
          onDragOver={(e) => e.preventDefault()}
          onDrop={(e) => {
            e.preventDefault();
            const file = e.dataTransfer.files?.[0];
            if (file) handleImageFile(file);
          }}
          className="relative flex-1 overflow-y-auto chat-scroll bg-[#F7F9FC] px-3 sm:px-5 py-4 space-y-1"
        >
          {/* Load more button */}
          {hasMore && (
            <div className="flex justify-center pb-3">
              <button
                type="button"
                onClick={handleLoadMore}
                disabled={loadingMore}
                className="inline-flex items-center gap-1.5 px-3.5 py-1 rounded-full text-xs text-slate-500 bg-white border border-slate-200/80 hover:text-blue-600 hover:border-blue-200 transition-colors shadow-xs cursor-pointer"
              >
                {loadingMore && <Loader2 className="w-3 h-3 animate-spin" />}
                <span>{loadingMore ? '加载中...' : '加载更早消息'}</span>
              </button>
            </div>
          )}

          {loadingInitial ? (
            <div className="h-full flex flex-col items-center justify-center text-slate-400 gap-2">
              <Loader2 className="w-6 h-6 animate-spin text-blue-400" />
              <span className="text-xs">正在加载班级群聊记录...</span>
            </div>
          ) : messages.length === 0 ? (
            <div className="h-full flex flex-col items-center justify-center text-center px-6">
              <div className="w-14 h-14 rounded-3xl bg-blue-50 text-blue-500 flex items-center justify-center mb-3 text-2xl">
                💬
              </div>
              <p className="text-sm font-medium text-slate-700">群里还很安静</p>
              <p className="text-xs text-slate-400 mt-1">发第一条消息，开启今天的班级匿名树洞吧～</p>
            </div>
          ) : (
            messages.map((msg, idx) => {
              const prev = idx > 0 ? messages[idx - 1] : undefined;
              const showTime = shouldShowDivider(prev?.createdAt, msg.createdAt);
              return (
                <div key={msg.id}>
                  {showTime && (
                    <div className="flex justify-center my-3">
                      <span className="px-2.5 py-0.5 rounded-full text-[11px] text-slate-400 bg-slate-200/50">
                        {formatDividerTime(msg.createdAt)}
                      </span>
                    </div>
                  )}
                  <MessageItem
                    message={msg}
                    isSelf={msg.senderToken === identity?.token}
                    myToken={identity?.token || ''}
                    highlighted={highlightedId === msg.id}
                    onReply={(target) => {
                      setReplyTarget(target);
                      textareaRef.current?.focus();
                    }}
                    onToggleReaction={handleToggleReaction}
                    onJumpToMessage={handleJumpToMessage}
                    onPreviewImage={setPreviewImageUrl}
                  />
                </div>
              );
            })
          )}
        </main>

        {/* Floating unread badge */}
        {unreadCount > 0 && (
          <button
            type="button"
            onClick={() => scrollToBottom(true)}
            className="absolute bottom-24 right-6 z-20 inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-full bg-blue-500 text-white text-xs font-medium shadow-lg hover:bg-blue-600 transition-colors cursor-pointer"
          >
            <ArrowDown className="w-3.5 h-3.5" />
            <span>{unreadCount} 条新消息</span>
          </button>
        )}

        {/* Composer Area */}
        <footer className="shrink-0 bg-white border-t border-slate-100 px-3 sm:px-5 py-3">
          {/* Reply preview bar */}
          {replyTarget && (
            <div className="mb-2 flex items-center justify-between gap-2 bg-slate-50 border border-slate-200/80 rounded-xl px-3 py-1.5 text-xs">
              <div className="min-w-0 flex-1 border-l-2 border-blue-400 pl-2">
                <span className="font-medium text-blue-600">回复 {replyTarget.senderName}：</span>
                <span className="text-slate-500 truncate inline-block max-w-[260px] sm:max-w-md align-bottom">
                  {replyTarget.msgType === 'IMAGE' ? '[图片]' : replyTarget.content}
                </span>
              </div>
              <button
                type="button"
                onClick={() => setReplyTarget(null)}
                className="p-1 text-slate-400 hover:text-slate-600 cursor-pointer"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            </div>
          )}

          {/* Emoji Picker Popover */}
          <div className="relative">
            {showEmojiPicker && (
              <div className="absolute bottom-full left-0 mb-2 z-30 w-72 bg-white border border-slate-200 rounded-2xl shadow-xl p-2.5 grid grid-cols-8 gap-1">
                {EMOJI_PICKER_LIST.map((em) => (
                  <button
                    key={em}
                    type="button"
                    onClick={() => {
                      setDraft((prev) => prev + em);
                      textareaRef.current?.focus();
                    }}
                    className="w-8 h-8 flex items-center justify-center rounded-lg hover:bg-slate-100 text-lg transition-transform hover:scale-110 cursor-pointer"
                  >
                    {em}
                  </button>
                ))}
              </div>
            )}

            <div className="flex items-end gap-2 bg-slate-50 border border-slate-200/90 focus-within:border-blue-400 focus-within:bg-white rounded-2xl px-2.5 py-2 transition-colors">
              {/* Emoji button */}
              <button
                type="button"
                onClick={() => setShowEmojiPicker((v) => !v)}
                title="插入表情"
                className="p-2 rounded-xl text-slate-500 hover:text-amber-500 hover:bg-amber-50 transition-colors cursor-pointer shrink-0"
              >
                <Smile className="w-5 h-5" />
              </button>

              {/* Image upload button */}
              <button
                type="button"
                disabled={uploading}
                onClick={() => fileInputRef.current?.click()}
                title="发送图片（也支持直接粘贴截图或拖拽图片）"
                className="p-2 rounded-xl text-slate-500 hover:text-blue-600 hover:bg-blue-50 transition-colors cursor-pointer shrink-0 disabled:opacity-50"
              >
                {uploading ? (
                  <Loader2 className="w-5 h-5 animate-spin text-blue-500" />
                ) : (
                  <ImageIcon className="w-5 h-5" />
                )}
              </button>
              <input
                ref={fileInputRef}
                type="file"
                accept="image/jpeg,image/png,image/gif,image/webp"
                className="hidden"
                onChange={(e) => {
                  const file = e.target.files?.[0];
                  if (file) handleImageFile(file);
                  e.target.value = '';
                }}
              />

              {/* Textarea */}
              <textarea
                ref={textareaRef}
                rows={1}
                value={draft}
                placeholder="说点什么吧...（Enter 发送，Shift+Enter 换行，支持粘贴截图）"
                onChange={(e) => {
                  setDraft(e.target.value);
                  e.target.style.height = 'auto';
                  e.target.style.height = `${Math.min(e.target.scrollHeight, 120)}px`;
                }}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {
                    e.preventDefault();
                    handleSendText();
                  }
                }}
                onPaste={(e) => {
                  const items = e.clipboardData?.items;
                  if (!items) return;
                  for (const item of items) {
                    if (item.type.startsWith('image/')) {
                      const file = item.getAsFile();
                      if (file) {
                        e.preventDefault();
                        handleImageFile(file);
                        break;
                      }
                    }
                  }
                }}
                className="flex-1 resize-none bg-transparent text-sm text-slate-800 placeholder:text-slate-400 focus:outline-none py-1.5 max-h-[120px] leading-relaxed"
              />

              {/* Send button */}
              <button
                type="button"
                onClick={handleSendText}
                disabled={!draft.trim() || !wsConnected}
                className="p-2 rounded-xl bg-blue-500 text-white hover:bg-blue-600 disabled:bg-slate-200 disabled:text-slate-400 transition-colors cursor-pointer shrink-0"
                title="发送消息"
              >
                <SendHorizontal className="w-5 h-5" />
              </button>
            </div>
          </div>
        </footer>

        {/* Toast notification */}
        {toast && (
          <div className="absolute top-16 left-1/2 -translate-x-1/2 z-40 px-4 py-2 rounded-full bg-slate-800/90 text-white text-xs shadow-lg">
            {toast}
          </div>
        )}
      </div>

      {/* Image Lightbox Modal */}
      {previewImageUrl && (
        <div
          onClick={() => setPreviewImageUrl(null)}
          className="fixed inset-0 z-50 bg-black/75 backdrop-blur-xs flex items-center justify-center p-4 cursor-zoom-out"
        >
          <button
            type="button"
            onClick={() => setPreviewImageUrl(null)}
            className="absolute top-4 right-4 p-2 rounded-full bg-white/15 text-white hover:bg-white/25 cursor-pointer"
          >
            <X className="w-5 h-5" />
          </button>
          <img
            src={previewImageUrl}
            alt="大图预览"
            onClick={(e) => e.stopPropagation()}
            className="max-h-[90vh] max-w-[92vw] rounded-2xl shadow-2xl object-contain cursor-default"
          />
        </div>
      )}
    </div>
  );
}
