import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { MoreHorizontal, UserRound, UserX, EyeOff } from "lucide-react";
import type { UserCard } from "@social/shared";

import { Avatar } from "../../ui/Avatar";

type Props = {
  user: UserCard;
  /** Hành động huỷ trong menu "...": chỉ có trên trang của chính mình */
  removeAction?: { label: string; kind: "unfriend" | "unfollow"; onConfirm: () => void };
};

/** Một ô trong lưới bạn bè: avatar vuông bo góc, tên, số bạn chung, menu "..." */
export function FriendGridItem({ user, removeAction }: Props) {
  const name = user.fullName || user.username;
  const to = `/profile/${user.userId}`;

  return (
    <li className="flex items-center gap-4 rounded-lg border border-gray-200 bg-white p-3">
      <Link to={to} tabIndex={-1} aria-hidden className="shrink-0 rounded-lg focus-visible:outline-none">
        <Avatar path={user.avatarUrl} name={name} size={80} shape="rounded" />
      </Link>

      <div className="min-w-0 flex-1">
        <Link
          to={to}
          className="line-clamp-2 break-words text-[17px] font-semibold leading-snug text-gray-900 hover:underline focus-visible:rounded focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500"
        >
          {name}
        </Link>
        {user.mutualFriendCount > 0 && (
          <p className="mt-0.5 text-sm text-gray-500">{user.mutualFriendCount} bạn chung</p>
        )}
      </div>

      <FriendMenu name={name} to={to} removeAction={removeAction} />
    </li>
  );
}

function FriendMenu({ name, to, removeAction }: { name: string; to: string } & Pick<Props, "removeAction">) {
  const [open, setOpen] = useState(false);
  const rootRef = useRef<HTMLDivElement>(null);
  const buttonRef = useRef<HTMLButtonElement>(null);

  // Đóng khi bấm ra ngoài hoặc nhấn Esc
  useEffect(() => {
    if (!open) return;
    const onPointer = (e: PointerEvent) => {
      if (!rootRef.current?.contains(e.target as Node)) setOpen(false);
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        setOpen(false);
        buttonRef.current?.focus();
      }
    };
    document.addEventListener("pointerdown", onPointer);
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("pointerdown", onPointer);
      document.removeEventListener("keydown", onKey);
    };
  }, [open]);

  const handleRemove = () => {
    if (!removeAction) return;
    setOpen(false);
    const question =
      removeAction.kind === "unfriend"
        ? `Huỷ kết bạn với ${name}?`
        : `Bỏ theo dõi ${name}? Bạn sẽ không thấy bài viết công khai của họ trên bảng tin nữa.`;
    if (window.confirm(question)) removeAction.onConfirm();
  };

  const itemClass =
    "flex w-full items-center gap-3 rounded-md px-3 py-2 text-left text-[15px] font-medium text-gray-800 hover:bg-gray-100 focus-visible:bg-gray-100 focus-visible:outline-none";

  return (
    <div ref={rootRef} className="relative shrink-0 self-center">
      <button
        ref={buttonRef}
        type="button"
        aria-label={`Tuỳ chọn cho ${name}`}
        aria-haspopup="menu"
        aria-expanded={open}
        onClick={() => setOpen((o) => !o)}
        className="flex h-9 w-9 items-center justify-center rounded-full text-gray-600 hover:bg-gray-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500"
      >
        <MoreHorizontal className="h-5 w-5" aria-hidden />
      </button>

      {open && (
        <div
          role="menu"
          className="absolute right-0 top-full z-20 mt-1 w-64 rounded-lg border border-gray-200 bg-white p-1.5 shadow-lg"
        >
          <Link role="menuitem" to={to} className={itemClass} onClick={() => setOpen(false)}>
            <UserRound className="h-5 w-5 text-gray-600" aria-hidden />
            Xem trang cá nhân
          </Link>

          {removeAction && (
            <>
              <div className="my-1 h-px bg-gray-200" role="separator" />
              <button role="menuitem" type="button" className={itemClass} onClick={handleRemove}>
                {removeAction.kind === "unfriend" ? (
                  <UserX className="h-5 w-5 text-gray-600" aria-hidden />
                ) : (
                  <EyeOff className="h-5 w-5 text-gray-600" aria-hidden />
                )}
                {removeAction.label}
              </button>
            </>
          )}
        </div>
      )}
    </div>
  );
}