import { FolderKanban } from "lucide-react";
import { EmptyState } from "@/components/feedback/empty-state";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";

export function ProjectsScreen() {
  return (
    <div className="mx-auto max-w-5xl px-6 py-10">
      <div className="mb-6">
        <h1 className="text-2xl font-semibold">Dự án của bạn</h1>
        <p className="mt-1 text-sm text-muted-foreground">
          Quản lý các không gian làm việc, hội thoại chính và tri thức dự án.
        </p>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>Danh sách dự án</CardTitle>
          <CardDescription>
            Khung giao diện đã sẵn sàng tích hợp API ở bước FE-1.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <EmptyState
            icon={<FolderKanban size={22} />}
            title="Chưa tải danh sách dự án"
            description="Thao tác xem, tạo và cập nhật dự án sẽ được kích hoạt ở gói tính năng FE-1."
          />
        </CardContent>
      </Card>
    </div>
  );
}
