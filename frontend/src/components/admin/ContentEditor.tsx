"use client";

import { useState, type SubmitEvent } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { CONTENT_TYPES, publicHref, type ContentItem, type ContentType } from "@/components/admin/content-types";
import { MarkdownField } from "@/components/admin/MarkdownField";
import { SeoPanel } from "@/components/admin/SeoPanel";
import { useUser } from "@/components/admin/session";
import { Button, Card, ErrorText, Field, inputClass, PageTitle, PublishBadge, Select } from "@/components/admin/ui";
import { useAction } from "@/components/admin/useApi";
import { authorized } from "@/services/auth";

export function ContentEditor({ type, item, onSaved }: {
  type: ContentType;
  /** Null when creating. */
  item: ContentItem | null;
  onSaved: () => void;
}) {
  const config = CONTENT_TYPES[type];
  const { roleId } = useUser();
  const router = useRouter();
  const action = useAction();
  const [saved, setSaved] = useState(false);
  const [published, setPublished] = useState(item?.isPublished ?? false);
  const [values, setValues] = useState<Record<string, string>>(() =>
    Object.fromEntries(
      config.fields.map((f) => [f.name, String(item?.[f.name] ?? (f.kind === "category" ? "PERSONAL" : ""))])
    )
  );

  function set(name: string, value: string) {
    setValues((current) => ({ ...current, [name]: value }));
    setSaved(false);
  }

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!config.editorPublishes && item?.isPublished
      && !window.confirm("Sửa nội dung sẽ gỡ vụ việc khỏi website cho đến khi quản trị viên duyệt lại. Tiếp tục?")) {
      return;
    }
    const body = { ...values, ...(config.editorPublishes ? { isPublished: published } : {}) };
    const done = await action.run(async () => {
      const missing = config.fields.find((f) => f.required && !values[f.name].trim());
      if (missing) throw new Error(`Vui lòng nhập "${missing.label}".`);
      if (item) {
        await authorized(`/cms/${type}/${item.id}`, { method: "PUT", body });
      } else {
        const created = await authorized<ContentItem>(`/cms/${type}`, { method: "POST", body });
        router.replace(`/admin/content/${type}/${created.id}`);
      }
    });
    if (done && item) {
      setSaved(true);
      onSaved();
    }
  }

  async function review(isPublished: boolean) {
    if (isPublished && !window.confirm(
      "Xác nhận: nội dung đã ẩn danh hoàn toàn, không thể nhận ra khách hàng, và được phép công khai?")) {
      return;
    }
    const done = await action.run(() =>
      authorized(`/cms/${type}/${item!.id}/publication`, {
        method: "PATCH",
        body: { isPublished, anonymizationConfirmed: isPublished },
      })
    );
    if (done) onSaved();
  }

  async function remove() {
    if (!window.confirm(`Xóa vĩnh viễn "${item!.title}"? Không thể hoàn tác.`)) return;
    if (await action.run(() => authorized(`/cms/${type}/${item!.id}`, { method: "DELETE" }))) {
      router.replace(`/admin/content/${type}`);
    }
  }

  return (
    <>
      <PageTitle title={item ? item.title : `Tạo ${config.title.toLowerCase()}`}>
        {item && <PublishBadge published={item.isPublished} />}
        {item?.isPublished && (
          <Link href={publicHref(type, item)} target="_blank" className="text-sm text-navy-700 underline">Xem trên website</Link>
        )}
        {item && !config.editorPublishes && roleId === "SUPER_ADMIN" && (
          <Button disabled={action.busy} variant={item.isPublished ? "secondary" : "primary"} onClick={() => review(!item.isPublished)}>
            {item.isPublished ? "Gỡ khỏi website" : "Duyệt và công khai"}
          </Button>
        )}
        {item && roleId !== "LAWYER" && <Button variant="danger" disabled={action.busy} onClick={remove}>Xóa</Button>}
      </PageTitle>
      <div className="grid items-start grid-cols-1 gap-5 xl:grid-cols-[minmax(0,2fr)_minmax(0,1fr)]">
        <Card>
          <form onSubmit={submit} className="space-y-5">
            {!config.editorPublishes && (
              <p className="rounded-lg bg-neutral-100 p-3 text-sm">
                Không ghi tên, địa chỉ, số hồ sơ hoặc chi tiết có thể nhận ra khách hàng. Quản trị viên duyệt trước khi công khai.
              </p>
            )}
            {config.fields.map((field) =>
              field.kind === "markdown" ? (
                <MarkdownField
                  key={field.name}
                  label={field.label}
                  value={values[field.name]}
                  onChange={(value) => set(field.name, value)}
                  rows={type === "case-studies" ? 6 : 18}
                  maxLength={field.maxLength}
                  images={type !== "case-studies"}
                />
              ) : (
                <Field key={field.name} label={field.label} hint={field.hint}>
                  {field.kind === "category" ? (
                    <Select
                      value={values[field.name]}
                      onChange={(value) => set(field.name, value)}
                      options={{ PERSONAL: "Cá nhân", CORPORATE: "Doanh nghiệp" }}
                    />
                  ) : (
                    <input
                      value={values[field.name]}
                      onChange={(e) => set(field.name, e.target.value)}
                      required={field.required}
                      maxLength={field.maxLength}
                      className={inputClass}
                    />
                  )}
                </Field>
              )
            )}
            {config.editorPublishes && (
              <label className="flex items-center gap-2 text-sm">
                <input type="checkbox" checked={published} onChange={(e) => setPublished(e.target.checked)} />
                Công khai trên website
              </label>
            )}
            <ErrorText>{action.error}</ErrorText>
            {saved && <p role="status" className="text-sm text-success-600">Đã lưu. Website cập nhật trong khoảng một phút.</p>}
            <Button type="submit" disabled={action.busy}>Lưu</Button>
          </form>
        </Card>
        {item && roleId !== "LAWYER" && <SeoPanel targetType={config.seoTarget} targetId={item.id} />}
      </div>
    </>
  );
}
