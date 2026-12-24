import { useEffect, useId, useRef, useState } from "react";
import { Flag, X } from "lucide-react";
import { REPORT_REASONS, getErrorMessage, type ReportReason, type ReportTargetType } from "@social/shared";

import { report } from "../../api/client";
import { toast } from "../ui/toast";

type Props = {
  targetType: ReportTargetType;
  targetId: string;
  /** Tên người đăng / chủ trang, hiện trong tiêu đề */
  targetName: string;
  onClose: () => void;
};

const MAX_DETAILS = 500;

/** Hộp thoại báo cáo bài viết hoặc trang cá nhân */
export function ReportDialog({ targetType, targetId, targetName, onClose }: Props) {
  const [reason, setReason] = useState<ReportReason | null>(null);
  const [details, setDetails] = useState("");
  const create = report.useCreateReport();
  const titleId = useId();
  const dialogRef = useRef<HTMLDivElement>(null);

  // Giữ onClose mới nhất mà không chạy lại effect (cha thường truyền hàm inline)
  const onCloseRef = useRef(onClose);
  onCloseRef.current = onClose;

  // Focus vào hộp thoại khi mở, Esc để đóng
  useEffect(() => {
    dialogRef.current?.focus();
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && onCloseRef.current();
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, []);

  const needsDetails = reason === "OTHER";
  const canSubmit = !!reason && (!needsDetails || details.trim().length > 0) && !create.isPending;

  const submit = () => {
    if (!reason) return;
    create.mutate(
      { targetType, targetId, reason, details: details.trim() || undefined },
      {
        onSuccess: () => {
          toast.success("Đã gửi báo cáo. Chúng tôi sẽ xem xét sớm nhất có thể.");
          onClose();
        },
        onError: (e) => toast.error(getErrorMessage(e)),
      },
    );
  };

  const title = targetType === "POST" ? "Báo cáo bài viết" : "Báo cáo trang cá nhân";

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4" onClick={onClose}>
      <div
        ref={dialogRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        tabIndex={-1}
        onClick={(e) => e.stopPropagation()}
        className="flex max-h-[90vh] w-full max-w-md flex-col rounded-xl bg-white shadow-xl focus:outline-none"
      >
        <header className="flex items-center justify-between border-b border-gray-200 px-4 py-3">
          <h2 id={titleId} className="flex items-center gap-2 text-lg font-bold text-gray-900">
            <Flag className="h-5 w-5 text-rose-600" aria-hidden />
            {title}
          </h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="Đóng"
            className="rounded-full p-1.5 text-gray-500 hover:bg-gray-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500"
          >
            <X className="h-5 w-5" aria-hidden />
          </button>
        </header>

        <div className="overflow-y-auto px-4 py-3">
          <p className="mb-3 text-[15px] text-gray-600">
            {targetType === "POST" ? `Bài viết của ${targetName}` : targetName} có vấn đề gì? {targetName} sẽ không biết
            ai đã báo cáo.
          </p>

          <fieldset>
            <legend className="sr-only">Lý do báo cáo</legend>
            <div className="space-y-1">
              {REPORT_REASONS.map((r) => (
                <label
                  key={r.value}
                  className={[
                    "flex cursor-pointer items-start gap-3 rounded-lg px-3 py-2.5",
                    reason === r.value ? "bg-teal-50" : "hover:bg-gray-50",
                  ].join(" ")}
                >
                  <input
                    type="radio"
                    name="report-reason"
                    value={r.value}
                    checked={reason === r.value}
                    onChange={() => setReason(r.value)}
                    className="mt-1 h-4 w-4 accent-teal-600"
                  />
                  <span>
                    <span className="block text-[15px] font-semibold text-gray-900">{r.label}</span>
                    {r.hint && <span className="block text-sm text-gray-500">{r.hint}</span>}
                  </span>
                </label>
              ))}
            </div>
          </fieldset>

          {reason && (
            <label className="mt-3 block">
              <span className="text-sm font-medium text-gray-700">
                {needsDetails ? "Mô tả vấn đề" : "Thông tin thêm (không bắt buộc)"}
              </span>
              <textarea
                value={details}
                onChange={(e) => setDetails(e.target.value.slice(0, MAX_DETAILS))}
                rows={3}
                className="mt-1 w-full resize-none rounded-lg border border-gray-300 px-3 py-2 text-[15px] focus:border-teal-500 focus:outline-none focus:ring-2 focus:ring-teal-500/20"
              />
              <span className="block text-right text-xs text-gray-400">
                {details.length}/{MAX_DETAILS}
              </span>
            </label>
          )}
        </div>

        <footer className="flex justify-end gap-2 border-t border-gray-200 px-4 py-3">
          <button
            type="button"
            onClick={onClose}
            className="rounded-md px-4 py-2 text-sm font-semibold text-gray-700 hover:bg-gray-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500"
          >
            Huỷ
          </button>
          <button
            type="button"
            onClick={submit}
            disabled={!canSubmit}
            className="rounded-md bg-rose-600 px-4 py-2 text-sm font-semibold text-white hover:bg-rose-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-rose-500 focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {create.isPending ? "Đang gửi..." : "Gửi báo cáo"}
          </button>
        </footer>
      </div>
    </div>
  );
}