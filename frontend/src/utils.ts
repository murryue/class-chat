export const QUICK_REACTIONS = ['👍', '😂', '❤️', '🎉', '🔥', '😮'];

export const EMOJI_PICKER_LIST = [
  '😀', '😄', '😂', '🤣', '😊', '🥰', '😎', '🤔',
  '😮', '😭', '🤯', '🥳', '😴', '🫠', '🙃', '👍',
  '👎', '👏', '🙏', '🤝', '❤️', '🔥', '✨', '🎉',
  '💯', '📚', '☕', '🍜', '🧋', '🎓', '💻', '🐱',
];

export function parseAvatar(raw: string): { emoji: string; bg: string; fg: string } {
  const parts = (raw || '').split('|');
  return {
    emoji: parts[0] || '🐱',
    bg: parts[1] || '#DBEAFE',
    fg: parts[2] || '#2563EB',
  };
}

export function formatTime(iso: string): string {
  if (!iso) return '';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '';
  const hh = String(d.getHours()).padStart(2, '0');
  const mm = String(d.getMinutes()).padStart(2, '0');
  return `${hh}:${mm}`;
}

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

export function shouldShowDivider(prevIso: string | undefined, currIso: string): boolean {
  if (!prevIso) return true;
  const prev = new Date(prevIso).getTime();
  const curr = new Date(currIso).getTime();
  if (Number.isNaN(prev) || Number.isNaN(curr)) return false;
  return curr - prev > 5 * 60 * 1000;
}
