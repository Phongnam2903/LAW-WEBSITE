import type { ReactNode } from "react";
import { Clock, Mail, MapPin, MessageCircle, Phone } from "lucide-react";
import { ConsultationCta, PageHeader, Section } from "@/components/site/Section";
import { contentMetadata } from "@/lib/seo";
import { SITE, telHref } from "@/lib/site";

export const metadata = contentMetadata("/contact", "Liên hệ", `Địa chỉ, điện thoại và giờ làm việc của ${SITE.legalName}.`);

function Item({ icon, title, children }: { icon: ReactNode; title: string; children: ReactNode }) {
  return (
    <div className="flex gap-4 rounded-xl border border-neutral-300 bg-white p-6 text-gold-600">
      {icon}
      <div>
        <h2 className="text-sm font-semibold text-navy-900">{title}</h2>
        <div className="mt-1 text-sm leading-relaxed text-charcoal-600">{children}</div>
      </div>
    </div>
  );
}

export default function ContactPage() {
  const link = "font-medium text-navy-700 underline";
  return (
    <>
      <PageHeader title="Liên hệ">Chọn cách liên hệ thuận tiện nhất với bạn.</PageHeader>
      <Section>
        <div className="grid gap-5 sm:grid-cols-2">
          <Item icon={<Phone className="h-5 w-5" />} title="Điện thoại">
            Hotline: <a href={telHref(SITE.hotline)} className={link}>{SITE.hotline}</a>
            <br />
            Văn phòng: <a href={telHref(SITE.phone)} className={link}>{SITE.phone}</a>
          </Item>
          <Item icon={<MapPin className="h-5 w-5" />} title="Trụ sở">{SITE.address}</Item>
          <Item icon={<Clock className="h-5 w-5" />} title="Giờ làm việc">{SITE.hours}</Item>
          {SITE.email && (
            <Item icon={<Mail className="h-5 w-5" />} title="Email">
              <a href={`mailto:${SITE.email}`} className={link}>{SITE.email}</a>
            </Item>
          )}
          {SITE.zaloUrl && (
            <Item icon={<MessageCircle className="h-5 w-5" />} title="Zalo">
              <a href={SITE.zaloUrl} target="_blank" rel="noopener noreferrer" className={link}>Nhắn tin qua Zalo</a>
            </Item>
          )}
          {SITE.messengerUrl && (
            <Item icon={<MessageCircle className="h-5 w-5" />} title="Messenger">
              <a href={SITE.messengerUrl} target="_blank" rel="noopener noreferrer" className={link}>Nhắn tin qua Messenger</a>
            </Item>
          )}
        </div>
      </Section>
      <ConsultationCta />
    </>
  );
}
