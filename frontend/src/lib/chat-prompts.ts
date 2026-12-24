export interface QuickPrompt {
  /** A practice area id from lib/site. */
  area: "real_estate" | "corporate" | "labor" | "family";
  title: string;
  prompt: string;
}

export const CHAT_TOPICS = [
  { id: "all", label: "Tất cả lĩnh vực" },
  { id: "real_estate", label: "Đất đai" },
  { id: "corporate", label: "Doanh nghiệp" },
  { id: "labor", label: "Lao động" },
  { id: "family", label: "Hôn nhân và gia đình" },
] as const;

export type ChatTopic = (typeof CHAT_TOPICS)[number]["id"];

export const QUICK_PROMPTS: QuickPrompt[] = [
  { area: "real_estate", title: "Mua nhà đất chưa có sổ", prompt: "Mua bán nhà đất chưa có sổ đỏ có được không và có rủi ro gì?" },
  { area: "real_estate", title: "Thủ tục sang tên", prompt: "Điều kiện và thủ tục chuyển nhượng, sang tên quyền sử dụng đất gồm những gì?" },
  { area: "real_estate", title: "Tranh chấp ranh giới", prompt: "Hàng xóm lấn ranh giới đất thì phải giải quyết tranh chấp như thế nào?" },
  { area: "corporate", title: "Thành lập công ty", prompt: "Hồ sơ đăng ký thành lập công ty TNHH hai thành viên trở lên gồm những gì?" },
  { area: "corporate", title: "Chậm góp vốn điều lệ", prompt: "Thành viên công ty TNHH không góp đủ vốn đúng hạn thì xử lý thế nào?" },
  { area: "corporate", title: "Đổi người đại diện", prompt: "Công ty muốn thay đổi người đại diện theo pháp luật thì cần làm gì?" },
  { area: "labor", title: "Sa thải trái luật", prompt: "Công ty sa thải người lao động trong trường hợp nào thì đúng luật?" },
  { area: "labor", title: "Thời hạn báo trước", prompt: "Người lao động muốn nghỉ việc phải báo trước bao nhiêu ngày?" },
  { area: "labor", title: "Trợ cấp thôi việc", prompt: "Khi nào người lao động được hưởng trợ cấp thôi việc và mức hưởng là bao nhiêu?" },
  { area: "family", title: "Ly hôn đơn phương", prompt: "Khi nào Tòa án giải quyết cho ly hôn theo yêu cầu của một bên?" },
  { area: "family", title: "Nuôi con dưới 36 tháng", prompt: "Khi ly hôn, con dưới 36 tháng tuổi được giao cho ai trực tiếp nuôi?" },
];

export const CHAT_DISCLAIMER =
  "Thông tin do Trợ lý AI cung cấp mang tính chất tham khảo, định hướng sơ bộ. Để có văn bản ý kiến pháp lý chính thức " +
  "có giá trị ràng buộc, Quý khách vui lòng đặt lịch làm việc trực tiếp với Luật sư của Công ty Luật Hợp danh Nghiệp Hưng.";
