import Link from "next/link";
import { MessageSquareText, SlidersHorizontal } from "lucide-react";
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

export interface ProjectWorkspaceScreenProps {
  projectId: string;
}

export function ProjectWorkspaceScreen({
  projectId,
}: ProjectWorkspaceScreenProps) {
  return (
    <div className="mx-auto max-w-6xl px-6 py-8">
      <div className="mb-6 flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Không gian dự án</h1>
          <p className="mt-1 font-mono text-xs text-muted-foreground">
            Project ID: {projectId}
          </p>
        </div>
        <Link
          href={ROUTES.projectIntelligence(projectId)}
          className={buttonVariants({ variant: "outline", size: "sm" })}
        >
          <SlidersHorizontal size={16} />
          Project Intelligence
        </Link>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>Workspace Main Stage &amp; Knowledge</CardTitle>
          <CardDescription>
            Hội thoại chính (FE-2) và SoT / Knowledge Base / Dual-Pane (FE-3).
          </CardDescription>
        </CardHeader>
        <CardContent>
          <EmptyState
            icon={<MessageSquareText size={22} />}
            title="Khung Workspace đã sẵn sàng"
            description="Outline hội thoại, Chat Main SSE, Context Box, SoT và Knowledge Base sẽ được gắn vào đây."
          />
        </CardContent>
      </Card>
    </div>
  );
}
