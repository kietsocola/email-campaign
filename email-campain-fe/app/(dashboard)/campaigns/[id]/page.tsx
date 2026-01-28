"use client";

import { useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import Link from "next/link";
import {
  ArrowLeft,
  Send,
  Pause,
  Play,
  XCircle,
  Pencil,
  Clock,
  Users,
  CheckCircle,
  AlertCircle,
  RefreshCw,
} from "lucide-react";
import { Header } from "@/components/layout/header";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { CampaignStatusBadge, EmailStatusBadge } from "@/components/common/status-badge";
import { Pagination } from "@/components/common/pagination";
import { Spinner } from "@/components/ui/spinner";
import { campaignService } from "@/services/campaign-service";
import { emailLogService } from "@/services/email-log-service";
import { Campaign, EmailLog, PageResponse } from "@/types";
import { formatDateTime, formatNumber, formatPercentage } from "@/lib/utils";

export default function CampaignDetailPage() {
  const params = useParams();
  const router = useRouter();
  const campaignId = Number(params.id);

  const [campaign, setCampaign] = useState<Campaign | null>(null);
  const [logs, setLogs] = useState<PageResponse<EmailLog> | null>(null);
  const [loading, setLoading] = useState(true);
  const [logsLoading, setLogsLoading] = useState(false);
  const [currentPage, setCurrentPage] = useState(0);
  const [actionLoading, setActionLoading] = useState<string | null>(null);

  const fetchCampaign = async () => {
    try {
      const data = await campaignService.getById(campaignId);
      setCampaign(data);
    } catch (error) {
      console.error("Failed to fetch campaign:", error);
    } finally {
      setLoading(false);
    }
  };

  const fetchLogs = async (page: number) => {
    setLogsLoading(true);
    try {
      const data = await emailLogService.getByCampaign(campaignId, page, 10);
      setLogs(data);
    } catch (error) {
      console.error("Failed to fetch logs:", error);
    } finally {
      setLogsLoading(false);
    }
  };

  useEffect(() => {
    fetchCampaign();
    fetchLogs(0);
  }, [campaignId]);

  useEffect(() => {
    fetchLogs(currentPage);
  }, [currentPage]);

  const handleAction = async (action: string) => {
    setActionLoading(action);
    try {
      switch (action) {
        case "send":
          await campaignService.send(campaignId);
          break;
        case "pause":
          await campaignService.pause(campaignId);
          break;
        case "resume":
          await campaignService.resume(campaignId);
          break;
        case "cancel":
          if (confirm("Are you sure you want to cancel this campaign?")) {
            await campaignService.cancel(campaignId);
          }
          break;
      }
      fetchCampaign();
    } catch (error) {
      console.error(`Failed to ${action} campaign:`, error);
    } finally {
      setActionLoading(null);
    }
  };

  const handleRetry = async (logId: number) => {
    try {
      await emailLogService.retry(logId);
      fetchLogs(currentPage);
    } catch (error) {
      console.error("Failed to retry email:", error);
    }
  };

  if (loading) {
    return (
      <div className="flex h-screen items-center justify-center">
        <Spinner size="lg" />
      </div>
    );
  }

  if (!campaign) {
    return (
      <div className="flex h-screen items-center justify-center">
        <p className="text-gray-500">Campaign not found</p>
      </div>
    );
  }

  return (
    <div>
      <Header
        title={campaign.name}
        description={campaign.description || "Campaign details"}
        actions={
          <div className="flex gap-2">
            {campaign.status === "DRAFT" && (
              <>
                <Link href={`/campaigns/${campaignId}/edit`}>
                  <Button variant="outline">
                    <Pencil className="h-4 w-4 mr-2" />
                    Edit
                  </Button>
                </Link>
                <Button
                  onClick={() => handleAction("send")}
                  isLoading={actionLoading === "send"}
                >
                  <Send className="h-4 w-4 mr-2" />
                  Send Now
                </Button>
              </>
            )}
            {campaign.status === "RUNNING" && (
              <Button
                variant="outline"
                onClick={() => handleAction("pause")}
                isLoading={actionLoading === "pause"}
              >
                <Pause className="h-4 w-4 mr-2" />
                Pause
              </Button>
            )}
            {campaign.status === "PAUSED" && (
              <Button
                onClick={() => handleAction("resume")}
                isLoading={actionLoading === "resume"}
              >
                <Play className="h-4 w-4 mr-2" />
                Resume
              </Button>
            )}
            {["RUNNING", "PAUSED", "SCHEDULED"].includes(campaign.status) && (
              <Button
                variant="destructive"
                onClick={() => handleAction("cancel")}
                isLoading={actionLoading === "cancel"}
              >
                <XCircle className="h-4 w-4 mr-2" />
                Cancel
              </Button>
            )}
            <Button variant="outline" onClick={() => router.back()}>
              <ArrowLeft className="h-4 w-4 mr-2" />
              Back
            </Button>
          </div>
        }
      />

      <div className="p-6 space-y-6">
        {/* Status and Progress */}
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          {/* Campaign Info */}
          <Card className="lg:col-span-2">
            <CardHeader>
              <CardTitle className="flex items-center justify-between">
                Campaign Overview
                <CampaignStatusBadge status={campaign.status} />
              </CardTitle>
            </CardHeader>
            <CardContent className="space-y-4">
              <div className="grid grid-cols-2 gap-4">
                <div>
                  <p className="text-sm text-gray-500">Template</p>
                  <p className="font-medium">{campaign.templateName}</p>
                </div>
                <div>
                  <p className="text-sm text-gray-500">Created</p>
                  <p className="font-medium">{formatDateTime(campaign.createdAt)}</p>
                </div>
                {campaign.scheduledAt && (
                  <div>
                    <p className="text-sm text-gray-500">Scheduled For</p>
                    <p className="font-medium flex items-center gap-1">
                      <Clock className="h-4 w-4" />
                      {formatDateTime(campaign.scheduledAt)}
                    </p>
                  </div>
                )}
                {campaign.startedAt && (
                  <div>
                    <p className="text-sm text-gray-500">Started</p>
                    <p className="font-medium">{formatDateTime(campaign.startedAt)}</p>
                  </div>
                )}
                {campaign.completedAt && (
                  <div>
                    <p className="text-sm text-gray-500">Completed</p>
                    <p className="font-medium">{formatDateTime(campaign.completedAt)}</p>
                  </div>
                )}
              </div>

              {/* Progress Bar */}
              <div className="pt-4 border-t">
                <div className="flex items-center justify-between mb-2">
                  <span className="text-sm font-medium">Progress</span>
                  <span className="text-sm text-gray-500">
                    {formatPercentage(campaign.completionPercentage)}
                  </span>
                </div>
                <div className="h-3 bg-gray-100 rounded-full overflow-hidden">
                  <div
                    className="h-full bg-gradient-to-r from-blue-500 to-emerald-500 rounded-full transition-all"
                    style={{ width: `${campaign.completionPercentage}%` }}
                  />
                </div>
              </div>
            </CardContent>
          </Card>

          {/* Stats */}
          <div className="space-y-4">
            <Card>
              <CardContent className="p-4 flex items-center gap-3">
                <div className="p-2 bg-blue-100 rounded-lg">
                  <Users className="h-5 w-5 text-blue-600" />
                </div>
                <div>
                  <p className="text-2xl font-bold">{formatNumber(campaign.totalRecipients)}</p>
                  <p className="text-sm text-gray-500">Total Recipients</p>
                </div>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="p-4 flex items-center gap-3">
                <div className="p-2 bg-emerald-100 rounded-lg">
                  <CheckCircle className="h-5 w-5 text-emerald-600" />
                </div>
                <div>
                  <p className="text-2xl font-bold">{formatNumber(campaign.sentCount)}</p>
                  <p className="text-sm text-gray-500">Sent Successfully</p>
                </div>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="p-4 flex items-center gap-3">
                <div className="p-2 bg-red-100 rounded-lg">
                  <AlertCircle className="h-5 w-5 text-red-600" />
                </div>
                <div>
                  <p className="text-2xl font-bold">{formatNumber(campaign.failedCount)}</p>
                  <p className="text-sm text-gray-500">Failed</p>
                </div>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="p-4">
                <div className="flex items-center justify-between">
                  <span className="text-sm text-gray-500">Success Rate</span>
                  <Badge variant={campaign.successRate >= 90 ? "success" : campaign.successRate >= 70 ? "warning" : "danger"}>
                    {formatPercentage(campaign.successRate)}
                  </Badge>
                </div>
              </CardContent>
            </Card>
          </div>
        </div>

        {/* Settings */}
        <Card>
          <CardHeader>
            <CardTitle>Campaign Settings</CardTitle>
          </CardHeader>
          <CardContent>
            <div className="grid grid-cols-3 gap-4">
              <div>
                <p className="text-sm text-gray-500">Batch Size</p>
                <p className="font-medium">{campaign.batchSize} emails</p>
              </div>
              <div>
                <p className="text-sm text-gray-500">Rate Limit</p>
                <p className="font-medium">{campaign.rateLimitPerMinute}/min</p>
              </div>
              <div>
                <p className="text-sm text-gray-500">Max Retries</p>
                <p className="font-medium">{campaign.maxRetries}</p>
              </div>
            </div>
          </CardContent>
        </Card>

        {/* Email Logs */}
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center justify-between">
              Email Logs
              <Button variant="outline" size="sm" onClick={() => fetchLogs(currentPage)}>
                <RefreshCw className="h-4 w-4 mr-1" />
                Refresh
              </Button>
            </CardTitle>
          </CardHeader>
          {logsLoading ? (
            <div className="flex justify-center py-8">
              <Spinner />
            </div>
          ) : logs?.content.length === 0 ? (
            <CardContent>
              <p className="text-center text-gray-500 py-8">
                No emails sent yet
              </p>
            </CardContent>
          ) : (
            <>
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>Recipient</TableHead>
                    <TableHead>Status</TableHead>
                    <TableHead>Provider</TableHead>
                    <TableHead>Sent At</TableHead>
                    <TableHead>Error</TableHead>
                    <TableHead className="w-[80px]">Actions</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {logs?.content.map((log) => (
                    <TableRow key={log.id}>
                      <TableCell className="font-medium">{log.recipientEmail}</TableCell>
                      <TableCell>
                        <EmailStatusBadge status={log.status} />
                      </TableCell>
                      <TableCell className="text-sm text-gray-500">
                        {log.providerName || "-"}
                      </TableCell>
                      <TableCell className="text-sm text-gray-500">
                        {log.sentAt ? formatDateTime(log.sentAt) : "-"}
                      </TableCell>
                      <TableCell className="text-sm text-red-500 max-w-xs truncate">
                        {log.errorMessage || "-"}
                      </TableCell>
                      <TableCell>
                        {(log.status === "FAILED" || log.status === "BOUNCED") && (
                          <Button
                            variant="ghost"
                            size="sm"
                            onClick={() => handleRetry(log.id)}
                          >
                            <RefreshCw className="h-4 w-4" />
                          </Button>
                        )}
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>

              {logs && logs.totalPages > 1 && (
                <Pagination
                  currentPage={logs.pageNumber}
                  totalPages={logs.totalPages}
                  onPageChange={setCurrentPage}
                  isFirst={logs.isFirst}
                  isLast={logs.isLast}
                />
              )}
            </>
          )}
        </Card>
      </div>
    </div>
  );
}
