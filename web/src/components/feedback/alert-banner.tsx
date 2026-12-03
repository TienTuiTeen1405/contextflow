import { cva, type VariantProps } from "class-variance-authority";
import { AlertCircle, AlertTriangle, CheckCircle2, Info } from "lucide-react";
import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

const alertBannerVariants = cva(
  "flex items-start gap-3 rounded-xl border px-4 py-3 text-sm",
  {
    variants: {
      variant: {
        info: "border-blue-200 bg-blue-50 text-blue-900",
        warning: "border-amber-200 bg-amber-50 text-amber-900",
        destructive: "border-red-200 bg-red-50 text-red-900",
        success: "border-emerald-200 bg-emerald-50 text-emerald-900",
      },
    },
    defaultVariants: {
      variant: "info",
    },
  },
);

const ICONS = {
  info: Info,
  warning: AlertTriangle,
  destructive: AlertCircle,
  success: CheckCircle2,
} as const;

export interface AlertBannerProps
  extends VariantProps<typeof alertBannerVariants> {
  title?: string;
  description: ReactNode;
  action?: ReactNode;
  className?: string;
}

export function AlertBanner({
  variant = "info",
  title,
  description,
  action,
  className,
}: AlertBannerProps) {
  const Icon = ICONS[variant ?? "info"];

  return (
    <div
      role="alert"
      className={cn(alertBannerVariants({ variant }), className)}
    >
      <Icon className="mt-0.5 shrink-0" size={18} />
      <div className="min-w-0 flex-1">
        {title ? <div className="font-semibold">{title}</div> : null}
        <div className={cn(title ? "mt-0.5" : "", "leading-5")}>
          {description}
        </div>
      </div>
      {action ? <div className="shrink-0">{action}</div> : null}
    </div>
  );
}
