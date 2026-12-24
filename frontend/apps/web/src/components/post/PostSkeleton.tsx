/** Khung xám giữ chỗ khi bài viết đang tải (cùng kích thước với PostCard để trang không nhảy) */
export function PostSkeleton({ count = 2, withImage = true }: { count?: number; withImage?: boolean }) {
  return (
    <div role="status" aria-live="polite" className="space-y-4">
      <span className="sr-only">Đang tải bài viết</span>
      {Array.from({ length: count }, (_, i) => (
        <div
          key={i}
          aria-hidden
          className="overflow-hidden rounded-lg bg-white shadow-[0_1px_2px_rgba(0,0,0,0.2)]"
        >
          <div className="flex items-center gap-3 p-4">
            <div className="h-10 w-10 rounded-full bg-gray-200 motion-safe:animate-pulse" />
            <div className="flex-1 space-y-2">
              <div className="h-3.5 w-1/3 rounded bg-gray-200 motion-safe:animate-pulse" />
              <div className="h-3 w-1/5 rounded bg-gray-100 motion-safe:animate-pulse" />
            </div>
          </div>
          <div className="space-y-2 px-4 pb-4">
            <div className="h-3.5 w-full rounded bg-gray-200 motion-safe:animate-pulse" />
            <div className="h-3.5 w-4/5 rounded bg-gray-200 motion-safe:animate-pulse" />
          </div>
          {/* Xen kẽ có/không có ảnh cho tự nhiên */}
          {withImage && i % 2 === 0 && <div className="aspect-[16/10] bg-gray-100 motion-safe:animate-pulse" />}
          <div className="flex justify-around border-t border-gray-100 px-4 py-3">
            {[0, 1, 2].map((k) => (
              <div key={k} className="h-3.5 w-16 rounded bg-gray-100 motion-safe:animate-pulse" />
            ))}
          </div>
        </div>
      ))}
    </div>
  );
}