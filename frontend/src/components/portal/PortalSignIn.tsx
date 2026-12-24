"use client";

import { useState, type SubmitEvent } from "react";
import Link from "next/link";
import { Button, Card, ErrorText, Field, inputClass } from "@/components/admin/ui";
import { useAction } from "@/components/admin/useApi";
import { portalRequest } from "@/services/portal";

export function PortalSignIn({ onSignedIn }: { onSignedIn: () => void }) {
  const [email, setEmail] = useState("");
  const [codeSent, setCodeSent] = useState(false);
  const { busy, error, run } = useAction();

  async function requestCode(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    if (await run(() => portalRequest("/auth/request-code", { method: "POST", body: { email: email.trim() } }))) setCodeSent(true);
  }

  async function signIn(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const code = String(new FormData(event.currentTarget).get("code")).replace(/\s/g, "");
    if (await run(() => portalRequest("/auth/sign-in", { method: "POST", body: { email: email.trim(), code } }))) onSignedIn();
  }

  return (
    <div className="mx-auto max-w-md">
      <Card title={codeSent ? "Nhập mã đăng nhập" : "Đăng nhập bằng email"}>
        {codeSent ? (
          <form onSubmit={signIn} className="space-y-4">
            <p className="text-sm text-charcoal-600">
              Nếu <strong className="text-charcoal-900">{email.trim()}</strong> đã từng gửi yêu cầu tư vấn, mã 6 chữ số vừa được
              gửi tới hộp thư đó và có hiệu lực trong 10 phút.
            </p>
            <Field label="Mã 6 chữ số">
              <input name="code" inputMode="numeric" autoComplete="one-time-code" required autoFocus pattern="\s*\d{3}\s*\d{3}\s*" className={inputClass} />
            </Field>
            <ErrorText>{error}</ErrorText>
            <div className="flex items-center justify-between gap-3">
              <Button type="submit" disabled={busy}>Đăng nhập</Button>
              <button type="button" onClick={() => setCodeSent(false)} className="text-sm text-navy-700 underline">Đổi email hoặc gửi lại mã</button>
            </div>
          </form>
        ) : (
          <form onSubmit={requestCode} className="space-y-4">
            <Field label="Email" hint="Dùng email bạn đã để lại khi gửi yêu cầu tư vấn. Không cần mật khẩu.">
              <input type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} className={inputClass} />
            </Field>
            <ErrorText>{error}</ErrorText>
            <Button type="submit" disabled={busy}>Gửi mã đăng nhập</Button>
          </form>
        )}
      </Card>
      <p className="mt-4 text-center text-sm text-charcoal-600">
        Chưa từng liên hệ với công ty? <Link href="/consultation" className="text-navy-700 underline">Gửi yêu cầu tư vấn</Link>
      </p>
    </div>
  );
}
