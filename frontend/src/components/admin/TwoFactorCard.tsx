"use client";

import { useState, type SubmitEvent } from "react";
import { QRCodeSVG } from "qrcode.react";
import { Button, Card, DataState, ErrorText, Field, inputClass } from "@/components/admin/ui";
import { useAction, useApi } from "@/components/admin/useApi";
import { authorized } from "@/services/auth";
import type { AuthUser } from "@/types/admin";

export function TwoFactorCard() {
  // Asked fresh: the session's copy of the user dates from the last sign-in.
  const { data: user, error: loadError, loading, reload } = useApi<AuthUser>("/auth/me");
  const [setup, setSetup] = useState<{ secret: string; otpauthUri: string } | null>(null);
  const [recoveryCodes, setRecoveryCodes] = useState<string[] | null>(null);
  const { busy, error, run } = useAction();

  async function begin() {
    await run(async () => setSetup(await authorized("/auth/2fa/setup", { method: "POST" })));
  }

  async function enable(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const code = String(new FormData(event.currentTarget).get("code")).replace(/\s/g, "");
    await run(async () => {
      const result = await authorized<{ recoveryCodes: string[] }>("/auth/2fa/enable", { method: "POST", body: { code } });
      setRecoveryCodes(result.recoveryCodes);
      setSetup(null);
      reload();
    });
  }

  async function disable(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const password = new FormData(event.currentTarget).get("password");
    if (await run(() => authorized("/auth/2fa/disable", { method: "POST", body: { password } }))) {
      setRecoveryCodes(null);
      reload();
    }
  }

  return (
    <Card title="Xác thực 2 lớp">
      <DataState loading={loading && !user} error={loadError} />
      {recoveryCodes && (
        <div className="mb-4 rounded-lg border border-warning-600 p-4 text-sm">
          <p className="font-medium text-navy-900">Lưu các mã khôi phục này ngay. Chúng chỉ hiện một lần.</p>
          <p className="mt-1 text-charcoal-600">Mỗi mã đăng nhập được một lần khi bạn mất điện thoại.</p>
          <ul className="mt-3 grid grid-cols-2 gap-1 font-mono">
            {recoveryCodes.map((code) => <li key={code}>{code}</li>)}
          </ul>
        </div>
      )}
      {user?.twoFactorEnabled ? (
        <form onSubmit={disable} className="space-y-4">
          <p className="text-sm text-success-600">Đang bật. Mỗi lần đăng nhập cần thêm mã từ ứng dụng xác thực.</p>
          <Field label="Mật khẩu hiện tại">
            <input name="password" type="password" autoComplete="current-password" required className={inputClass} />
          </Field>
          <ErrorText>{error}</ErrorText>
          <Button type="submit" variant="danger" disabled={busy}>Tắt xác thực 2 lớp</Button>
        </form>
      ) : setup ? (
        <form onSubmit={enable} className="space-y-4 text-sm">
          <p>Quét mã bằng Google Authenticator, Microsoft Authenticator hoặc ứng dụng tương tự, rồi nhập mã 6 số ứng dụng hiện ra.</p>
          <QRCodeSVG value={setup.otpauthUri} size={176} marginSize={2} title="Mã QR thiết lập xác thực 2 lớp" className="rounded-lg border border-neutral-300" />
          <p className="text-xs text-charcoal-600">Không quét được? Nhập khóa: <span className="break-all font-mono text-charcoal-900">{setup.secret}</span></p>
          <Field label="Mã 6 số">
            <input name="code" inputMode="numeric" autoComplete="one-time-code" required pattern="\s*\d{3}\s*\d{3}\s*" className={inputClass} />
          </Field>
          <ErrorText>{error}</ErrorText>
          <Button type="submit" disabled={busy}>Bật xác thực 2 lớp</Button>
        </form>
      ) : user && (
        <div className="space-y-4">
          <p className="text-sm text-charcoal-600">
            Đang tắt. Khi bật, người biết mật khẩu của bạn vẫn không đăng nhập được nếu không có điện thoại của bạn.
          </p>
          <ErrorText>{error}</ErrorText>
          <Button disabled={busy} onClick={begin}>Thiết lập</Button>
        </div>
      )}
    </Card>
  );
}
