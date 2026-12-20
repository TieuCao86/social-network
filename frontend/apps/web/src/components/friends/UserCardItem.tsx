import type { ReactNode } from "react";
import { Link } from "react-router-dom";
import type { UserCard } from "@social/shared";

import { Avatar } from "../ui/Avatar";

export const btnPrimary =
  "w-full rounded-md bg-teal-600 py-2 text-sm font-semibold text-white hover:bg-teal-700 transition disabled:opacity-50";
export const btnSecondary =
  "w-full rounded-md bg-gray-200 py-2 text-sm font-semibold text-gray-800 hover:bg-gray-300 transition disabled:opacity-50";

type Props = { user: UserCard; children?: ReactNode };

/** Thẻ người dùng kiểu trang Bạn bè của Facebook */
export function UserCardItem({ user, children }: Props) {
  const name = user.fullName || user.username;
  const to = `/profile/${user.userId}`;

  return (
    <div className="flex flex-col overflow-hidden rounded-lg bg-white shadow-[0_1px_2px_rgba(0,0,0,0.2)]">
      <Link to={to} className="flex justify-center bg-gray-50 py-5 transition hover:bg-gray-100">
        <Avatar path={user.avatarUrl} name={name} size={112} />
      </Link>

      <div className="flex flex-1 flex-col gap-2 p-3">
        <div className="min-h-[40px]">
          <Link to={to} className="line-clamp-1 text-[15px] font-semibold text-gray-900 hover:underline">
            {name}
          </Link>
          <p className="text-xs text-gray-500">
            {user.mutualFriendCount > 0 ? `${user.mutualFriendCount} bạn chung` : "\u00A0"}
          </p>
        </div>

        <div className="mt-auto flex flex-col gap-1.5">{children}</div>
      </div>
    </div>
  );
}