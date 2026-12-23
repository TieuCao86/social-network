import { useMemo, useState, type KeyboardEvent, type ReactNode } from "react";
import { Link } from "react-router-dom";
import {
  Briefcase,
  Cake,
  Eye,
  GraduationCap,
  Home,
  MapPin,
  MoreHorizontal,
  Search,
  SearchX,
  Users,
  type LucideIcon,
} from "lucide-react";
import { useInfiniteScroll, type RelationList, type UserCard } from "@social/shared";

import { relationship } from "../../../api/client";
import { FriendGridItem } from "./FriendGridItem";

// ============================================================
// Bộ lọc
// ============================================================

type FilterKey = "all" | "birthday" | "work" | "school" | "city" | "hometown" | "following";

type Filter = {
  key: FilterKey;
  label: string;
  /** Danh sách lấy từ API; null = API chưa có dữ liệu cho bộ lọc này */
  list: Extract<RelationList, "friends" | "following"> | null;
  empty: { icon: LucideIcon; title: string; text: string };
};

const FILTERS: Filter[] = [
  {
    key: "all",
    label: "Tất cả bạn bè",
    list: "friends",
    empty: { icon: Users, title: "Chưa có bạn bè", text: "Kết bạn để thấy bài viết của họ trên bảng tin." },
  },
  {
    key: "birthday",
    label: "Sinh nhật",
    list: null,
    empty: { icon: Cake, title: "Chưa có sinh nhật nào", text: "Sinh nhật của bạn bè sẽ hiện ở đây khi họ thêm ngày sinh." },
  },
  {
    key: "work",
    label: "Công việc",
    list: null,
    empty: { icon: Briefcase, title: "Chưa ai thêm nơi làm việc", text: "Bạn bè có cùng nơi làm việc sẽ được gom lại ở đây." },
  },
  {
    key: "school",
    label: "Trường trung học",
    list: null,
    empty: { icon: GraduationCap, title: "Chưa ai thêm trường trung học", text: "Bạn học cũ sẽ được gom lại ở đây khi họ thêm trường." },
  },
  {
    key: "city",
    label: "Tỉnh/Thành phố hiện tại",
    list: null,
    empty: { icon: MapPin, title: "Chưa ai thêm nơi đang sống", text: "Bạn bè sống cùng tỉnh/thành phố sẽ hiện ở đây." },
  },
  {
    key: "hometown",
    label: "Quê quán",
    list: null,
    empty: { icon: Home, title: "Chưa ai thêm quê quán", text: "Bạn bè cùng quê sẽ hiện ở đây khi họ thêm quê quán." },
  },
  {
    key: "following",
    label: "Đang theo dõi",
    list: "following",
    empty: { icon: Eye, title: "Chưa theo dõi ai", text: "Theo dõi để xem bài viết công khai của một người mà không cần kết bạn." },
  },
];

// ============================================================
// Section
// ============================================================

type Props = {
  /** Trang của chính mình? API danh sách hiện chỉ trả bạn bè của người đang đăng nhập */
  self: boolean;
  name: string;
};

export function ProfileFriendsSection({ self, name }: Props) {
  const [filter, setFilter] = useState<FilterKey>("all");
  const [query, setQuery] = useState("");
  const current = FILTERS.find((f) => f.key === filter)!;

  /** Mũi tên trái/phải chuyển bộ lọc, như tablist chuẩn */
  const onTabKey = (e: KeyboardEvent<HTMLDivElement>) => {
    if (e.key !== "ArrowRight" && e.key !== "ArrowLeft") return;
    const i = FILTERS.findIndex((f) => f.key === filter);
    const next = FILTERS[(i + (e.key === "ArrowRight" ? 1 : -1) + FILTERS.length) % FILTERS.length];
    setFilter(next.key);
    e.currentTarget.querySelector<HTMLButtonElement>(`[data-key="${next.key}"]`)?.focus();
    e.preventDefault();
  };

  return (
    <section aria-labelledby="profile-friends-title" className="rounded-lg bg-white p-4 shadow-sm">
      {/* ===== Toolbar ===== */}
      <div className="flex flex-wrap items-center gap-x-2 gap-y-3">
        <h2 id="profile-friends-title" className="order-1 mr-auto text-xl font-bold text-gray-900">
          Bạn bè
        </h2>

        {self && (
          <>
            <label className="relative order-3 w-full sm:order-2 sm:w-56">
              <span className="sr-only">Tìm kiếm bạn bè</span>
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-gray-500" aria-hidden />
              <input
                type="search"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="Tìm kiếm"
                className="w-full rounded-full bg-gray-100 py-2 pl-9 pr-3 text-[15px] text-gray-900 placeholder:text-gray-500 focus:bg-white focus:outline-none focus:ring-2 focus:ring-teal-500"
              />
            </label>

            {/* Mobile: tiêu đề + "..." một hàng, ô tìm kiếm, rồi 2 link. Desktop: tất cả một hàng */}
            <div className="order-4 flex sm:order-3">
              <ToolbarLink to="/friends/requests">Lời mời kết bạn</ToolbarLink>
              <ToolbarLink to="/friends/suggestions">Tìm bạn bè</ToolbarLink>
            </div>
            <div className="order-2 sm:order-4">
              <ToolbarMore />
            </div>
          </>
        )}
      </div>

      {/* ===== Bộ lọc ===== */}
      <div
        role="tablist"
        aria-label="Lọc bạn bè"
        onKeyDown={onTabKey}
        className="mt-3 flex gap-1 overflow-x-auto border-b border-gray-200 [scrollbar-width:none]"
      >
        {FILTERS.map((f) => {
          const active = f.key === filter;
          return (
            <button
              key={f.key}
              type="button"
              role="tab"
              data-key={f.key}
              tabIndex={active ? 0 : -1}
              aria-selected={active}
              aria-controls="profile-friends-panel"
              onClick={() => setFilter(f.key)}
              className={[
                "relative shrink-0 whitespace-nowrap rounded-md px-3 py-3 text-[15px] font-semibold transition-colors",
                "focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-teal-500",
                active
                  ? "text-teal-700 after:absolute after:inset-x-0 after:bottom-0 after:h-[3px] after:rounded-t after:bg-teal-600"
                  : "text-gray-600 hover:bg-gray-100",
              ].join(" ")}
            >
              {f.label}
            </button>
          );
        })}
      </div>

      {/* ===== Danh sách ===== */}
      <div id="profile-friends-panel" role="tabpanel" className="pt-4">
        {!self ? (
          <EmptyState
            icon={Users}
            title={`Danh sách bạn bè của ${name} chưa hiển thị`}
            text="Hiện bạn chỉ xem được danh sách bạn bè của chính mình."
          />
        ) : current.list ? (
          // key: đổi bộ lọc thì dựng lại từ đầu (cuộn vô hạn)
          <FriendList key={current.list} kind={current.list} query={query} filter={current} />
        ) : (
          <EmptyState {...current.empty} />
        )}
      </div>
    </section>
  );
}

// ============================================================
// Danh sách có dữ liệu
// ============================================================

function FriendList({
  kind,
  query,
  filter,
}: {
  kind: "friends" | "following";
  query: string;
  filter: Filter;
}) {
  const { data, isLoading, isError, refetch, fetchNextPage, hasNextPage, isFetchingNextPage } =
    relationship.useRelationList(kind);
  const unfriend = relationship.useUnfriend();
  const unfollow = relationship.useUnfollow();

  const loadMoreRef = useInfiniteScroll({
    fetchNextPage,
    hasNextPage: !!hasNextPage,
    isFetchingNextPage,
  });

  const users = useMemo(() => data?.pages.flatMap((pg) => pg.content) ?? [], [data]);
  const q = normalize(query.trim());
  const shown = q ? users.filter((u) => matches(u, q)) : users;

  if (isLoading) return <FriendGridSkeleton />;

  if (isError) {
    return (
      <EmptyState
        icon={Users}
        title="Không tải được danh sách"
        text="Kiểm tra kết nối mạng rồi thử lại."
        action={
          <button
            type="button"
            onClick={() => refetch()}
            className="rounded-md bg-gray-200 px-4 py-2 text-[15px] font-semibold text-gray-800 hover:bg-gray-300 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500"
          >
            Thử lại
          </button>
        }
      />
    );
  }

  if (users.length === 0) {
    return (
      <EmptyState
        {...filter.empty}
        action={
          <Link
            to="/friends/suggestions"
            className="rounded-md bg-teal-600 px-4 py-2 text-[15px] font-semibold text-white hover:bg-teal-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500 focus-visible:ring-offset-2"
          >
            Tìm bạn bè
          </Link>
        }
      />
    );
  }

  if (shown.length === 0) {
    return (
      <EmptyState
        icon={SearchX}
        title={`Không có ai tên “${query.trim()}”`}
        text={
          hasNextPage
            ? "Mới tìm trong những người đã tải. Cuộn xuống hoặc thử tên khác."
            : "Kiểm tra lại chính tả hoặc thử tên khác."
        }
      />
    );
  }

  return (
    <>
      <ul className="grid grid-cols-1 gap-2 md:grid-cols-2">
        {shown.map((u) => (
          <FriendGridItem
            key={u.userId}
            user={u}
            removeAction={
              kind === "friends"
                ? { kind: "unfriend", label: "Huỷ kết bạn", onConfirm: () => unfriend.mutate(u.userId) }
                : { kind: "unfollow", label: "Bỏ theo dõi", onConfirm: () => unfollow.mutate(u.userId) }
            }
          />
        ))}
      </ul>

      <div ref={loadMoreRef} aria-hidden className="h-px" />
      {isFetchingNextPage && <FriendGridSkeleton count={2} />}
    </>
  );
}

// ============================================================
// Phần phụ
// ============================================================

function ToolbarLink({ to, children }: { to: string; children: ReactNode }) {
  return (
    <Link
      to={to}
      className="whitespace-nowrap rounded-md px-3 py-2 text-[15px] font-medium text-teal-700 hover:bg-gray-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500"
    >
      {children}
    </Link>
  );
}

function ToolbarMore() {
  return (
    <Link
      to="/friends"
      aria-label="Quản lý bạn bè"
      title="Quản lý bạn bè"
      className="flex h-9 w-12 items-center justify-center rounded-md bg-gray-200 text-gray-800 hover:bg-gray-300 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500"
    >
      <MoreHorizontal className="h-5 w-5" aria-hidden />
    </Link>
  );
}

function FriendGridSkeleton({ count = 6 }: { count?: number }) {
  return (
    <div role="status" aria-live="polite" className={count < 6 ? "mt-2" : undefined}>
      <span className="sr-only">Đang tải danh sách bạn bè</span>
      <ul aria-hidden className="grid grid-cols-1 gap-2 md:grid-cols-2">
        {Array.from({ length: count }, (_, i) => (
          <li key={i} className="flex items-center gap-4 rounded-lg border border-gray-200 p-3">
            <div className="h-20 w-20 shrink-0 rounded-lg bg-gray-200 motion-safe:animate-pulse" />
            <div className="flex-1 space-y-2">
              <div className="h-4 w-3/5 rounded bg-gray-200 motion-safe:animate-pulse" />
              <div className="h-3 w-2/5 rounded bg-gray-100 motion-safe:animate-pulse" />
            </div>
          </li>
        ))}
      </ul>
    </div>
  );
}

function EmptyState({
  icon: Icon,
  title,
  text,
  action,
}: {
  icon: LucideIcon;
  title: string;
  text: string;
  action?: ReactNode;
}) {
  return (
    <div className="flex flex-col items-center px-6 py-12 text-center">
      <div className="mb-3 flex h-14 w-14 items-center justify-center rounded-full bg-teal-50 text-teal-700">
        <Icon className="h-7 w-7" aria-hidden />
      </div>
      <p className="text-[17px] font-semibold text-gray-900">{title}</p>
      <p className="mt-1 max-w-sm text-[15px] text-gray-500">{text}</p>
      {action && <div className="mt-4">{action}</div>}
    </div>
  );
}

// ============================================================
// Tìm kiếm không phân biệt dấu: "trung" khớp "Trung", "Trưng", "TRUNG"
// ============================================================

function normalize(s: string) {
  return s
    .normalize("NFD")
    .replace(/\p{Diacritic}/gu, "")
    .replace(/đ/g, "d")
    .replace(/Đ/g, "D")
    .toLowerCase();
}

function matches(u: UserCard, q: string) {
  return normalize(`${u.fullName ?? ""} ${u.username}`).includes(q);
}