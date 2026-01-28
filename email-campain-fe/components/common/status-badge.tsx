import { Badge } from "@/components/ui/badge";
import { CampaignStatus, EmailStatus } from "@/types";

const campaignStatusConfig: Record<
  CampaignStatus,
  { label: string; variant: "default" | "primary" | "success" | "warning" | "danger" | "info" | "purple" }
> = {
  DRAFT: { label: "Draft", variant: "default" },
  SCHEDULED: { label: "Scheduled", variant: "warning" },
  RUNNING: { label: "Running", variant: "purple" },
  PAUSED: { label: "Paused", variant: "warning" },
  COMPLETED: { label: "Completed", variant: "success" },
  FAILED: { label: "Failed", variant: "danger" },
  CANCELLED: { label: "Cancelled", variant: "default" },
};

const emailStatusConfig: Record<
  EmailStatus,
  { label: string; variant: "default" | "primary" | "success" | "warning" | "danger" | "info" | "purple" }
> = {
  PENDING: { label: "Pending", variant: "warning" },
  QUEUED: { label: "Queued", variant: "info" },
  SENT: { label: "Sent", variant: "success" },
  FAILED: { label: "Failed", variant: "danger" },
  RETRYING: { label: "Retrying", variant: "warning" },
  BOUNCED: { label: "Bounced", variant: "danger" },
};

interface CampaignStatusBadgeProps {
  status: CampaignStatus;
}

export function CampaignStatusBadge({ status }: CampaignStatusBadgeProps) {
  const config = campaignStatusConfig[status];
  return <Badge variant={config.variant}>{config.label}</Badge>;
}

interface EmailStatusBadgeProps {
  status: EmailStatus;
}

export function EmailStatusBadge({ status }: EmailStatusBadgeProps) {
  const config = emailStatusConfig[status];
  return <Badge variant={config.variant}>{config.label}</Badge>;
}
