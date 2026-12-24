"use client";

import { useState, type SubmitEvent } from "react";
import Link from "next/link";
import { formatDateTime, TASK_KIND_LABELS } from "@/components/admin/labels";
import { useUser } from "@/components/admin/session";
import { Badge, Button, Card, DataState, ErrorText, Field, inputClass, Modal, Pager, Select } from "@/components/admin/ui";
import { queryString, useAction, useApi } from "@/components/admin/useApi";
import { toLocalInput } from "@/lib/local-input";
import { authorized } from "@/services/auth";
import type { CaseTask, TaskKind, UserSummary } from "@/types/admin";
import type { Page } from "@/types/content";

function TaskForm({ caseId, assignees, task, onDone, onClose }: {
  caseId: string;
  assignees: UserSummary[];
  task: CaseTask | null;
  onDone: () => void;
  onClose: () => void;
}) {
  const user = useUser();
  const [kind, setKind] = useState<string>(task?.kind ?? "TASK");
  const [assignedTo, setAssignedTo] = useState(task?.assignedTo.id ?? user.id);
  const { busy, error, run } = useAction();
  // Whoever is signed in may take the task, even when the case is not assigned to them.
  const people = Object.fromEntries(
    [{ id: user.id, fullName: user.fullName }, ...(task ? [task.assignedTo] : []), ...assignees].map((u) => [u.id, u.fullName])
  );

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const body = {
      kind,
      title: form.get("title"),
      dueAt: new Date(String(form.get("dueAt"))).toISOString(),
      assignedTo,
      clientVisible: form.get("clientVisible") === "on",
    };
    const saved = await run(() =>
      task
        ? authorized(`/tasks/${task.id}`, { method: "PATCH", body })
        : authorized(`/cases/${caseId}/tasks`, { method: "POST", body })
    );
    if (saved) onDone();
  }

  return (
    <Modal title={task ? "Sửa việc" : "Thêm việc hoặc thời hạn"} onClose={onClose}>
      <form onSubmit={submit} className="space-y-4">
        <Field label="Loại"><Select value={kind} onChange={setKind} options={TASK_KIND_LABELS} /></Field>
        <Field label="Nội dung">
          <input name="title" required maxLength={255} defaultValue={task?.title} className={inputClass} />
        </Field>
        <Field label="Hạn" hint="Người phụ trách được nhắc trước 3 ngày, trước 1 ngày và khi quá hạn.">
          <input type="datetime-local" name="dueAt" required defaultValue={task ? toLocalInput(task.dueAt) : undefined} className={inputClass} />
        </Field>
        <Field label="Người phụ trách"><Select value={assignedTo} onChange={setAssignedTo} options={people} /></Field>
        <label className="flex items-center gap-2 text-sm">
          <input type="checkbox" name="clientVisible" defaultChecked={task?.clientVisible} />
          Cho khách xem trên cổng khách hàng
        </label>
        <ErrorText>{error}</ErrorText>
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={onClose}>Hủy</Button>
          <Button type="submit" disabled={busy}>Lưu</Button>
        </div>
      </form>
    </Modal>
  );
}

export function TaskItems({ tasks, showCase, onToggle, onEdit, onDelete, busy }: {
  tasks: CaseTask[];
  showCase?: boolean;
  onToggle?: (task: CaseTask) => void;
  onEdit?: (task: CaseTask) => void;
  onDelete?: (task: CaseTask) => void;
  busy?: boolean;
}) {
  // Fixed when the list opens; a page left open overnight refreshes with its next change.
  const [now] = useState(() => new Date().toISOString());
  return (
    <ul className="divide-y divide-neutral-300 text-sm">
      {tasks.map((task) => (
        <li key={task.id} className="flex items-start gap-3 py-2.5">
          {onToggle && (
            <input
              type="checkbox"
              checked={task.completedAt !== null}
              disabled={busy}
              onChange={() => onToggle(task)}
              aria-label={`Đã xong: ${task.title}`}
              className="mt-1"
            />
          )}
          <div className="min-w-0 flex-1">
            <p className={task.completedAt ? "text-charcoal-600 line-through" : "font-medium text-navy-900"}>{task.title}</p>
            <p className="mt-0.5 text-xs text-charcoal-600">
              {TASK_KIND_LABELS[task.kind]}, hạn {formatDateTime(task.dueAt)}, {task.assignedTo.fullName}
              {task.clientVisible && ", khách xem được"}
            </p>
            {showCase && (
              <Link href={`/admin/cases/${task.caseId}`} className="text-xs text-navy-700 underline">{task.caseTitle}</Link>
            )}
          </div>
          {!task.completedAt && task.dueAt < now && <Badge tone="OVERDUE">Quá hạn</Badge>}
          {onEdit && <button type="button" onClick={() => onEdit(task)} className="text-navy-700 underline">Sửa</button>}
          {onDelete && <button type="button" disabled={busy} onClick={() => onDelete(task)} className="text-danger-600 underline">Xóa</button>}
        </li>
      ))}
    </ul>
  );
}

function useToggle(reload: () => void) {
  const action = useAction();
  return {
    ...action,
    toggle: async (task: CaseTask) => {
      const body = { completed: task.completedAt === null };
      if (await action.run(() => authorized(`/tasks/${task.id}`, { method: "PATCH", body }))) reload();
    },
  };
}

export function CaseTasks({ caseId, assignees, readOnly }: { caseId: string; assignees: UserSummary[]; readOnly: boolean }) {
  const { data, error, loading, reload } = useApi<Page<CaseTask>>(`/tasks?caseId=${caseId}&size=100`);
  const action = useToggle(reload);
  const [editing, setEditing] = useState<CaseTask | "new" | null>(null);

  async function remove(task: CaseTask) {
    if (!window.confirm(`Xóa "${task.title}"?`)) return;
    if (await action.run(() => authorized(`/tasks/${task.id}`, { method: "DELETE" }))) reload();
  }

  return (
    <Card title="Thời hạn và việc cần làm" actions={!readOnly && <Button variant="secondary" onClick={() => setEditing("new")}>Thêm</Button>}>
      <ErrorText>{action.error}</ErrorText>
      <DataState loading={loading} error={error} empty={data?.items.length === 0 && "Chưa có việc nào"} />
      {data && (
        <TaskItems
          tasks={data.items}
          busy={action.busy}
          onToggle={readOnly ? undefined : action.toggle}
          onEdit={readOnly ? undefined : setEditing}
          onDelete={readOnly ? undefined : remove}
        />
      )}
      {editing && (
        <TaskForm
          caseId={caseId}
          assignees={assignees}
          task={editing === "new" ? null : editing}
          onClose={() => setEditing(null)}
          onDone={() => {
            setEditing(null);
            reload();
          }}
        />
      )}
    </Card>
  );
}

export function TaskList() {
  const [mine, setMine] = useState(true);
  const [open, setOpen] = useState(true);
  const [page, setPage] = useState(0);
  const { data, error, loading, reload } = useApi<Page<CaseTask>>(
    `/tasks${queryString({ mine: String(mine), open: open ? "true" : undefined, page })}`
  );
  const action = useToggle(reload);

  function check(label: string, checked: boolean, set: (value: boolean) => void) {
    return (
      <label className="flex items-center gap-2 text-sm">
        <input
          type="checkbox"
          checked={checked}
          onChange={(e) => {
            set(e.target.checked);
            setPage(0);
          }}
        />
        {label}
      </label>
    );
  }

  return (
    <>
      <div className="mb-4 flex flex-wrap gap-6">
        {check("Chỉ việc của tôi", mine, setMine)}
        {check("Chỉ việc chưa xong", open, setOpen)}
      </div>
      <Card>
        <ErrorText>{action.error}</ErrorText>
        <DataState loading={loading} error={error} empty={data?.items.length === 0 && "Không có việc nào"} />
        {data && <TaskItems tasks={data.items} showCase busy={action.busy} onToggle={action.toggle} />}
      </Card>
      {data && <Pager {...data} onPage={setPage} />}
    </>
  );
}

/** Colors a calendar entry by what missing it would cost. */
export const TASK_TONES: Record<TaskKind, string> = {
  TASK: "bg-neutral-100 text-charcoal-900",
  DEADLINE: "bg-danger-600/10 text-danger-600",
  HEARING: "bg-warning-600/10 text-warning-600",
};
