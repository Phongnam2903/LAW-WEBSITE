"use client";

import { useState } from "react";

/**
 * One series, so no legend: the card's title names it. The table holds the same figures. Keys are days
 * (2026-12-25) or months (2026-12).
 */
export function LeadsPerDayChart({ days }: { days: Record<string, number> }) {
  const [hovered, setHovered] = useState<string | null>(null);
  const entries = Object.entries(days);
  const max = Math.max(1, ...entries.map(([, count]) => count));
  const label = (day: string) => day.split("-").reverse().slice(0, 2).join("/");
  const isMonthly = entries[0]?.[0].length === 7;
  // At most about 15 labels fit under the bars.
  const labelEvery = Math.ceil(entries.length / 15);
  const total = entries.reduce((sum, [, count]) => sum + count, 0);

  return (
    <div>
      <div role="img" aria-label={`Biểu đồ cột: ${total} yêu cầu trong ${entries.length} ${isMonthly ? "tháng" : "ngày"}`} className="flex h-44 gap-0.5">
        {entries.map(([day, count], i) => (
          <div
            key={day}
            onMouseEnter={() => setHovered(day)}
            onMouseLeave={() => setHovered(null)}
            className="relative flex flex-1 flex-col items-center"
          >
            <div className="flex w-full flex-1 flex-col items-center justify-end border-b border-neutral-300 pt-5">
              {count === max && count > 0 && <span className="text-xs text-charcoal-600">{count}</span>}
              <div
                className={`w-full max-w-6 rounded-t-sm ${hovered === day ? "bg-navy-900" : "bg-info-600"}`}
                style={{ height: `${(count / max) * 100}%` }}
              />
            </div>
            <span className="mt-1 hidden h-4 whitespace-nowrap text-xs text-charcoal-600 sm:block">{i % labelEvery === 0 && label(day)}</span>
            {hovered === day && (
              <span className="pointer-events-none absolute top-0 z-10 whitespace-nowrap rounded-md bg-charcoal-900 px-2 py-1 text-xs text-white">
                {label(day)}: {count} yêu cầu
              </span>
            )}
          </div>
        ))}
      </div>
      <details className="mt-3 text-sm text-charcoal-600">
        <summary className="cursor-pointer">Xem dạng bảng</summary>
        <table className="mt-2 text-left">
          <thead>
            <tr>
              <th scope="col" className="pr-6 font-medium">Ngày</th>
              <th scope="col" className="font-medium">Số yêu cầu</th>
            </tr>
          </thead>
          <tbody>
            {entries.map(([day, count]) => (
              <tr key={day}>
                <td className="pr-6">{label(day)}</td>
                <td className="tabular-nums">{count}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </details>
    </div>
  );
}
