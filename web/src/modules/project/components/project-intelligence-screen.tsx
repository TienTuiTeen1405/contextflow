import Link from "next/link";
import { ArrowLeft, SlidersHorizontal } from "lucide-react";
import { EmptyState } from "@/components/feedback/empty-state";
import { buttonVariants } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { ROUTES } from "@/lib/routes";

export interface ProjectIntelligenceScreenProps {
  projectId: string;
}

export function ProjectIntelligenceScreen({
  projectId,
}: ProjectIntelligenceScreenProps) {
  return (
    <div className="mx-auto max-w-4xl px-6 py-8">
      <div className="mb-6 flex items-center justify-between gap-4">
        <div>
          <Link
            href={ROUTES.projectWorkspace(projectId)}
            className={buttonVariants({ variant: "ghost", size: "sm" })}
          >
            <ArrowLeft size={16} />
            Quay lại Workspace
          </Link>
          <h1 className="mt-2 text-2xl font-semibold">Project Intelligence</h1>
        </div>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>Project Intelligence, Rules &amp; Skills</CardTitle>
          <CardDescription>
            Cấu hình chỉ dẫn nền, quy tắc bắt buộc và kỹ năng cho dự án{" "}
            <span className="font-mono">{projectId}</span>.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <EmptyState
            icon={<SlidersHorizontal size={22} />}
            title="Chờ tích hợp cấu hình dự án (FE-1)"
            description="Màn hình này sẽ quản lý công tắc Project Intelligence, Instruction, Rules và Skills."
          />
        </CardContent>
      </Card>
    </div>
  );
}
