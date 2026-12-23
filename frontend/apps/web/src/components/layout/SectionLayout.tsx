import { useState, type ReactNode } from "react";
import type { LucideIcon } from "lucide-react";

import { Navbar } from "../ui/Navbar";

export type SideItem<K extends string> = { key: K; label: string; icon: LucideIcon };

type Props<K extends string> = {
  title: string;
  items: SideItem<K>[];
  active: K;
  onSelect: (key: K) => void;
  /** Nội dung thêm dưới menu trong sidebar (danh mục, nhóm của bạn...) */
  sidebarExtra?: ReactNode;
  children: ReactNode;
};

/**
 * Khung chung cho Phim, Chợ, Nhóm, Trò chơi:
 * Navbar + sidebar trái (desktop) / hàng chip cuộn ngang (mobile) + nội dung.
 */
export function SectionLayout<K extends string>({
  title,
  items,
  active,
  onSelect,
  sidebarExtra,
  children,
}: Props<K>) {
  // Navbar tự biết tab đang mở từ URL; state này chỉ để thoả props cũ
  const [tab, setTab] = useState("");

  return (
    <div className="min-h-screen bg-slate-100 text-gray-800">
      <Navbar activeTab={tab} setActiveTab={setTab} />

      <div className="mx-auto flex max-w-[1400px]">
        {/* Sidebar desktop */}
        <aside className="sticky top-[61px] hidden h-[calc(100vh-61px)] w-72 shrink-0 overflow-y-auto border-r border-gray-200 bg-white px-3 py-4 lg:block">
          <h1 className="px-2 pb-3 text-2xl font-bold text-gray-900">{title}</h1>

          <nav aria-label={title} className="space-y-0.5">
            {items.map(({ key, label, icon: Icon }) => {
              const isActive = key === active;
              return (
                <button
                  key={key}
                  type="button"
                  aria-current={isActive ? "page" : undefined}
                  onClick={() => onSelect(key)}
                  className={[
                    "flex w-full items-center gap-3 rounded-lg px-2 py-2 text-left text-[15px] font-semibold transition-colors",
                    "focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500",
                    isActive ? "bg-teal-50 text-teal-800" : "text-gray-800 hover:bg-gray-100",
                  ].join(" ")}
                >
                  <span
                    className={[
                      "flex h-9 w-9 shrink-0 items-center justify-center rounded-full",
                      isActive ? "bg-teal-600 text-white" : "bg-gray-200 text-gray-700",
                    ].join(" ")}
                  >
                    <Icon className="h-5 w-5" aria-hidden />
                  </span>
                  {label}
                </button>
              );
            })}
          </nav>

          {sidebarExtra && <div className="mt-4 border-t border-gray-200 pt-4">{sidebarExtra}</div>}
        </aside>

        <main className="min-w-0 flex-1 px-4 py-4 md:px-6">
          {/* Mobile: tiêu đề + chip */}
          <div className="mb-4 lg:hidden">
            <h1 className="mb-3 text-2xl font-bold text-gray-900">{title}</h1>
            <div className="-mx-4 flex gap-2 overflow-x-auto px-4 [scrollbar-width:none]">
              {items.map(({ key, label }) => (
                <button
                  key={key}
                  type="button"
                  aria-pressed={key === active}
                  onClick={() => onSelect(key)}
                  className={[
                    "shrink-0 whitespace-nowrap rounded-full px-4 py-2 text-sm font-semibold",
                    "focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500",
                    key === active ? "bg-teal-600 text-white" : "bg-white text-gray-700 shadow-sm",
                  ].join(" ")}
                >
                  {label}
                </button>
              ))}
            </div>
          </div>

          {children}
        </main>
      </div>
    </div>
  );
}

/** Tiêu đề khối nội dung + link phụ bên phải */
export function BlockHeader({ title, action }: { title: string; action?: ReactNode }) {
  return (
    <div className="mb-3 flex items-baseline justify-between gap-4">
      <h2 className="text-lg font-bold text-gray-900">{title}</h2>
      {action}
    </div>
  );
}