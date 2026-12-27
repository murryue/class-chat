import type { HistoryResponse, Identity } from './types';

export async function fetchRandomIdentity(existingToken?: string): Promise<Identity> {
  const qs = existingToken ? `?token=${encodeURIComponent(existingToken)}` : '';
  const res = await fetch(`/api/identity/random${qs}`, { method: 'POST' });
  if (!res.ok) throw new Error('获取匿名身份失败');
  return res.json();
}

export async function fetchHistory(beforeId?: number, limit = 30): Promise<HistoryResponse> {
  const params = new URLSearchParams({ limit: String(limit) });
  if (beforeId != null) params.set('beforeId', String(beforeId));
  const res = await fetch(`/api/messages?${params.toString()}`);
  if (!res.ok) throw new Error('加载历史消息失败');
  return res.json();
}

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

export function buildWsUrl(): string {
  const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  return `${proto}//${window.location.host}/ws/chat`;
}
