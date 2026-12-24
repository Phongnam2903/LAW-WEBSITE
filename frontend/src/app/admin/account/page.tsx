"use client";

import { useState, type SubmitEvent } from "react";
import { ROLE_LABELS } from "@/components/admin/labels";
import { useUser } from "@/components/admin/session";
import { TwoFactorCard } from "@/components/admin/TwoFactorCard";
import { Button, Card, ErrorText, Field, inputClass, PageTitle } from "@/components/admin/ui";
import { useAction } from "@/components/admin/useApi";
import { changePassword } from "@/services/auth";

export default function AccountPage() {
  const user = useUser();
  const { busy, error, run } = useAction();
  const [done, setDone] = useState(false);

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const formElement = event.currentTarget;
    const form = new FormData(formElement);
    setDone(false);
    const saved = await run(async () => {
      if (form.get("next") !== form.get("confirm")) throw new Error("Xác nhận mật khẩu không khớp.");
      await changePassword(String(form.get("current")), String(form.get("next")));
    });
    if (saved) {
      formElement.reset();
      setDone(true);
    }
  }

  return (
    <div className="max-w-lg">
      <PageTitle title="Tài khoản" />
      <div className="space-y-5">
        <Card>
          <p className="font-medium text-navy-900">{user.fullName}</p>
          <p className="text-sm text-charcoal-600">{user.email}, {ROLE_LABELS[user.roleId]}</p>
        </Card>
        <Card title="Đổi mật khẩu">
          <form onSubmit={submit} className="space-y-4">
            <Field label="Mật khẩu hiện tại">
              <input name="current" type="password" autoComplete="current-password" required className={inputClass} />
            </Field>
            <Field label="Mật khẩu mới" hint="10-72 ký tự, gồm cả chữ và số. Các thiết bị khác sẽ bị đăng xuất.">
              <input name="next" type="password" autoComplete="new-password" required minLength={10} maxLength={72} className={inputClass} />
            </Field>
            <Field label="Nhập lại mật khẩu mới">
              <input name="confirm" type="password" autoComplete="new-password" required className={inputClass} />
            </Field>
            <ErrorText>{error}</ErrorText>
            {done && <p role="status" className="text-sm text-success-600">Đã đổi mật khẩu.</p>}
            <Button type="submit" disabled={busy}>Đổi mật khẩu</Button>
          </form>
        </Card>
        <TwoFactorCard />
      </div>
    </div>
  );
}
