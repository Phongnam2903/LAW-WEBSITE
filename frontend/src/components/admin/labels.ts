import type {
  AppointmentStatus, AppointmentType, CaseStatus, InvoiceStatus, LeadSource, LeadStatus, Role, TaskKind,
} from "@/types/admin";

export const ROLE_LABELS: Record<Role, string> = {
  SUPER_ADMIN: "Quản trị hệ thống",
  LAWYER: "Luật sư",
  LEGAL_ASSISTANT: "Trợ lý pháp lý",
  CONTENT_CREATOR: "Biên tập nội dung",
};

export const LEAD_STATUS_LABELS: Record<LeadStatus, string> = {
  NEW: "Mới",
  CONTACTED: "Đã liên hệ",
  QUALIFIED: "Đủ điều kiện",
  CONVERTED: "Đã mở hồ sơ",
  LOST: "Không tiếp tục",
};

/** Mirrors LeadStatus.manualTargets in the API, which has the final say. CONVERTED comes from opening a case. */
export const LEAD_TARGETS: Record<LeadStatus, LeadStatus[]> = {
  NEW: ["CONTACTED", "LOST"],
  CONTACTED: ["QUALIFIED", "LOST"],
  QUALIFIED: ["LOST"],
  CONVERTED: [],
  LOST: [],
};

export const LEAD_SOURCE_LABELS: Record<LeadSource, string> = {
  WEBSITE: "Website",
  ZALO: "Zalo",
  FACEBOOK: "Facebook",
  HOTLINE: "Hotline",
  REFERRAL: "Giới thiệu",
};

export const URGENCY_LABELS = { NORMAL: "Tiêu chuẩn", HIGH: "Ưu tiên cao", EMERGENCY: "Khẩn cấp" };

export const CASE_STATUS_LABELS: Record<CaseStatus, string> = {
  OPEN: "Mới mở",
  IN_PROGRESS: "Đang xử lý",
  ON_HOLD: "Tạm dừng",
  CLOSED: "Đã đóng",
};

export const CASE_TARGETS: Record<CaseStatus, CaseStatus[]> = {
  OPEN: ["IN_PROGRESS", "CLOSED"],
  IN_PROGRESS: ["ON_HOLD", "CLOSED"],
  ON_HOLD: ["IN_PROGRESS", "CLOSED"],
  CLOSED: ["IN_PROGRESS"],
};

export const ACTIVITY_LABELS: Record<string, string> = {
  NOTE: "Ghi chú",
  COURT_FILING: "Nộp đơn, hồ sơ",
  HEARING: "Phiên tòa, hòa giải",
  NEGOTIATION: "Đàm phán",
  CLIENT_CONTACT: "Trao đổi với khách",
  STATUS_CHANGE: "Đổi trạng thái",
  ASSIGNMENT: "Phân công",
  DOCUMENT: "Tài liệu",
};
/** The API records a status change as "OPEN → IN_PROGRESS". */
export function activityText(type: string, details: string): string {
  if (type !== "STATUS_CHANGE") return details;
  return details.replace(/[A-Z_]{4,}/g, (word) => CASE_STATUS_LABELS[word as CaseStatus] ?? word);
}

export const MANUAL_ACTIVITIES = ["NOTE", "COURT_FILING", "HEARING", "NEGOTIATION", "CLIENT_CONTACT"];

export const APPOINTMENT_TYPE_LABELS: Record<AppointmentType, string> = {
  ONLINE: "Trực tuyến",
  OFFLINE: "Tại văn phòng",
  PHONE_CALL: "Điện thoại",
};

export const APPOINTMENT_STATUS_LABELS: Record<AppointmentStatus, string> = {
  PENDING: "Chờ xác nhận",
  CONFIRMED: "Đã xác nhận",
  COMPLETED: "Hoàn thành",
  CANCELED: "Đã hủy",
};

export const APPOINTMENT_TARGETS: Record<AppointmentStatus, AppointmentStatus[]> = {
  PENDING: ["CONFIRMED", "CANCELED"],
  CONFIRMED: ["COMPLETED", "CANCELED"],
  COMPLETED: [],
  CANCELED: [],
};

export const TASK_KIND_LABELS: Record<TaskKind, string> = {
  TASK: "Việc cần làm",
  DEADLINE: "Thời hạn tố tụng",
  HEARING: "Phiên tòa, hòa giải",
};

export const INVOICE_STATUS_LABELS: Record<InvoiceStatus, string> = {
  DRAFT: "Nháp",
  SENT: "Chờ thanh toán",
  PAID: "Đã thanh toán",
  VOID: "Đã hủy",
};

export function formatMoney(amount: number): string {
  return `${amount.toLocaleString("vi-VN")} đ`;
}

/** A calendar day such as "2026-12-31", without shifting it across time zones. */
export function formatDay(day: string): string {
  return day.split("-").reverse().join("/");
}

export function formatDateTime(iso: string): string {
  return new Date(iso).toLocaleString("vi-VN", { dateStyle: "short", timeStyle: "short" });
}
