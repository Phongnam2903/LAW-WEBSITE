"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { Client } from "@stomp/stompjs";
import { Bell } from "lucide-react";
import { useApi } from "@/components/admin/useApi";
import { formatDateTime } from "@/components/admin/labels";
import { env } from "@/config/env";
import { cn } from "@/lib/cn";
import { authorized, freshAccessToken } from "@/services/auth";
import type { AppNotification } from "@/types/admin";
import type { Page } from "@/types/content";

export function NotificationBell() {
  const [open, setOpen] = useState(false);
  const count = useApi<{ count: number }>("/notifications/unread-count");
  const list = useApi<Page<AppNotification>>("/notifications?size=10");
  const { reload: reloadCount } = count;
  const { reload: reloadList } = list;

  useEffect(() => {
    const refresh = () => {
      reloadCount();
      reloadList();
    };
    const client = new Client({
      brokerURL: `${env.apiBaseUrl.replace(/^http/, "ws")}/api/v1/ws`,
      reconnectDelay: 10_000,
      beforeConnect: async () => {
        client.connectHeaders = { Authorization: `Bearer ${await freshAccessToken()}` };
      },
      onConnect: () => {
        client.subscribe("/user/queue/notifications", refresh);
        // Picks up whatever arrived while the connection was down.
        refresh();
      },
    });
    client.activate();
    return () => {
      void client.deactivate();
    };
  }, [reloadCount, reloadList]);

  async function markRead(path: string) {
    await authorized(path, { method: "POST" }).catch(() => {});
    reloadCount();
    reloadList();
  }

  const unread = count.data?.count ?? 0;
  return (
    <div className="relative">
      <button
        type="button"
        onClick={() => setOpen(!open)}
        aria-expanded={open}
        aria-label={`Thông báo, ${unread} chưa đọc`}
        className="relative rounded-lg p-2 text-navy-900 hover:bg-neutral-100"
      >
        <Bell className="h-5 w-5" />
        {unread > 0 && (
          <span className="absolute -right-0.5 -top-0.5 rounded-pill bg-danger-600 px-1.5 text-xs font-medium text-white">
            {unread > 99 ? "99+" : unread}
          </span>
        )}
      </button>
      {open && (
        <div className="absolute right-0 z-20 mt-2 w-80 max-w-[90vw] rounded-xl border border-neutral-300 bg-white shadow-lg">
          <div className="flex items-center justify-between border-b border-neutral-300 px-4 py-3 text-sm">
            <span className="font-semibold text-navy-900">Thông báo</span>
            {unread > 0 && (
              <button type="button" onClick={() => markRead("/notifications/read-all")} className="text-navy-700 underline">
                Đánh dấu đã đọc
              </button>
            )}
          </div>
          <ul className="max-h-96 divide-y divide-neutral-300 overflow-y-auto">
            {list.data?.items.map((n) => (
              <li key={n.id}>
                <Link
                  href={n.link ?? "/admin"}
                  onClick={() => {
                    setOpen(false);
                    if (!n.isRead) void markRead(`/notifications/${n.id}/read`);
                  }}
                  className={cn("block px-4 py-3 text-sm hover:bg-neutral-100", !n.isRead && "font-semibold")}
                >
                  {n.message}
                  <span className="mt-1 block text-xs font-normal text-charcoal-600">{formatDateTime(n.createdAt)}</span>
                </Link>
              </li>
            ))}
            {list.data?.items.length === 0 && (
              <li className="p-6 text-center text-sm text-charcoal-600">Chưa có thông báo</li>
            )}
          </ul>
        </div>
      )}
    </div>
  );
}
