import { useState } from "react";
import { ChevronDown, Trash2 } from "lucide-react";
import {
  formatRelativeTime,
  getErrorMessage,
  type CommentResponse,
  type PendingComment,
} from "@social/shared";

import { auth, comment as commentHooks } from "../../api/client";
import { Avatar } from "../ui/Avatar";
import { ReplyList } from "./ReplyList";
import { toast } from "../ui/toast";
import { RichText } from "../text/RichText";
import { MentionInput } from "../text/MentionInput";

interface CommentItemProps {
  comment: CommentResponse;
  postId: string;
}

export function CommentItem({ comment, postId }: CommentItemProps) {
  const [isRepliesOpen, setIsRepliesOpen] = useState(false);
  const [isReplying, setIsReplying] = useState(false);
  const [replyContent, setReplyContent] = useState("");

  const { data: me } = auth.useMe();
  const createComment = commentHooks.useCreateComment();
  const deleteComment = commentHooks.useDeleteComment();

  const authorName = comment.author.fullName || comment.author.username;
  const pending = (comment as PendingComment).pending === true;
  const isMine = me?.userId === comment.author.userId;
  const isReply = !!comment.parentId;

  // Chỉ 2 cấp: trả lời 1 phản hồi = trả lời comment gốc của nó
  const rootId = comment.parentId ?? comment.commentId;

  const openReply = () => {
    setIsReplying((prev) => {
      if (!prev && isReply) setReplyContent(`@${comment.author.username} `);
      return !prev;
    });
  };

  const handleReplySubmit = () => {
    const value = replyContent.trim();
    if (!value) return;

    createComment.mutate(
      { postId, payload: { content: value, parentId: rootId, mediaList: [] } },
      { onError: (e) => toast.error(getErrorMessage(e)) },
    );

    // Cập nhật lạc quan → đóng ô nhập ngay, không chờ server
    setReplyContent("");
    setIsReplying(false);
    if (!isReply) setIsRepliesOpen(true);
  };

  const handleDelete = () => {
    if (!window.confirm("Xóa bình luận này?")) return;
    deleteComment.mutate(
      { commentId: comment.commentId, postId, parentId: comment.parentId },
      { onError: (e) => toast.error(getErrorMessage(e)) },
    );
  };

  return (
    <div className={pending ? "opacity-60" : ""}>
      <div className="flex gap-3">
        <div className="shrink-0">
          <Avatar
            path={
              comment.author.avatarFileId
                ? `/api/files/${comment.author.avatarFileId}`
                : null
            }
            name={authorName}
            size={isReply ? 32 : 40}
          />
        </div>

        <div className="min-w-0 flex-1">
          <div className="inline-block max-w-full bg-gray-100 rounded-2xl px-3 py-2">
            <p className="font-semibold text-gray-900 text-[13px]">
              {authorName}
            </p>
            {comment.content && (
              <p className="text-gray-900 text-[15px] whitespace-pre-wrap break-words leading-snug">
                <RichText text={comment.content} />
              </p>
            )}
          </div>

          <div className="flex items-center gap-3 mt-1 ml-3 text-xs text-gray-500">
            <span>
              {pending ? "Đang gửi…" : formatRelativeTime(comment.createdAt)}
            </span>

            {!pending && (
              <button
                type="button"
                onClick={openReply}
                className="font-semibold hover:underline"
              >
                {isReplying ? "Hủy" : "Trả lời"}
              </button>
            )}

            {!pending && isMine && (
              <button
                type="button"
                onClick={handleDelete}
                disabled={deleteComment.isPending}
                className="flex items-center gap-1 font-semibold hover:text-red-600"
              >
                <Trash2 className="w-3 h-3" /> Xóa
              </button>
            )}
          </div>

          {isReplying && (
            <div className="flex gap-2 mt-2">
              <MentionInput
                value={replyContent}
                onValueChange={setReplyContent}
                onKeyDown={(e) => {
                  if (e.key === "Enter") handleReplySubmit();
                  if (e.key === "Escape") {
                    setIsReplying(false);
                    setReplyContent("");
                  }
                }}
                placeholder={`Trả lời ${authorName}...`}
                maxLength={5000}
                autoFocus
                className="w-full rounded-full border border-gray-300 bg-gray-50 px-4 py-2 text-sm outline-none focus:border-teal-500 focus:bg-white transition-colors"
              />
              <button
                type="button"
                onClick={handleReplySubmit}
                disabled={!replyContent.trim()}
                className="rounded-full bg-teal-600 px-4 py-2 text-sm font-medium text-white hover:bg-teal-700 disabled:cursor-not-allowed disabled:opacity-50 transition-colors"
              >
                Gửi
              </button>
            </div>
          )}

          {!isReply && comment.replyCount > 0 && (
            <button
              type="button"
              onClick={() => setIsRepliesOpen((prev) => !prev)}
              className="flex items-center gap-1.5 mt-1 ml-1 px-2 py-1 text-[13px] font-semibold text-gray-600 hover:bg-teal-50 hover:text-teal-700 rounded-full transition-colors"
            >
              <ChevronDown
                className={`w-4 h-4 transition-transform ${isRepliesOpen ? "rotate-180" : ""}`}
              />
              {isRepliesOpen
                ? "Ẩn phản hồi"
                : `Xem ${comment.replyCount} phản hồi`}
            </button>
          )}
        </div>
      </div>

      {!isReply && isRepliesOpen && (
        <div className="ml-12 mt-2 space-y-3">
          <ReplyList commentId={comment.commentId} postId={postId} />
        </div>
      )}
    </div>
  );
}
