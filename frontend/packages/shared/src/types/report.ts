export type ReportTargetType = "POST" | "USER";

export type ReportReason =
  | "SPAM"
  | "HARASSMENT"
  | "HATE_SPEECH"
  | "NUDITY"
  | "VIOLENCE"
  | "FALSE_INFORMATION"
  | "SCAM"
  | "OTHER";

export type ReportCreateRequest = {
  targetType: ReportTargetType;
  targetId: string;
  reason: ReportReason;
  /** Bắt buộc khi reason = OTHER, tối đa 500 ký tự */
  details?: string;
};

/** Nhãn dùng chung cho web và mobile */
export const REPORT_REASONS: { value: ReportReason; label: string; hint: string }[] = [
  { value: "SPAM", label: "Spam", hint: "Quảng cáo, đăng lặp lại, link lạ" },
  { value: "HARASSMENT", label: "Quấy rối hoặc bắt nạt", hint: "Nhắm vào một người cụ thể" },
  { value: "HATE_SPEECH", label: "Ngôn từ thù ghét", hint: "Công kích vì dân tộc, tôn giáo, giới tính..." },
  { value: "NUDITY", label: "Ảnh khoả thân hoặc tình dục", hint: "" },
  { value: "VIOLENCE", label: "Bạo lực", hint: "Đe doạ, cổ vũ hoặc hình ảnh bạo lực" },
  { value: "FALSE_INFORMATION", label: "Thông tin sai sự thật", hint: "" },
  { value: "SCAM", label: "Lừa đảo", hint: "Mạo danh, lừa tiền, đòi thông tin cá nhân" },
  { value: "OTHER", label: "Vấn đề khác", hint: "Mô tả ngắn để chúng tôi hiểu rõ hơn" },
];