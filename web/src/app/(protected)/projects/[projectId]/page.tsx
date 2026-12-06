import { ProjectWorkspaceScreen } from "@/modules/workspace";

export default async function ProjectWorkspacePage({
  params,
}: {
  params: Promise<{ projectId: string }>;
}) {
  const { projectId } = await params;
  return <ProjectWorkspaceScreen projectId={projectId} />;
}
