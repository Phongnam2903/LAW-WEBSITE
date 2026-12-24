import { TaskList } from "@/components/admin/Tasks";
import { PageTitle } from "@/components/admin/ui";

export default function TasksPage() {
  return (
    <>
      <PageTitle title="Thời hạn và việc cần làm">
        <p className="text-sm text-charcoal-600">Thêm việc mới từ trang hồ sơ.</p>
      </PageTitle>
      <TaskList />
    </>
  );
}
