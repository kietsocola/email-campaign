"use client";

import { useEffect, useState } from "react";
import { Activity, Search, RefreshCw } from "lucide-react";
import { Header } from "@/components/layout/header";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Select } from "@/components/ui/select";
import { Card } from "@/components/ui/card";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { EmailStatusBadge } from "@/components/common/status-badge";
import { Pagination } from "@/components/common/pagination";
import { EmptyState } from "@/components/common/empty-state";
import { Spinner } from "@/components/ui/spinner";
import { emailLogService } from "@/services/email-log-service";
import { EmailLog, EmailStatus, PageResponse } from "@/types";
import { formatDateTime } from "@/lib/utils";

const statusOptions = [
  { value: "", label: "All Statuses" },
  { value: "PENDING", label: "Pending" },
  { value: "QUEUED", label: "Queued" },
  { value: "SENT", label: "Sent" },
  { value: "FAILED", label: "Failed" },
  { value: "RETRYING", label: "Retrying" },
  { value: "BOUNCED", label: "Bounced" },
];

export default function EmailLogsPage() {
  const [logs, setLogs] = useState<PageResponse<EmailLog> | null>(null);
  const [loading, setLoading] = useState(true);
  const [statusFilter, setStatusFilter] = useState("");
  const [currentPage, setCurrentPage] = useState(0);
  const [retrying, setRetrying] = useState<number | null>(null);

  const fetchLogs = async (page: number, status?: string) => {
    setLoading(true);
    try {
      let data;
      if (status) {
        data = await emailLogService.getByStatus(status, page, 15);
      } else {
        // Note: The backend doesn't have a "get all logs" endpoint
        // For now, we'll get by status SENT as default
        data = await emailLogService.getByStatus("SENT", page, 15);
      }
      setLogs(data);
    } catch (error) {
      console.error("Failed to fetch logs:", error);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchLogs(currentPage, statusFilter);
  }, [currentPage, statusFilter]);

  const handleRetry = async (id: number) => {
    setRetrying(id);
    try {
      await emailLogService.retry(id);
      fetchLogs(currentPage, statusFilter);
    } catch (error) {
      console.error("Failed to retry email:", error);
    } finally {
      setRetrying(null);
    }
  };

  const handleStatusChange = (e: React.ChangeEvent<HTMLSelectElement>) => {
    setStatusFilter(e.target.value);
    setCurrentPage(0);
  };

  return (
    <div>
      <Header
        title="Email Logs"
        description="Track email delivery status"
        actions={
          <Button variant="outline" onClick={() => fetchLogs(currentPage, statusFilter)}>
            <RefreshCw className="h-4 w-4 mr-2" />
            Refresh
          </Button>
        }
      />

      <div className="p-6">
        {/* Filters */}
        <Card className="mb-6">
          <div className="p-4 flex gap-4">
            <Select
              value={statusFilter}
              onChange={handleStatusChange}
              options={statusOptions}
              className="w-48"
            />
          </div>
        </Card>

        {/* Table */}
        <Card>
          {loading ? (
            <div className="flex justify-center py-12">
              <Spinner size="lg" />
            </div>
          ) : logs?.content.length === 0 ? (
            <EmptyState
              icon={Activity}
              title="No email logs found"
              description="Email logs will appear here when you start sending campaigns."
            />
          ) : (
            <>
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>Recipient</TableHead>
                    <TableHead>Campaign</TableHead>
                    <TableHead>Subject</TableHead>
                    <TableHead>Status</TableHead>
                    <TableHead>Provider</TableHead>
                    <TableHead>Sent At</TableHead>
                    <TableHead className="w-[80px]">Actions</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {logs?.content.map((log) => (
                    <TableRow key={log.id}>
                      <TableCell className="font-medium">
                        {log.recipientEmail}
                      </TableCell>
                      <TableCell className="text-sm text-gray-500">
                        {log.campaignName}
                      </TableCell>
                      <TableCell className="text-sm text-gray-600 max-w-xs truncate">
                        {log.subject || "-"}
                      </TableCell>
                      <TableCell>
                        <div className="space-y-1">
                          <EmailStatusBadge status={log.status} />
                          {log.retryCount > 0 && (
                            <p className="text-xs text-gray-500">
                              Retries: {log.retryCount}
                            </p>
                          )}
                        </div>
                      </TableCell>
                      <TableCell className="text-sm text-gray-500">
                        {log.providerName || "-"}
                      </TableCell>
                      <TableCell className="text-sm text-gray-500">
                        {log.sentAt
                          ? formatDateTime(log.sentAt)
                          : log.failedAt
                          ? formatDateTime(log.failedAt)
                          : "-"}
                      </TableCell>
                      <TableCell>
                        {(log.status === "FAILED" || log.status === "BOUNCED") && (
                          <Button
                            variant="ghost"
                            size="sm"
                            onClick={() => handleRetry(log.id)}
                            disabled={retrying === log.id}
                          >
                            <RefreshCw
                              className={`h-4 w-4 ${
                                retrying === log.id ? "animate-spin" : ""
                              }`}
                            />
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

        {/* Error details section could be added as a modal or drawer */}
      </div>
    </div>
  );
}
