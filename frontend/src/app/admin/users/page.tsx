"use client";

import { useState, type SubmitEvent } from "react";
import { formatDateTime, ROLE_LABELS } from "@/components/admin/labels";
import { useUser } from "@/components/admin/session";
import {
  Badge, Button, DataState, ErrorText, Field, inputClass, Modal, PageTitle, Pager, Select, Table,
} from "@/components/admin/ui";
import { queryString, useAction, useApi } from "@/components/admin/useApi";
import { authorized } from "@/services/auth";
import type { AuthUser } from "@/types/admin";
import type { Page } from "@/types/content";

function UserForm({ user, onDone, onClose }: { user: AuthUser | null; onDone: () => void; onClose: () => void }) {
  const [role, setRole] = useState<string>(user?.roleId ?? "LAWYER");
  const { busy, error, run } = useAction();

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const body = {
      email: user ? undefined : form.get("email"),
      fullName: form.get("fullName"),
      roleId: role,
      password: form.get("password") || undefined,
    };
    const saved = await run(() =>
      user
        ? authorized(`/users/${user.id}`, { method: "PATCH", body })
        : authorized("/users", { method: "POST", body })
    );
    if (saved) onDone();
  }

  return (
    <Modal title={user ? "Sửa người dùng" : "Thêm người dùng"} onClose={onClose}>
      <form onSubmit={submit} className="space-y-4">
        <Field label="Email">
          <input name="email" type="email" required disabled={!!user} defaultValue={user?.email} className={inputClass} />
        </Field>
        <Field label="Họ tên">
          <input name="fullName" required maxLength={255} defaultValue={user?.fullName} className={inputClass} />
        </Field>
        <Field label="Vai trò"><Select value={role} onChange={setRole} options={ROLE_LABELS} /></Field>
        <Field
          label={user ? "Mật khẩu mới" : "Mật khẩu ban đầu"}
          hint={`10-72 ký tự, gồm cả chữ và số.${user ? " Để trống nếu không đổi." : ""}`}
        >
          <input name="password" type="password" autoComplete="new-password" required={!user} minLength={10} maxLength={72} className={inputClass} />
        </Field>
        <ErrorText>{error}</ErrorText>
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={onClose}>Hủy</Button>
          <Button type="submit" disabled={busy}>Lưu</Button>
        </div>
      </form>
    </Modal>
  );
}

export default function UsersPage() {
  const self = useUser();
  const [role, setRole] = useState("");
  const [page, setPage] = useState(0);
  const [editing, setEditing] = useState<AuthUser | "new" | null>(null);
  const { data, error, loading, reload } = useApi<Page<AuthUser>>(`/users${queryString({ role, page })}`);
  const action = useAction();

  async function toggle(user: AuthUser) {
    if (user.isActive && !window.confirm(`Khóa tài khoản ${user.email}? Người này sẽ bị đăng xuất ngay.`)) return;
    if (await action.run(() => authorized(`/users/${user.id}`, { method: "PATCH", body: { isActive: !user.isActive } }))) reload();
  }

  async function resetTwoFactor(user: AuthUser) {
    if (!window.confirm(`Tắt xác thực 2 lớp của ${user.email}? Chỉ làm khi người này mất điện thoại và bạn đã xác minh đúng người.`)) return;
    if (await action.run(() => authorized(`/users/${user.id}`, { method: "PATCH", body: { resetTwoFactor: true } }))) reload();
  }

  return (
    <>
      <PageTitle title="Người dùng">
        <div className="w-52">
          <Select
            label="Vai trò"
            value={role}
            onChange={(value) => {
              setRole(value);
              setPage(0);
            }}
            options={ROLE_LABELS}
            empty="Mọi vai trò"
          />
        </div>
        <Button onClick={() => setEditing("new")}>Thêm người dùng</Button>
      </PageTitle>
      <ErrorText>{action.error}</ErrorText>
      <DataState loading={loading} error={error} empty={data?.items.length === 0 && "Không có người dùng"} />
      {data && data.items.length > 0 && (
        <>
          <Table head={["Họ tên", "Vai trò", "Trạng thái", "Ngày tạo", "Thao tác"]}>
            {data.items.map((user) => (
              <tr key={user.id}>
                <td>
                  <span className="font-medium text-navy-900">{user.fullName}</span>
                  <span className="block text-xs text-charcoal-600">{user.email}</span>
                </td>
                <td>{ROLE_LABELS[user.roleId]}</td>
                <td><Badge tone={user.isActive ? "PUBLISHED" : "LOCKED"}>{user.isActive ? "Hoạt động" : "Đã khóa"}</Badge>
                  {user.twoFactorEnabled && <span className="mt-1 block text-xs text-charcoal-600">Xác thực 2 lớp</span>}
                </td>
                <td className="whitespace-nowrap">{formatDateTime(user.createdAt)}</td>
                <td>
                  <div className="flex gap-3 text-navy-700">
                    <button type="button" onClick={() => setEditing(user)} className="underline">Sửa</button>
                    {user.twoFactorEnabled && user.id !== self.id && (
                      <button type="button" disabled={action.busy} onClick={() => resetTwoFactor(user)} className="underline">Tắt 2 lớp</button>
                    )}
                    {user.id !== self.id && (
                      <button type="button" disabled={action.busy} onClick={() => toggle(user)} className="underline">
                        {user.isActive ? "Khóa" : "Mở khóa"}
                      </button>
                    )}
                  </div>
                </td>
              </tr>
            ))}
          </Table>
          <Pager {...data} onPage={setPage} />
        </>
      )}
      {editing && (
        <UserForm
          user={editing === "new" ? null : editing}
          onClose={() => setEditing(null)}
          onDone={() => {
            setEditing(null);
            reload();
          }}
        />
      )}
    </>
  );
}
