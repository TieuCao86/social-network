import { Bookmark, BookmarkCheck } from "lucide-react";
import { getErrorMessage, type PostResponse } from "@social/shared";

import { library } from "../../api/client";
import { toast } from "../ui/toast";

/** Mục "Lưu bài viết / Bỏ lưu" trong menu ba chấm của PostCard */
export function SavePostMenuItem({ post, onDone }: { post: PostResponse; onDone: () => void }) {
  const toggle = library.useToggleSave();
  const saved = !!post.savedByMe;

  const onClick = () => {
    onDone();
    toggle.mutate(
      { postId: post.postId, saved },
      {
        onSuccess: () => toast.success(saved ? "Đã bỏ lưu bài viết" : "Đã lưu bài viết"),
        onError: (e) => toast.error(getErrorMessage(e)),
      },
    );
  };

  return (
    <button type="button" onClick={onClick} className="w-full flex items-center gap-3 px-3 py-2 rounded-lg hover:bg-gray-100">
      {saved ? <BookmarkCheck className="w-4 h-4 text-teal-600" /> : <Bookmark className="w-4 h-4" />}
      {saved ? "Bỏ lưu bài viết" : "Lưu bài viết"}
    </button>
  );
}
