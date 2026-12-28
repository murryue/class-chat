/** 消息悬停快捷表情回应列表 */
export const QUICK_REACTIONS = ['👍', '😂', '❤️', '🎉', '🔥', '😮'];

/** 输入框快捷 Emoji 表情面板列表 */
export const EMOJI_PICKER_LIST = [
  '😀', '😄', '😂', '🤣', '😊', '🥰', '😎', '🤔',
  '😮', '😭', '🤯', '🥳', '😴', '🫠', '🙃', '👍',
  '👎', '👏', '🙏', '🤝', '❤️', '🔥', '✨', '🎉',
  '💯', '📚', '☕', '🍜', '🧋', '🎓', '💻', '🐱',
];

/**
 * 解析后端返回的头像字符串（"表情|背景色|前景色"）。
 */
export function parseAvatar(raw: string): { emoji: string; bg: string; fg: string } {
  const parts = (raw || '').split('|');
  return {
    emoji: parts[0] || '🐱',
    bg: parts[1] || '#DBEAFE',
    fg: parts[2] || '#2563EB',
  };
}

/**
 * 格式化消息气泡旁的“时:分”时间文本。
 */
export function formatTime(iso: string): string {
  if (!iso) return '';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '';
  const hh = String(d.getHours()).padStart(2, '0');
  const mm = String(d.getMinutes()).padStart(2, '0');
  return `${hh}:${mm}`;
}

/**
 * 格式化消息流中的时间分隔线（今天显示“HH:mm”，昨天显示“昨天 HH:mm”，更早显示“M月D日 HH:mm”）。
 */
export function formatDividerTime(iso: string): string {
  if (!iso) return '';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '';
  const now = new Date();
  const isSameDay =
    d.getFullYear() === now.getFullYear() &&
    d.getMonth() === now.getMonth() &&
    d.getDate() === now.getDate();

  const yesterday = new Date(now);
  yesterday.setDate(now.getDate() - 1);
  const isYesterday =
    d.getFullYear() === yesterday.getFullYear() &&
    d.getMonth() === yesterday.getMonth() &&
    d.getDate() === yesterday.getDate();

  const hm = formatTime(iso);
  if (isSameDay) return hm;
  if (isYesterday) return `昨天 ${hm}`;
  return `${d.getMonth() + 1}月${d.getDate()}日 ${hm}`;
}

/**
 * 判断两条相邻消息间隔是否超过 5 分钟，超过则插入时间分隔线。
 */
export function shouldShowDivider(prevIso: string | undefined, currIso: string): boolean {
  if (!prevIso) return true;
  const prev = new Date(prevIso).getTime();
  const curr = new Date(currIso).getTime();
  if (Number.isNaN(prev) || Number.isNaN(curr)) return false;
  return curr - prev > 5 * 60 * 1000;
}
