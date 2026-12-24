"use client";

import { useState, type SubmitEvent } from "react";
import { Button, Card, DataState, ErrorText, Field, inputClass } from "@/components/admin/ui";
import { useAction, useApi } from "@/components/admin/useApi";
import { authorized } from "@/services/auth";
import type { Seo } from "@/types/content";

const FIELDS: [keyof Seo, string, number][] = [
  ["metaTitle", "Tiêu đề trên Google", 255],
  ["metaDescription", "Mô tả trên Google", 500],
  ["canonicalUrl", "URL chính tắc (canonical)", 512],
  ["ogTitle", "Tiêu đề khi chia sẻ", 255],
  ["ogDescription", "Mô tả khi chia sẻ", 500],
  ["ogImageUrl", "URL ảnh khi chia sẻ", 512],
];

export function SeoPanel({ targetType, targetId }: {
  targetType: "SERVICE" | "BLOG" | "CASE_STUDY" | "LAWYER";
  targetId: string;
}) {
  const { data, error, loading } = useApi<Seo | undefined>(`/seo?targetType=${targetType}&targetId=${targetId}`);
  const action = useAction();
  const [saved, setSaved] = useState(false);

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const values = Object.fromEntries(new FormData(event.currentTarget));
    setSaved(false);
    setSaved(await action.run(() => authorized("/seo", { method: "PATCH", body: { ...values, targetType, targetId } })));
  }

  return (
    <Card title="SEO">
      <DataState loading={loading} error={error} />
      {!loading && !error && (
        <form onSubmit={submit} className="space-y-4">
          <p className="text-sm text-charcoal-600">Trường để trống sẽ dùng tiêu đề và tóm tắt của nội dung.</p>
          {FIELDS.map(([name, label, maxLength]) => (
            <Field key={name} label={label}>
              <input name={name} maxLength={maxLength} defaultValue={data?.[name] ?? ""} className={inputClass} />
            </Field>
          ))}
          <ErrorText>{action.error}</ErrorText>
          {saved && <p role="status" className="text-sm text-success-600">Đã lưu SEO.</p>}
          <Button type="submit" disabled={action.busy}>Lưu SEO</Button>
        </form>
      )}
    </Card>
  );
}
