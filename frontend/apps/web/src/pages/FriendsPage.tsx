import { useState, type Dispatch, type ReactNode, type SetStateAction } from "react";
import { Link, useParams } from "react-router-dom";
import { Eye, Send, Sparkles, UserCheck, UserPlus, Users, type LucideIcon } from "lucide-react";
import {
  getErrorMessage,
  useInfiniteScroll,
  type RelationList,
  type UserCard,
} from "@social/shared";

import { relationship } from "../api/client";
import { Navbar } from "../components/ui/Navbar";
import { UserCardItem, btnPrimary, btnSecondary } from "../components/friends/UserCardItem";
import { toast } from "../components/ui/toast";

type Tab = "all" | "requests" | "sent" | "suggestions" | "followers" | "following";
type Acts = ReturnType<typeof relationship.useRelationshipActions>;

const TABS: { key: Tab; label: string; icon: LucideIcon }[] = [
  { key: "all", label: "Tất cả bạn bè", icon: Users },
  { key: "requests", label: "Lời mời kết bạn", icon: UserPlus },
  { key: "sent", label: "Lời mời đã gửi", icon: Send },
  { key: "suggestions", label: "Gợi ý", icon: Sparkles },
  { key: "followers", label: "Người theo dõi", icon: UserCheck },
  { key: "following", label: "Đang theo dõi", icon: Eye },
];

const LIST_OF: Record<Exclude<Tab, "suggestions">, RelationList> = {
  all: "friends",
  requests: "received",
  sent: "sent",
  followers: "followers",
  following: "following",
};

const EMPTY: Record<Tab, string> = {
  all: "Bạn chưa có người bạn nào.",
  requests: "Không có lời mời kết bạn nào.",
  sent: "Bạn chưa gửi lời mời nào.",
  suggestions: "Chưa có gợi ý. Hãy kết bạn thêm để nhận gợi ý từ bạn chung.",
  followers: "Chưa có ai theo dõi bạn.",
  following: "Bạn chưa theo dõi ai.",
};

const GRID = "grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4 xl:grid-cols-5";
const onError = { onError: (e: unknown) => toast.error(getErrorMessage(e)) };
const isTab = (v?: string): v is Tab => TABS.some((t) => t.key === v);
const hrefOf = (t: Tab) => (t === "all" ? "/friends" : `/friends/${t}`);

export function FriendsPage() {
  const [activeTab, setActiveTab] = useState("friends");
  const { tab } = useParams<{ tab?: string }>();
  const current: Tab = isTab(tab) ? tab : "all";
  const actions = relationship.useRelationshipActions();
  const title = TABS.find((t) => t.key === current)?.label;

  return (
    <div className="min-h-screen bg-[#f0f2f5]">
      <Navbar activeTab={activeTab} setActiveTab={setActiveTab} />

      <div className="flex">
        {/* Cột trái */}
        <aside className="sticky top-[57px] hidden min-h-[calc(100vh-57px)] w-[300px] shrink-0 self-start bg-white p-3 shadow-sm md:block">
          <h1 className="mb-3 px-2 text-2xl font-bold">Bạn bè</h1>
          <nav className="space-y-1">
            {TABS.map(({ key, label, icon: Icon }) => {
              const on = current === key;
              return (
                <Link
                  key={key}
                  to={hrefOf(key)}
                  className={`flex items-center gap-3 rounded-lg px-2 py-2 text-[15px] font-medium transition ${
                    on ? "bg-gray-100" : "hover:bg-gray-100"
                  }`}
                >
                  <span
                    className={`flex h-9 w-9 items-center justify-center rounded-full ${
                      on ? "bg-teal-600 text-white" : "bg-gray-200 text-gray-800"
                    }`}
                  >
                    <Icon className="h-5 w-5" />
                  </span>
                  {label}
                </Link>
              );
            })}
          </nav>
        </aside>

        {/* Nội dung */}
        <main className="flex-1 p-4 md:p-8">
          {/* Thanh tab ngang cho màn hình nhỏ */}
          <div className="mb-3 flex gap-2 overflow-x-auto pb-1 md:hidden">
            {TABS.map(({ key, label }) => (
              <Link
                key={key}
                to={hrefOf(key)}
                className={`shrink-0 rounded-full px-3 py-1.5 text-sm font-semibold ${
                  current === key ? "bg-teal-100 text-teal-700" : "bg-white text-gray-700"
                }`}
              >
                {label}
              </Link>
            ))}
          </div>

          <h2 className="mb-4 text-xl font-bold">{title}</h2>

          {current === "suggestions" ? (
            <SuggestionGrid actions={actions} />
          ) : (
            <RelationGrid
              key={current}
              kind={LIST_OF[current]}
              emptyText={EMPTY[current]}
              render={(u) => <TabActions tab={current} user={u} a={actions} />}
            />
          )}
        </main>
      </div>
    </div>
  );
}

// ============================================================
// Danh sách có phân trang (bạn bè, lời mời, follower...)
// ============================================================

function RelationGrid({
  kind,
  emptyText,
  render,
}: {
  kind: RelationList;
  emptyText: string;
  render: (u: UserCard) => ReactNode;
}) {
  const q = relationship.useRelationList(kind);
  const loadMoreRef = useInfiniteScroll({
    fetchNextPage: q.fetchNextPage,
    hasNextPage: !!q.hasNextPage,
    isFetchingNextPage: q.isFetchingNextPage,
  });

  const users = q.data?.pages.flatMap((p) => p.content) ?? [];

  if (q.isLoading) return <GridSkeleton />;
  if (q.isError) return <p className="text-gray-500">{getErrorMessage(q.error)}</p>;
  if (users.length === 0) return <p className="py-10 text-center text-gray-500">{emptyText}</p>;

  return (
    <>
      <div className={GRID}>
        {users.map((u) => (
          <UserCardItem key={u.userId} user={u}>
            {render(u)}
          </UserCardItem>
        ))}
      </div>
      <div ref={loadMoreRef} />
      {q.isFetchingNextPage && <p className="py-4 text-center text-sm text-gray-500">Đang tải thêm…</p>}
    </>
  );
}

function TabActions({ tab, user, a }: { tab: Tab; user: UserCard; a: Acts }) {
  const id = user.userId;
  const name = user.fullName || user.username;
  const busy = (m: { isPending: boolean; variables?: unknown }) => m.isPending && m.variables === id;

  switch (tab) {
    case "all":
      return (
        <button
          className={btnSecondary}
          disabled={busy(a.unfriend)}
          onClick={() => {
            if (confirm(`Hủy kết bạn với ${name}?`)) a.unfriend.mutate(id, onError);
          }}
        >
          Hủy kết bạn
        </button>
      );
    case "requests":
      return (
        <>
          <button className={btnPrimary} disabled={busy(a.accept) || busy(a.reject)} onClick={() => a.accept.mutate(id, onError)}>
            Xác nhận
          </button>
          <button className={btnSecondary} disabled={busy(a.accept) || busy(a.reject)} onClick={() => a.reject.mutate(id, onError)}>
            Xóa
          </button>
        </>
      );
    case "sent":
      return (
        <button className={btnSecondary} disabled={busy(a.cancel)} onClick={() => a.cancel.mutate(id, onError)}>
          Hủy lời mời
        </button>
      );
    case "following":
      return (
        <button className={btnSecondary} disabled={busy(a.unfollow)} onClick={() => a.unfollow.mutate(id, onError)}>
          Bỏ theo dõi
        </button>
      );
    case "followers":
      return (
        <Link to={`/profile/${id}`} className={`${btnSecondary} text-center`}>
          Xem trang cá nhân
        </Link>
      );
    default:
      return null;
  }
}

// ============================================================
// Gợi ý (bạn của bạn)
// ============================================================

const mark = (set: Dispatch<SetStateAction<Set<string>>>, id: string, on: boolean) =>
  set((prev) => {
    const next = new Set(prev);
    if (on) next.add(id);
    else next.delete(id);
    return next;
  });

function SuggestionGrid({ actions: a }: { actions: Acts }) {
  const { data = [], isLoading } = relationship.useSuggestions(30);
  const [sent, setSent] = useState<Set<string>>(new Set());
  const [hidden, setHidden] = useState<Set<string>>(new Set());

  const users = data.filter((u) => !hidden.has(u.userId));

  if (isLoading) return <GridSkeleton />;
  if (users.length === 0) return <p className="py-10 text-center text-gray-500">{EMPTY.suggestions}</p>;

  return (
    <div className={GRID}>
      {users.map((u) => {
        const id = u.userId;
        return (
          <UserCardItem key={id} user={u}>
            {sent.has(id) ? (
              <>
                <button className={btnSecondary} disabled>
                  Đã gửi lời mời
                </button>
                <button
                  className={btnSecondary}
                  disabled={a.cancel.isPending && a.cancel.variables === id}
                  onClick={() => a.cancel.mutate(id, { ...onError, onSuccess: () => mark(setSent, id, false) })}
                >
                  Hủy
                </button>
              </>
            ) : (
              <>
                <button
                  className={btnPrimary}
                  disabled={a.send.isPending && a.send.variables === id}
                  onClick={() => a.send.mutate(id, { ...onError, onSuccess: () => mark(setSent, id, true) })}
                >
                  Thêm bạn bè
                </button>
                <button className={btnSecondary} onClick={() => mark(setHidden, id, true)}>
                  Gỡ
                </button>
              </>
            )}
          </UserCardItem>
        );
      })}
    </div>
  );
}

function GridSkeleton() {
  return (
    <div className={GRID}>
      {Array.from({ length: 10 }, (_, i) => (
        <div key={i} className="h-64 animate-pulse rounded-lg bg-white" />
      ))}
    </div>
  );
}