import { ChevronDown } from "lucide-react";

export type ProfileSection = "all" | "friends";

type Item = { key: ProfileSection | null; label: string };

/** key = null: chưa làm, hiện cho đủ bố cục nhưng không bấm được */
const ITEMS: Item[] = [
  { key: "all", label: "Tất cả" },
  { key: null, label: "Giới thiệu" },
  { key: "friends", label: "Bạn bè" },
  { key: null, label: "Ảnh" },
  { key: null, label: "Reels" },
];

type Props = {
  active: ProfileSection;
  onChange: (section: ProfileSection) => void;
};

/** Thanh điều hướng dưới header trang cá nhân */
export function ProfileSubNav({ active, onChange }: Props) {
  return (
    <nav
      aria-label="Mục trên trang cá nhân"
      className="-mb-px flex gap-1 overflow-x-auto border-t border-gray-200 text-[15px] [scrollbar-width:none]"
    >
      {ITEMS.map(({ key, label }) => {
        const isActive = key === active;
        return (
          <button
            key={label}
            type="button"
            disabled={key === null}
            aria-current={isActive ? "page" : undefined}
            onClick={() => key && onChange(key)}
            className={[
              "relative shrink-0 whitespace-nowrap px-4 py-4 font-semibold transition-colors",
              "focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500 focus-visible:ring-inset rounded-md",
              isActive
                ? "text-teal-700 after:absolute after:inset-x-0 after:bottom-0 after:h-[3px] after:rounded-t after:bg-teal-600"
                : "text-gray-600 hover:bg-gray-100 disabled:cursor-default disabled:hover:bg-transparent",
            ].join(" ")}
          >
            {label}
          </button>
        );
      })}

      <button
        type="button"
        disabled
        className="flex shrink-0 items-center gap-1 whitespace-nowrap rounded-md px-4 py-4 font-semibold text-gray-600"
      >
        Xem thêm
        <ChevronDown className="h-4 w-4" aria-hidden />
      </button>
    </nav>
  );
}