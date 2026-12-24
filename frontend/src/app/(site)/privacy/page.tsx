import { PageHeader, Section } from "@/components/site/Section";
import { contentMetadata } from "@/lib/seo";
import { SITE } from "@/lib/site";

export const metadata = contentMetadata("/privacy", "Chính sách bảo mật", "Cách chúng tôi thu thập và sử dụng thông tin cá nhân.");

/** Describes what the software does today. The firm must review the wording before launch. */
const PARTS = [
  ["Thông tin được thu thập", "Khi gửi yêu cầu tư vấn, bạn cung cấp họ tên, số điện thoại, email (nếu có), nội dung vụ việc và tệp đính kèm (nếu có). Thời điểm bạn đồng ý với chính sách này cũng được lưu lại."],
  ["Mục đích sử dụng", "Thông tin được dùng để liên hệ, đánh giá sơ bộ và sắp xếp buổi tư vấn theo yêu cầu của bạn."],
  ["Người được truy cập", "Chỉ nhân sự được phân quyền của công ty xem được yêu cầu và tài liệu của bạn. Việc tải tài liệu được ghi nhật ký."],
  ["Cổng khách hàng và email", "Khi hồ sơ được mở cho bạn xem, bạn đăng nhập cổng khách hàng bằng mã một lần gửi tới email đã đăng ký. Chúng tôi cũng dùng email này để xác nhận và nhắc lịch hẹn, báo tin nhắn mới và gửi phiếu thu phí."],
  ["Trợ lý AI", "Câu hỏi bạn nhập vào trợ lý AI được gửi tới dịch vụ mô hình ngôn ngữ của bên thứ ba để tạo câu trả lời. Không nhập số giấy tờ tùy thân, tài khoản ngân hàng hoặc thông tin mật vào ô chat. Lịch sử trò chuyện lưu trên trình duyệt của bạn và bạn có thể xóa bất cứ lúc nào. Chỉ khi bạn bấm gửi góp ý cho một câu trả lời, câu hỏi và câu trả lời đó mới được lưu tại công ty để cải thiện trợ lý."],
  ["Quyền của bạn", "Bạn có thể yêu cầu xem, chỉnh sửa hoặc xóa thông tin cá nhân của mình bằng cách liên hệ với công ty."],
];

export default function PrivacyPage() {
  return (
    <>
      <PageHeader title="Chính sách bảo mật">Áp dụng cho website của {SITE.legalName}.</PageHeader>
      <Section>
        <div className="max-w-3xl space-y-8">
          {PARTS.map(([title, text]) => (
            <section key={title}>
              <h2 className="font-serif text-xl font-semibold text-navy-900">{title}</h2>
              <p className="mt-2 leading-relaxed">{text}</p>
            </section>
          ))}
          <p>Liên hệ: {SITE.hotline}, {SITE.address}.</p>
        </div>
      </Section>
    </>
  );
}
