import type { ReactNode } from "react";

export function Info({ items }: { items: [string, ReactNode][] }) {
  return (
    <dl className="grid gap-x-6 gap-y-3 text-sm sm:grid-cols-2">
      {items.map(([label, value]) => (
        <div key={label}>
          <dt className="text-xs text-charcoal-600">{label}</dt>
          <dd className="mt-0.5 break-words">{value || "Không có"}</dd>
        </div>
      ))}
    </dl>
  );
}
