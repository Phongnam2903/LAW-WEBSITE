"use client";

import { useState, type SubmitEvent } from "react";
import Image from "next/image";
import { ImageUpload } from "@/components/admin/ImageUpload";
import { MarkdownField } from "@/components/admin/MarkdownField";
import { SeoPanel } from "@/components/admin/SeoPanel";
import {
  Button, Card, DataState, ErrorText, Field, inputClass, PageTitle, PublishBadge, Select, Table,
} from "@/components/admin/ui";
import { useAction, useApi } from "@/components/admin/useApi";
import { env } from "@/config/env";
import { authorized } from "@/services/auth";
import type { LawyerProfile, UserSummary } from "@/types/admin";

function LawyerEditor({ profile, accounts, onDone }: {
  profile: LawyerProfile | null;
  /** Lawyer accounts that have no profile yet. */
  accounts: UserSummary[];
  onDone: () => void;
}) {
  const { busy, error, run } = useAction();
  const [form, setForm] = useState({
    userId: profile?.userId ?? "",
    name: profile?.name ?? "",
    professionalTitle: profile?.professionalTitle ?? "",
    practiceAreas: profile?.practiceAreas.join(", ") ?? "",
    biography: profile?.biography ?? "",
    experience: profile?.experience ?? "",
    qualifications: profile?.qualifications ?? "",
    portraitUrl: profile?.portraitUrl ?? "",
    isPublished: profile?.isPublished ?? false,
  });
  const set = (change: Partial<typeof form>) => setForm((current) => ({ ...current, ...change }));

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const body = { ...form, practiceAreas: form.practiceAreas.split(",").map((a) => a.trim()).filter(Boolean) };
    const saved = await run(() =>
      profile
        ? authorized(`/cms/lawyers/${profile.id}`, { method: "PUT", body })
        : authorized("/cms/lawyers", { method: "POST", body })
    );
    if (saved) onDone();
  }

  return (
    <>
      <PageTitle title={profile ? profile.name : "Tạo hồ sơ luật sư"}>
        <Button variant="secondary" onClick={onDone}>Quay lại</Button>
      </PageTitle>
      <div className="grid items-start grid-cols-1 gap-5 xl:grid-cols-[minmax(0,2fr)_minmax(0,1fr)]">
        <Card>
          <form onSubmit={submit} className="space-y-5">
            {!profile && (
              <Field label="Tài khoản luật sư" hint={accounts.length === 0 ? "Mọi tài khoản luật sư đều đã có hồ sơ." : undefined}>
                <Select
                  value={form.userId}
                  onChange={(userId) => set({ userId, name: accounts.find((a) => a.id === userId)?.fullName ?? "" })}
                  options={Object.fromEntries(accounts.map((a) => [a.id, a.fullName]))}
                  empty="Chọn tài khoản"
                />
              </Field>
            )}
            <Field label="Họ tên hiển thị">
              <input required maxLength={255} value={form.name} onChange={(e) => set({ name: e.target.value })} className={inputClass} />
            </Field>
            <Field label="Chức danh">
              <input maxLength={255} value={form.professionalTitle} onChange={(e) => set({ professionalTitle: e.target.value })} className={inputClass} />
            </Field>
            <Field label="Lĩnh vực hành nghề" hint="Cách nhau bằng dấu phẩy">
              <input value={form.practiceAreas} onChange={(e) => set({ practiceAreas: e.target.value })} className={inputClass} />
            </Field>
            <div className="flex items-center gap-4">
              {form.portraitUrl && (
                <Image src={`${env.apiBaseUrl}${form.portraitUrl}`} alt="Ảnh chân dung" width={72} height={96} unoptimized className="rounded-lg object-cover" />
              )}
              <ImageUpload label="Tải ảnh chân dung" onUploaded={(portraitUrl) => set({ portraitUrl })} />
              {form.portraitUrl && (
                <button type="button" onClick={() => set({ portraitUrl: "" })} className="text-sm text-danger-600 underline">Bỏ ảnh</button>
              )}
            </div>
            <MarkdownField label="Giới thiệu" value={form.biography} onChange={(biography) => set({ biography })} rows={5} />
            <MarkdownField label="Kinh nghiệm" value={form.experience} onChange={(experience) => set({ experience })} rows={5} />
            <MarkdownField label="Bằng cấp và chứng chỉ" value={form.qualifications} onChange={(qualifications) => set({ qualifications })} rows={5} />
            <label className="flex items-center gap-2 text-sm">
              <input type="checkbox" checked={form.isPublished} onChange={(e) => set({ isPublished: e.target.checked })} />
              Công khai trên website
            </label>
            <ErrorText>{error}</ErrorText>
            <Button type="submit" disabled={busy}>Lưu</Button>
          </form>
        </Card>
        {profile && <SeoPanel targetType="LAWYER" targetId={profile.id} />}
      </div>
    </>
  );
}

export default function LawyersPage() {
  const { data, error, loading, reload } = useApi<LawyerProfile[]>("/cms/lawyers");
  const staff = useApi<UserSummary[]>("/users/assignable");
  const [editing, setEditing] = useState<LawyerProfile | "new" | null>(null);

  if (editing) {
    const taken = new Set(data?.map((p) => p.userId));
    return (
      <LawyerEditor
        profile={editing === "new" ? null : editing}
        accounts={staff.data?.filter((u) => u.roleId === "LAWYER" && !taken.has(u.id)) ?? []}
        onDone={() => {
          setEditing(null);
          reload();
        }}
      />
    );
  }

  return (
    <>
      <PageTitle title="Hồ sơ luật sư"><Button onClick={() => setEditing("new")}>Tạo hồ sơ</Button></PageTitle>
      <DataState loading={loading} error={error} empty={data?.length === 0 && "Chưa có hồ sơ luật sư"} />
      {data && data.length > 0 && (
        <Table head={["Họ tên", "Lĩnh vực", "Trạng thái"]}>
          {data.map((profile) => (
            <tr key={profile.id}>
              <td>
                <button type="button" onClick={() => setEditing(profile)} className="text-left font-medium text-navy-900 hover:underline">
                  {profile.name}
                </button>
                <span className="block text-xs text-charcoal-600">{profile.professionalTitle}</span>
              </td>
              <td>{profile.practiceAreas.join(", ")}</td>
              <td><PublishBadge published={profile.isPublished} /></td>
            </tr>
          ))}
        </Table>
      )}
    </>
  );
}
