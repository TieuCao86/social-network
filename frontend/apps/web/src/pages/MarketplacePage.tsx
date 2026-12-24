import { useState } from "react";
import {
  Car,
  LayoutGrid,
  MapPin,
  Plus,
  Search,
  SearchX,
  Shirt,
  Smartphone,
  Sofa,
} from "lucide-react";

import {
  SectionLayout,
  type SideItem,
} from "../components/layout/SectionLayout";
import { Thumb } from "../components/ui/Thumb";
import { EmptyState, btnPrimarySm } from "../components/ui/EmptyState";
import { PRODUCTS, formatVnd, type ProductCategory } from "../data/mock";
import { toast } from "../components/ui/toast";

type Section = "all" | ProductCategory;

const ITEMS: SideItem<Section>[] = [
  { key: "all", label: "Duyệt tất cả", icon: LayoutGrid },
  { key: "vehicles", label: "Xe cộ", icon: Car },
  { key: "electronics", label: "Thiết bị điện tử", icon: Smartphone },
  { key: "fashion", label: "Thời trang", icon: Shirt },
  { key: "home", label: "Đồ gia dụng", icon: Sofa },
];

const soon = () => toast.soon("Đăng bán");

export function MarketplacePage() {
  const [section, setSection] = useState<Section>("all");
  const [query, setQuery] = useState("");

  const q = query.trim().toLowerCase();
  const products = PRODUCTS.filter(
    (p) =>
      (section === "all" || p.category === section) &&
      (!q || p.title.toLowerCase().includes(q)),
  );
  const heading = ITEMS.find((i) => i.key === section)!.label;

  return (
    <SectionLayout
      title="Chợ"
      items={ITEMS}
      active={section}
      onSelect={setSection}
      sidebarExtra={
        <button
          type="button"
          onClick={soon}
          className={`${btnPrimarySm} flex w-full items-center justify-center gap-2`}
        >
          <Plus className="h-4 w-4" aria-hidden />
          Tạo bài niêm yết
        </button>
      }
    >
      <div className="mx-auto max-w-6xl">
        <div className="mb-4 flex flex-wrap items-center gap-3">
          <h2 className="mr-auto text-lg font-bold text-gray-900">
            {section === "all" ? "Gợi ý hôm nay" : heading}
          </h2>
          <label className="relative w-full sm:w-72">
            <span className="sr-only">Tìm trên Chợ</span>
            <Search
              className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-gray-500"
              aria-hidden
            />
            <input
              type="search"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Tìm trên Chợ"
              className="w-full rounded-full bg-white py-2 pl-9 pr-3 text-[15px] shadow-sm placeholder:text-gray-500 focus:outline-none focus:ring-2 focus:ring-teal-500"
            />
          </label>
        </div>

        {products.length === 0 ? (
          <EmptyState
            icon={SearchX}
            title={
              q
                ? `Không có món nào khớp “${query.trim()}”`
                : "Chưa có món nào trong mục này"
            }
            text={
              q
                ? "Thử từ khoá ngắn hơn hoặc chọn mục Duyệt tất cả."
                : "Hàng mới đăng bán sẽ hiện ở đây."
            }
          />
        ) : (
          <ul className="grid grid-cols-2 gap-3 md:grid-cols-3 xl:grid-cols-4">
            {products.map((p) => (
              <li key={p.id}>
                <article>
                  <Thumb
                    alt={p.title}
                    tone={p.tone}
                    icon={p.icon}
                    src={p.image}
                    ratio="aspect-square"
                    className="rounded-lg"
                  />
                  <p className="mt-2 text-[17px] font-bold text-gray-900">
                    {formatVnd(p.price)}
                  </p>
                  <p className="line-clamp-2 text-[15px] leading-snug text-gray-800">
                    {p.title}
                  </p>
                  <p className="mt-0.5 flex items-center gap-1 text-sm text-gray-500">
                    <MapPin className="h-3.5 w-3.5 shrink-0" aria-hidden />
                    <span className="truncate">{p.location}</span>
                  </p>
                </article>
              </li>
            ))}
          </ul>
        )}
      </div>
    </SectionLayout>
  );
}
