import { Skeleton } from "@/components/feedback/skeleton";

export default function GlobalLoading() {
  return (
    <div className="mx-auto max-w-5xl space-y-4 px-6 py-12">
      <Skeleton className="h-8 w-56" />
      <Skeleton className="h-4 w-80" />
      <Skeleton className="mt-6 h-56 w-full rounded-2xl" />
    </div>
  );
}
