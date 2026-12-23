import { useState, type ReactNode } from "react";
import type { LucideIcon } from "lucide-react";

type Props = {
  /** Ảnh thật (để trống khi chưa có: hiện nền màu + icon) */
  src?: string;
  alt: string;
  /** Màu nền khi không có ảnh, VD "#0f766e" */
  tone: string;
  icon: LucideIcon;
  /** Tỉ lệ khung, VD "aspect-video", "aspect-square" */
  ratio?: string;
  className?: string;
  /** Ẩn icon dự phòng (khi đã có lớp phủ ở giữa, VD nút Play) */
  hideIcon?: boolean;
  /** Lớp phủ: thời lượng video, nhãn... */
  children?: ReactNode;
};

/** Ảnh minh hoạ có sẵn phương án dự phòng, dùng chung cho video, sản phẩm, nhóm, game */
export function Thumb({ src, alt, tone, icon: Icon, ratio = "aspect-video", className = "", hideIcon, children }: Props) {
  const [failed, setFailed] = useState(false);
  const showImage = src && !failed;

  return (
    <div className={`relative overflow-hidden bg-gray-200 ${ratio} ${className}`}>
      {showImage ? (
        <img
          src={src}
          alt={alt}
          loading="lazy"
          onError={() => setFailed(true)}
          className="h-full w-full object-cover"
        />
      ) : (
        <div
          role="img"
          aria-label={alt}
          className="flex h-full w-full items-center justify-center"
          style={{ background: `linear-gradient(135deg, ${tone}, color-mix(in srgb, ${tone} 55%, black))` }}
        >
          {!hideIcon && <Icon className="h-1/3 w-1/3 max-h-16 max-w-16 text-white/85" strokeWidth={1.5} aria-hidden />}
        </div>
      )}
      {children}
    </div>
  );
}