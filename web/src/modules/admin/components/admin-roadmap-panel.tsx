"use client";

import { Layers } from "lucide-react";
import { AlertBanner } from "@/components/feedback";
import {
  Badge,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui";

export interface AdminRoadmapPanelProps {
  featureCode: "ADM-04" | "ADM-05";
  title: string;
  branchName: string;
  description: string;
  highlights: ReadonlyArray<string>;
}

export function AdminRoadmapPanel({
  featureCode,
  title,
  branchName,
  description,
  highlights,
}: AdminRoadmapPanelProps) {
  return (
    <Card>
      <CardHeader>
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2.5">
            <Layers size={20} className="text-primary" />
            <div>
              <CardTitle>{title}</CardTitle>
              <CardDescription className="mt-0.5">
                Phân hệ thuộc lộ trình kế tiếp:{" "}
                <span className="font-mono">{branchName}</span>
              </CardDescription>
            </div>
          </div>
          <Badge variant="warning">{featureCode} • Kế hoạch tiếp theo</Badge>
        </div>
      </CardHeader>
      <CardContent className="space-y-4">
        <AlertBanner variant="info" description={description} />
        <ul className="list-disc space-y-1.5 pl-5 text-sm text-muted-foreground">
          {highlights.map((item) => (
            <li key={item}>{item}</li>
          ))}
        </ul>
      </CardContent>
    </Card>
  );
}
