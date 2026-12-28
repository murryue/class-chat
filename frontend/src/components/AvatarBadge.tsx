import { parseAvatar } from '../utils';

interface AvatarBadgeProps {
  /** 头像配置串（格式："表情|背景色|前景色"） */
  avatar: string;
  /** 头像尺寸：sm / md / lg */
  size?: 'sm' | 'md' | 'lg';
  className?: string;
}

/**
 * 柔和马卡龙色系的匿名圆形头像徽章组件。
 */
export function AvatarBadge({ avatar, size = 'md', className = '' }: AvatarBadgeProps) {
  const { emoji, bg, fg } = parseAvatar(avatar);
  const sizeClass =
    size === 'sm'
      ? 'w-7 h-7 text-sm'
      : size === 'lg'
        ? 'w-10 h-10 text-lg'
        : 'w-9 h-9 text-base';

  return (
    <div
      className={`shrink-0 rounded-full flex items-center justify-center select-none shadow-xs border border-white/80 ${sizeClass} ${className}`}
      style={{ backgroundColor: bg, color: fg }}
      aria-hidden="true"
    >
      <span>{emoji}</span>
    </div>
  );
}
