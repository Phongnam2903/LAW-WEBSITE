import { ProcessSteps } from "@/components/site/ProcessSteps";
import { ConsultationCta, PageHeader, Section } from "@/components/site/Section";
import { contentMetadata } from "@/lib/seo";
import { SITE } from "@/lib/site";

const DESCRIPTION = "Đồng hành cùng cá nhân và doanh nghiệp bằng giải pháp pháp lý chuyên nghiệp, minh bạch và hiệu quả.";

export const metadata = contentMetadata("/about", "Giới thiệu", DESCRIPTION);

const VALUES = [
  ["Bảo mật", "Thông tin vụ việc chỉ được chia sẻ với người trực tiếp phụ trách."],
  ["Minh bạch", "Phương án, rủi ro và chi phí được trao đổi rõ trước khi ký hợp đồng dịch vụ."],
  ["Tận tâm", "Khách hàng được cập nhật tiến độ trong suốt quá trình giải quyết."],
];

export default function AboutPage() {
  return (
    <>
      <PageHeader title={SITE.legalName}>{DESCRIPTION}</PageHeader>
      <Section title="Cam kết với khách hàng">
        <dl className="grid gap-5 md:grid-cols-3">
          {VALUES.map(([title, text]) => (
            <div key={title} className="rounded-xl border border-neutral-300 bg-white p-6">
              <dt className="font-serif text-lg font-semibold text-navy-900">{title}</dt>
              <dd className="mt-2 text-sm leading-relaxed text-charcoal-600">{text}</dd>
            </div>
          ))}
        </dl>
      </Section>
      <ProcessSteps />
      <ConsultationCta />
    </>
  );
}
