import { getErrorMessage } from "@social/shared";

import { relationship } from "../../api/client";
import { Avatar } from "../ui/Avatar";
import { toast } from "../ui/toast";

export function BlockedList() {
  const q = relationship.useRelationList("blocked");
  const unblock = relationship.useUnblock();
  const users = q.data?.pages.flatMap((p) => p.content) ?? [];

  return (
    <section className="rounded-xl bg-white p-6 shadow">
      <h2 className="mb-1 text-lg font-semibold">Danh sách chặn</h2>
      <p className="mb-4 text-sm text-gray-500">
        Người bị chặn không xem được bài viết của bạn, không gửi lời mời kết bạn hay theo dõi bạn được.
        Bỏ chặn không tự kết bạn lại.
      </p>

      {q.isLoading ? (
        <p className="text-sm text-gray-500">Đang tải…</p>
      ) : users.length === 0 ? (
        <p className="text-sm text-gray-500">Bạn chưa chặn ai.</p>
      ) : (
        <ul className="divide-y">
          {users.map((u) => {
            const name = u.fullName || u.username;
            return (
              <li key={u.userId} className="flex items-center gap-3 py-2.5">
                <Avatar path={u.avatarUrl} name={name} size={40} />
                <div className="min-w-0 flex-1">
                  <p className="truncate font-medium">{name}</p>
                  {u.since && (
                    <p className="text-xs text-gray-500">
                      Đã chặn {new Date(u.since).toLocaleDateString("vi-VN")}
                    </p>
                  )}
                </div>
                <button
                  disabled={unblock.isPending && unblock.variables === u.userId}
                  onClick={() => {
                    if (confirm(`Bỏ chặn ${name}?`)) {
                      unblock.mutate(u.userId, { onError: (e: unknown) => toast.error(getErrorMessage(e)) });
                    }
                  }}
                  className="rounded-md bg-gray-200 px-3 py-1.5 text-sm font-semibold hover:bg-gray-300 disabled:opacity-50"
                >
                  Bỏ chặn
                </button>
              </li>
            );
          })}
        </ul>
      )}

      {q.hasNextPage && (
        <button
          onClick={() => q.fetchNextPage()}
          disabled={q.isFetchingNextPage}
          className="mt-3 text-sm font-semibold text-teal-700 hover:underline"
        >
          {q.isFetchingNextPage ? "Đang tải…" : "Xem thêm"}
        </button>
      )}
    </section>
  );
}