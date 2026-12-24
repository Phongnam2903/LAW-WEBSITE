"use client";

import { useEffect, useRef, type ButtonHTMLAttributes, type ReactNode } from "react";
import { X } from "lucide-react";
import { cn } from "@/lib/cn";

export const inputClass =
  "w-full rounded-lg border border-neutral-300 bg-white px-3 py-2 text-sm text-charcoal-900 outline-none focus:border-navy-700 disabled:bg-neutral-100";

export function Button({ variant = "primary", className, ...props }: ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: "primary" | "secondary" | "danger";
}) {
  return (
    <button
      type="button"
      {...props}
      className={cn(
        "inline-flex items-center justify-center gap-2 rounded-lg px-4 py-2 text-sm font-medium transition-colors disabled:opacity-50",
        variant === "primary" && "bg-navy-900 text-white hover:bg-navy-700",
        variant === "secondary" && "border border-neutral-300 bg-white text-navy-900 hover:bg-neutral-100",
        variant === "danger" && "border border-danger-600 bg-white text-danger-600 hover:bg-danger-600/10",
        className
      )}
    />
  );
}

export function Field({ label, hint, children }: { label: string; hint?: string; children: ReactNode }) {
  return (
    <label className="block text-sm font-medium text-navy-900">
      <span className="mb-1 block">{label}</span>
      {children}
      {hint && <span className="mt-1 block text-xs font-normal text-charcoal-600">{hint}</span>}
    </label>
  );
}

export function Select({ value, onChange, options, empty, label }: {
  value: string;
  onChange: (value: string) => void;
  options: Record<string, string>;
  /** Text of the "no choice" option; left out when a choice is required. */
  empty?: string;
  /** Needed when no visible label surrounds the control. */
  label?: string;
}) {
  return (
    <select value={value} onChange={(e) => onChange(e.target.value)} aria-label={label} className={inputClass}>
      {empty !== undefined && <option value="">{empty}</option>}
      {Object.entries(options).map(([id, text]) => (
        <option key={id} value={id}>
          {text}
        </option>
      ))}
    </select>
  );
}

const TONES: Record<string, string> = {
  NEW: "bg-info-600/10 text-info-600",
  OPEN: "bg-info-600/10 text-info-600",
  PENDING: "bg-warning-600/10 text-warning-600",
  CONTACTED: "bg-warning-600/10 text-warning-600",
  ON_HOLD: "bg-warning-600/10 text-warning-600",
  HIGH: "bg-warning-600/10 text-warning-600",
  QUALIFIED: "bg-success-600/10 text-success-600",
  SENT: "bg-warning-600/10 text-warning-600",
  PAID: "bg-success-600/10 text-success-600",
  OVERDUE: "bg-danger-600/10 text-danger-600",
  CONFIRMED: "bg-success-600/10 text-success-600",
  IN_PROGRESS: "bg-success-600/10 text-success-600",
  PUBLISHED: "bg-success-600/10 text-success-600",
  EMERGENCY: "bg-danger-600/10 text-danger-600",
};

export function Badge({ tone, children }: { tone: string; children: ReactNode }) {
  return (
    <span
      className={cn(
        "inline-block whitespace-nowrap rounded-pill px-2.5 py-0.5 text-xs font-medium",
        TONES[tone] ?? "bg-neutral-100 text-charcoal-600"
      )}
    >
      {children}
    </span>
  );
}

export function PublishBadge({ published }: { published: boolean }) {
  return <Badge tone={published ? "PUBLISHED" : "DRAFT"}>{published ? "Đang công khai" : "Bản nháp"}</Badge>;
}

export function PageTitle({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <div className="mb-6 flex flex-wrap items-center justify-between gap-3">
      <h1 className="font-serif text-2xl font-semibold text-navy-900">{title}</h1>
      <div className="flex flex-wrap items-center gap-2">{children}</div>
    </div>
  );
}

export function Card({ title, actions, children }: { title?: string; actions?: ReactNode; children: ReactNode }) {
  return (
    <section className="rounded-xl border border-neutral-300 bg-white p-5">
      {title && (
        <div className="mb-4 flex items-center justify-between gap-3">
          <h2 className="font-semibold text-navy-900">{title}</h2>
          {actions}
        </div>
      )}
      {children}
    </section>
  );
}

export function ErrorText({ children }: { children?: string }) {
  if (!children) return null;
  return (
    <p role="alert" className="text-sm text-danger-600">
      {children}
    </p>
  );
}

/** What to show in place of data: loading, failed or empty. */
export function DataState({ loading, error, empty }: { loading: boolean; error?: string; empty?: string | false }) {
  if (loading) return <p className="p-6 text-center text-sm text-charcoal-600">Đang tải...</p>;
  if (error) return <div className="p-6 text-center"><ErrorText>{error}</ErrorText></div>;
  if (empty) return <p className="p-6 text-center text-sm text-charcoal-600">{empty}</p>;
  return null;
}

export function Table({ head, children }: { head: string[]; children: ReactNode }) {
  return (
    <div className="overflow-x-auto rounded-xl border border-neutral-300 bg-white">
      <table className="w-full text-left text-sm">
        <thead className="border-b border-neutral-300 bg-neutral-100 text-xs text-charcoal-600">
          <tr>
            {head.map((label) => (
              <th key={label} scope="col" className="whitespace-nowrap px-4 py-3 font-medium">
                {label}
              </th>
            ))}
          </tr>
        </thead>
        <tbody className="divide-y divide-neutral-300 [&_td]:px-4 [&_td]:py-3 [&_td]:align-top">{children}</tbody>
      </table>
    </div>
  );
}

export function Pager({ page, size, total, onPage }: {
  page: number;
  size: number;
  total: number;
  onPage: (page: number) => void;
}) {
  const last = Math.max(0, Math.ceil(total / size) - 1);
  return (
    <div className="mt-4 flex items-center justify-between text-sm text-charcoal-600">
      <span>{total} mục</span>
      {last > 0 && (
        <span className="flex items-center gap-3">
          <Button variant="secondary" disabled={page === 0} onClick={() => onPage(page - 1)}>Trước</Button>
          {page + 1}/{last + 1}
          <Button variant="secondary" disabled={page === last} onClick={() => onPage(page + 1)}>Sau</Button>
        </span>
      )}
    </div>
  );
}

/** The native dialog brings focus trapping, Escape and the backdrop. */
export function Modal({ title, onClose, children }: { title: string; onClose: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const dialog = ref.current;
    dialog?.showModal();
    return () => dialog?.close();
  }, []);
  return (
    <dialog
      ref={ref}
      onCancel={(e) => {
        e.preventDefault();
        onClose();
      }}
      className="m-auto w-full max-w-lg rounded-xl bg-white p-6 text-charcoal-900 shadow-xl backdrop:bg-black/40"
    >
      <div className="mb-4 flex items-center justify-between">
        <h2 className="font-serif text-lg font-semibold text-navy-900">{title}</h2>
        <button type="button" onClick={onClose} aria-label="Đóng" className="rounded-lg p-1 hover:bg-neutral-100">
          <X className="h-5 w-5" />
        </button>
      </div>
      {children}
    </dialog>
  );
}
