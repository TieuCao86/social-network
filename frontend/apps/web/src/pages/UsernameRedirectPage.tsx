import { Link, Navigate, useParams } from "react-router-dom";

import { account } from "../api/client";

/** /u/:username (bấm vào @username) → trang cá nhân */
export function UsernameRedirectPage() {
  const { username } = useParams<{ username: string }>();
  const { data, isError } = account.useUserIdByUsername(username);

  if (data?.userId) return <Navigate to={`/profile/${data.userId}`} replace />;
  return (
    <div className="flex min-h-screen flex-col items-center justify-center gap-2 bg-[#f0f2f5] p-6 text-center">
      <p className="text-gray-700">{isError ? `Không tìm thấy người dùng @${username}.` : "Đang mở trang cá nhân..."}</p>
      {isError && <Link to="/home" className="text-sm font-semibold text-teal-700 hover:underline">Về trang chủ</Link>}
    </div>
  );
}

export default UsernameRedirectPage;
