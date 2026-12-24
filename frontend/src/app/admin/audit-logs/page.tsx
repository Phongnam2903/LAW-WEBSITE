"use client";

import { useState } from "react";
import { formatDateTime } from "@/components/admin/labels";
import { DataState, PageTitle, Pager, Select, Table } from "@/components/admin/ui";
import { queryString, useApi } from "@/components/admin/useApi";
import type { AuditLog } from "@/types/admin";
import type { Page } from "@/types/content";

const ENTITIES = {
  USER: "Người dùng", LEAD: "Yêu cầu tư vấn", CASE: "Hồ sơ vụ việc", APPOINTMENT: "Lịch hẹn", DOCUMENT: "Tài liệu",
  SERVICE: "Dịch vụ", BLOG: "Bài viết", CASE_STUDY: "Vụ việc tiêu biểu", LAWYER_PROFILE: "Hồ sơ luật sư",
};

export default function AuditLogsPage() {
  const [entityType, setEntityType] = useState("");
  const [page, setPage] = useState(0);
  const { data, error, loading } = useApi<Page<AuditLog>>(`/audit-logs${queryString({ entityType, page })}`);

  return (
    <>
      <PageTitle title="Nhật ký hệ thống">
        <div className="w-52">
          <Select
            label="Đối tượng"
            value={entityType}
            onChange={(value) => {
              setEntityType(value);
              setPage(0);
            }}
            options={ENTITIES}
            empty="Mọi đối tượng"
          />
        </div>
      </PageTitle>
      <DataState loading={loading} error={error} empty={data?.items.length === 0 && "Chưa có bản ghi"} />
      {data && data.items.length > 0 && (
        <>
          <Table head={["Thời gian", "Người thực hiện", "Hành động", "Đối tượng", "Thay đổi", "IP"]}>
            {data.items.map((log) => (
              <tr key={log.id}>
                <td className="whitespace-nowrap">{formatDateTime(log.createdAt)}</td>
                <td>{log.userEmail ?? "Không xác định"}</td>
                <td className="whitespace-nowrap font-mono text-xs">{log.action}</td>
                <td>
                  {ENTITIES[log.entityType as keyof typeof ENTITIES] ?? log.entityType}
                  <span className="block font-mono text-xs text-charcoal-600">{log.entityId?.slice(0, 8)}</span>
                </td>
                <td className="max-w-md break-words font-mono text-xs">
                  {log.previousValue && <span className="block text-charcoal-600">Trước: {log.previousValue}</span>}
                  {log.newValue && <span className="block">Sau: {log.newValue}</span>}
                </td>
                <td className="font-mono text-xs">{log.ipAddress}</td>
              </tr>
            ))}
          </Table>
          <Pager {...data} onPage={setPage} />
        </>
      )}
    </>
  );
}
