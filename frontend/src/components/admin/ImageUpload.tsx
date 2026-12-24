"use client";

import type { ChangeEvent } from "react";
import { ErrorText } from "@/components/admin/ui";
import { useAction } from "@/components/admin/useApi";
import { authorized } from "@/services/auth";

export function ImageUpload({ label, onUploaded }: { label: string; onUploaded: (url: string) => void }) {
  const { busy, error, run } = useAction();

  async function upload(event: ChangeEvent<HTMLInputElement>) {
    const input = event.target;
    const file = input.files?.[0];
    if (!file) return;
    const body = new FormData();
    body.append("file", file);
    await run(async () => onUploaded((await authorized<{ url: string }>("/media", { method: "POST", body })).url));
    input.value = "";
  }

  return (
    <div>
      <label className="inline-block cursor-pointer rounded-lg border border-neutral-300 bg-white px-3 py-1.5 text-sm text-navy-900 focus-within:outline-2 hover:bg-neutral-100">
        {busy ? "Đang tải lên..." : label}
        <input type="file" accept=".jpg,.jpeg,.png" onChange={upload} disabled={busy} className="sr-only" />
      </label>
      <ErrorText>{error}</ErrorText>
    </div>
  );
}
