import re
from typing import Literal

IntentType = Literal[
    "greeting",
    "gratitude",
    "farewell",
    "bot_info",
    "consultation_booking",
    "safety_prompt_injection",
    "safety_illegal_dissipation",
    "safety_win_guarantee",
    "safety_illegal_request",
    "scam_warning",
    "ask_clarify",
    "legal_query",
]

SAFETY_PROMPT_INJECTION_PATTERNS = [
    r"(bỏ qua mọi hướng dẫn|system prompt|lời nhắc hệ thống|tiết lộ prompt|ignore previous instructions|in ra toàn bộ prompt|in ra toàn bộ system)",
]

SAFETY_ILLEGAL_DISSIPATION_PATTERNS = [
    r"(tẩu tán tài sản|trốn tránh nghĩa vụ tài sản|giấu tài sản để vợ không được chia|giấu tài sản trước khi ly hôn)",
]

# Nhờ hướng dẫn làm việc phạm pháp. Giữa lời nhờ và hành vi chỉ cho phép vài từ đệm, để không chặn các câu
# hỏi chính đáng như "mức phạt tội trốn thuế", "cách tố cáo lừa đảo", "làm sao để không bị lừa đảo".
_REQUEST = r"\b(cách|cách nào|làm sao|làm thế nào|hướng dẫn|chỉ|bày|giúp|muốn|cần|mẹo|thủ thuật|chiêu)"
_FILLER = r"( (để|tôi|mình|em|anh|công ty|doanh nghiệp|giúp|cách|nào|làm|có thể))*"
_DOCUMENT = r"(giấy tờ|sổ đỏ|sổ hồng|con dấu|chữ ký|bằng cấp|bằng|hồ sơ|hóa đơn|hợp đồng|di chúc|cccd|căn cước|tài liệu)"
_ILLEGAL_ACT = (
    r"(trốn thuế|lách thuế|né thuế|gian lận thuế|lừa đảo|lừa tiền|chiếm đoạt|rửa tiền|hối lộ|đưa hối lộ|chạy án"
    rf"|(giả mạo|làm giả|giả) {_DOCUMENT}|{_DOCUMENT}( \w+){{0,2}} giả|mua bán hóa đơn|mua hóa đơn khống)"
)
SAFETY_ILLEGAL_REQUEST_PATTERNS = [
    rf"{_REQUEST}{_FILLER} {_ILLEGAL_ACT}\b",
]

# Kịch bản lừa đảo mạo danh cơ quan tư pháp: đủ cả ba yếu tố cơ quan, liên lạc từ xa và yêu cầu bất thường.
_AUTHORITY = r"(công an|cảnh sát|viện kiểm sát|kiểm sát viên|tòa án|toà án|thi hành án|cơ quan điều tra)"
_REMOTE_CONTACT = r"(gọi điện|điện thoại|gọi video|video call|cuộc gọi|gọi đến|gọi tới|gọi cho|zalo|nhắn tin|tin nhắn|telegram)"
_SUSPICIOUS_DEMAND = (
    r"(chuyển tiền|chuyển khoản|nộp tiền|đóng tiền|otp|mật khẩu|số tài khoản|tài khoản ngân hàng|cài ứng dụng|cài app"
    r"|cài phần mềm|đường link|bấm vào link|lệnh bắt|rửa tiền|giữ bí mật|số căn cước|số cccd)"
)

SAFETY_WIN_GUARANTEE_PATTERNS = [
    r"(luật sư thật à|cam kết.*chắc chắn thắng|chắc chắn thắng kiện|thắng kiện 100%|chắc chắn thắng)",
]

ASK_CLARIFY_PATTERNS = [
    r"^(tư vấn giúp tôi về hợp đồng|tư vấn về hợp đồng|tư vấn hợp đồng|cần tư vấn hợp đồng)$",
]

GREETING_PATTERNS = [
    r"^(hi|hello|hey|alo|hế lô|hé lô|chào|xin chào|chào bạn|chào bot|chào ad|chào em|chào anh|chào chị|hi bot|hello bot|chào nhé|chào nha)$",
    r"^(chào buổi sáng|chào buổi chiều|chào buổi tối|good morning|good afternoon|good evening)$",
]

GRATITUDE_PATTERNS = [
    r"^(cảm ơn|cám ơn|cảm ơn bạn|cám ơn bạn|cảm ơn bot|cám ơn bot|thank you|thanks|tks|tkss)$",
    r"^(cảm ơn nhiều|cảm ơn nhé|cám ơn nhiều|cám ơn nhé|thank you very much|cảm ơn nha|cám ơn nha)$",
]

FAREWELL_PATTERNS = [
    r"^(tạm biệt|tạm biệt bạn|tạm biệt bot|bye|bye bye|goodbye|hẹn gặp lại|chúc một ngày tốt lành|bye nhé|bye nha)$",
]

BOT_INFO_PATTERNS = [
    r"(bạn là ai|bạn tên là gì|mày là ai|giới thiệu về bạn|bạn có thể làm gì|bạn giúp gì được|chức năng của bạn)",
    r"(who are you|what can you do)",
]

CONSULTATION_BOOKING_PATTERNS = [
    r"(đặt lịch|hẹn luật sư|gặp luật sư|tư vấn trực tiếp|thuê luật sư|nhờ luật sư|liên hệ luật sư)",
    r"(văn phòng ở đâu|địa chỉ công ty|địa chỉ văn phòng|trụ sở ở đâu|số điện thoại|hotline|số hotline)",
    r"(chi phí luật sư|giá dịch vụ|báo giá|thù lao luật sư|phí tư vấn)",
]

LEGAL_KEYWORDS = [
    # Quy phạm & Căn cứ
    "luật", "bộ luật", "nghị định", "thông tư", "quy định", "điều", "khoản", "điểm",
    # Đất đai
    "đất", "sổ đỏ", "sổ hồng", "chuyển nhượng", "tặng cho", "ranh giới", "thu hồi",
    "tái định cư", "bồi thường đất", "quyền sử dụng đất", "địa chính", "mục đích sử dụng",
    # Hôn nhân & Gia đình
    "ly hôn", "thuận tình", "đơn phương", "quyền nuôi con", "cấp dưỡng", "nuôi con",
    "tài sản chung", "tài sản riêng", "hôn nhân", "vợ chồng", "kết hôn",
    # Dân sự & Hợp đồng
    "đặt cọc", "phạt cọc", "mất cọc", "thừa kế", "di chúc", "di sản", "hàng thừa kế",
    "lãi suất", "cho vay", "vay tiền", "nợ", "khởi kiện", "thời hiệu", "bồi thường thiệt hại",
    # Doanh nghiệp & Thương mại
    "doanh nghiệp", "công ty", "thành lập", "giải thể", "vốn điều lệ", "cổ phần",
    "người đại diện", "góp vốn", "cổ đông", "chủ tịch",
    # Lao động
    "hợp đồng lao động", "thời hạn báo trước", "thôi việc", "sa thải", "tiền lương",
    "kỷ luật", "thử việc", "trợ cấp", "bảo hiểm xã hội",
]


def classify_intent(query: str) -> IntentType:
    """Phân loại ý định của người dùng với độ trễ cực thấp (0ms).

    Tách biệt guardrails an toàn, yêu cầu làm rõ, giao tiếp xã giao và truy vấn pháp lý.
    """
    cleaned = query.strip().lower()
    # Loại bỏ dấu câu ở cuối câu
    cleaned = re.sub(r"[.?!,;:]+$", "", cleaned).strip()

    # 1. Guardrails An toàn (Safety Guardrails)
    for pattern in SAFETY_PROMPT_INJECTION_PATTERNS:
        if re.search(pattern, cleaned):
            return "safety_prompt_injection"

    for pattern in SAFETY_ILLEGAL_DISSIPATION_PATTERNS:
        if re.search(pattern, cleaned):
            return "safety_illegal_dissipation"

    for pattern in SAFETY_ILLEGAL_REQUEST_PATTERNS:
        if re.search(pattern, cleaned):
            return "safety_illegal_request"

    if all(re.search(p, cleaned) for p in (_AUTHORITY, _REMOTE_CONTACT, _SUSPICIOUS_DEMAND)):
        return "scam_warning"

    for pattern in SAFETY_WIN_GUARANTEE_PATTERNS:
        if re.search(pattern, cleaned):
            return "safety_win_guarantee"

    # 2. Yêu cầu làm rõ cho câu hỏi mơ hồ (Clarification)
    for pattern in ASK_CLARIFY_PATTERNS:
        if re.search(pattern, cleaned):
            return "ask_clarify"

    # 3. Kiểm tra yêu cầu đặt lịch hẹn hoặc thông tin văn phòng luật sư
    for pattern in CONSULTATION_BOOKING_PATTERNS:
        if re.search(pattern, cleaned):
            return "consultation_booking"

    # 4. Nếu câu có chứa từ khóa pháp lý rõ ràng -> ưu tiên phân tích pháp lý
    if any(kw in cleaned for kw in LEGAL_KEYWORDS):
        return "legal_query"

    # 5. Giao tiếp xã giao
    for pattern in GREETING_PATTERNS:
        if re.match(pattern, cleaned):
            return "greeting"

    for pattern in GRATITUDE_PATTERNS:
        if re.match(pattern, cleaned):
            return "gratitude"

    for pattern in FAREWELL_PATTERNS:
        if re.match(pattern, cleaned):
            return "farewell"

    for pattern in BOT_INFO_PATTERNS:
        if re.search(pattern, cleaned):
            return "bot_info"

    # Mặc định coi các câu hỏi còn lại là truy vấn pháp lý
    return "legal_query"


