import type { HistoryResponse, Identity } from './types';

/**
 * 请求后端生成或刷新随机匿名身份（传入 existingToken 时保留原会话仅换马甲）。
 */
export async function fetchRandomIdentity(existingToken?: string): Promise<Identity> {
  const qs = existingToken ? `?token=${encodeURIComponent(existingToken)}` : '';
  const res = await fetch(`/api/identity/random${qs}`, { method: 'POST' });
  if (!res.ok) throw new Error('获取匿名身份失败');
  return res.json();
}

/**
 * 游标分页拉取历史消息：不传 beforeId 拉取最新消息，传 beforeId 加载更早消息。
 */
export async function fetchHistory(beforeId?: number, limit = 30): Promise<HistoryResponse> {
  const params = new URLSearchParams({ limit: String(limit) });
  if (beforeId != null) params.set('beforeId', String(beforeId));
  const res = await fetch(`/api/messages?${params.toString()}`);
  if (!res.ok) throw new Error('加载历史消息失败');
  return res.json();
}

/**
 * 上传聊天图片（multipart/form-data），返回可访问的相对路径 /uploads/...。
 */
export async function uploadImage(file: File): Promise<{ url: string; filename: string; size: number }> {
  const form = new FormData();
  form.append('file', file);
  const res = await fetch('/api/upload/image', {
    method: 'POST',
    body: form,
  });
  const data = await res.json();
  if (!res.ok) {
    throw new Error(data?.message || '图片上传失败');
  }
  return data;
}

/**
 * 根据当前页面协议自动拼接 WebSocket 地址（兼容 HTTP/HTTPS、局域网与花生壳穿透）。
 */
export function buildWsUrl(): string {
  const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  return `${proto}//${window.location.host}/ws/chat`;
}
