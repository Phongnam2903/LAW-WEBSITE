import { Section } from "@/components/site/Section";

const STEPS = [
  ["Đánh giá vụ việc", "Nghe trình bày, xem tài liệu và xác định vấn đề pháp lý cốt lõi."],
  ["Xây dựng chiến lược", "Đề xuất các phương án, phân tích lợi ích, rủi ro và chi phí."],
  ["Đàm phán, tiền tố tụng", "Thương lượng hoặc hòa giải để giải quyết sớm khi có thể."],
  ["Tranh tụng tại tòa", "Đại diện và bảo vệ quyền lợi của khách hàng khi phải ra tòa."],
];

export function ProcessSteps() {
  return (
    <Section title="Quy trình làm việc">
      <ol className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
        {STEPS.map(([title, text], index) => (
          <li key={title} className="border-t-2 border-gold-600 pt-4">
            <span className="font-serif text-2xl text-gold-600">{index + 1}</span>
            <h3 className="mt-1 font-semibold text-navy-900">{title}</h3>
            <p className="mt-2 text-sm leading-relaxed text-charcoal-600">{text}</p>
          </li>
        ))}
      </ol>
    </Section>
  );
}
