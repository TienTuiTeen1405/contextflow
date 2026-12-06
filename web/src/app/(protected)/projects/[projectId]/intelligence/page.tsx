import { ProjectIntelligenceScreen } from "@/modules/project";

export default async function ProjectIntelligencePage({
  params,
}: {
  params: Promise<{ projectId: string }>;
}) {
  const { projectId } = await params;
  return <ProjectIntelligenceScreen projectId={projectId} />;
}
