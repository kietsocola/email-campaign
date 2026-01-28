"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { Plus, Search, MoreHorizontal, Eye, Pencil, Trash2, Send, Pause, Play, Clock, X, RefreshCw } from "lucide-react";
import { Header } from "@/components/layout/header";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Card } from "@/components/ui/card";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { CampaignStatusBadge } from "@/components/common/status-badge";
import { Pagination } from "@/components/common/pagination";
import { EmptyState } from "@/components/common/empty-state";
import { Spinner } from "@/components/ui/spinner";
import { campaignService } from "@/services/campaign-service";
import { Campaign, PageResponse } from "@/types";
import { formatDateTime, formatNumber, formatPercentage } from "@/lib/utils";

export default function CampaignsPage() {
  const router = useRouter();
  const [campaigns, setCampaigns] = useState<PageResponse<Campaign> | null>(null);
  const [loading, setLoading] = useState(true);
  const [searchQuery, setSearchQuery] = useState("");
  const [currentPage, setCurrentPage] = useState(0);
  const [scheduleModalOpen, setScheduleModalOpen] = useState(false);
  const [selectedCampaign, setSelectedCampaign] = useState<Campaign | null>(null);
  const [scheduledDateTime, setScheduledDateTime] = useState("");
  const [scheduling, setScheduling] = useState(false);

  const fetchCampaigns = async (page: number, search?: string) => {
    setLoading(true);
    try {
      let data;
      if (search) {
        data = await campaignService.search(search, page, 10);
      } else {
        data = await campaignService.getAll(page, 10);
      }
      setCampaigns(data);
    } catch (error) {
      console.error("Failed to fetch campaigns:", error);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchCampaigns(currentPage, searchQuery);
  }, [currentPage]);

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    setCurrentPage(0);
    fetchCampaigns(0, searchQuery);
  };

  const handleAction = async (action: string, campaign: Campaign) => {
    try {
      switch (action) {
        case "send":
          await campaignService.send(campaign.id);
          break;
        case "pause":
          await campaignService.pause(campaign.id);
          break;
        case "resume":
          await campaignService.resume(campaign.id);
          break;
        case "cancel":
          if (confirm("Are you sure you want to cancel this scheduled campaign?")) {
            await campaignService.cancel(campaign.id);
          }
          break;
        case "delete":
          if (confirm("Are you sure you want to delete this campaign?")) {
            await campaignService.delete(campaign.id);
          }
          break;
        case "reprocess":
          if (confirm("Reprocess all pending emails for this campaign?")) {
            const count = await campaignService.reprocess(campaign.id);
            alert(`Requeued ${count} pending emails`);
          }
          break;
      }
      fetchCampaigns(currentPage, searchQuery);
    } catch (error) {
      console.error(`Failed to ${action} campaign:`, error);
    }
  };

  const openScheduleModal = (campaign: Campaign) => {
    setSelectedCampaign(campaign);
    // Set default to tomorrow at 9:00 AM
    const tomorrow = new Date();
    tomorrow.setDate(tomorrow.getDate() + 1);
    tomorrow.setHours(9, 0, 0, 0);
    setScheduledDateTime(tomorrow.toISOString().slice(0, 16));
    setScheduleModalOpen(true);
  };

  const handleSchedule = async () => {
    if (!selectedCampaign || !scheduledDateTime) return;

    setScheduling(true);
    try {
      await campaignService.schedule(selectedCampaign.id, scheduledDateTime);
      setScheduleModalOpen(false);
      setSelectedCampaign(null);
      setScheduledDateTime("");
      fetchCampaigns(currentPage, searchQuery);
    } catch (error) {
      console.error("Failed to schedule campaign:", error);
    } finally {
      setScheduling(false);
    }
  };

  return (
    <div>
      <Header
        title="Campaigns"
        description="Manage your email campaigns"
        actions={
          <Link href="/campaigns/create">
            <Button>
              <Plus className="h-4 w-4 mr-2" />
              Create Campaign
            </Button>
          </Link>
        }
      />

      <div className="p-6">
        {/* Search */}
        <Card className="mb-6">
          <div className="p-4">
            <form onSubmit={handleSearch} className="flex gap-4">
              <div className="relative flex-1 max-w-md">
                <Search className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-gray-400" />
                <Input
                  placeholder="Search campaigns..."
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  className="pl-10"
                />
              </div>
              <Button type="submit" variant="secondary">
                Search
              </Button>
            </form>
          </div>
        </Card>

        {/* Table */}
        <Card>
          {loading ? (
            <div className="flex justify-center py-12">
              <Spinner size="lg" />
            </div>
          ) : campaigns?.content.length === 0 ? (
            <EmptyState
              icon={Send}
              title="No campaigns found"
              description="Create your first email campaign to get started."
              actionLabel="Create Campaign"
              onAction={() => router.push("/campaigns/create")}
            />
          ) : (
            <>
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>Campaign</TableHead>
                    <TableHead>Status</TableHead>
                    <TableHead>Recipients</TableHead>
                    <TableHead>Progress</TableHead>
                    <TableHead>Created</TableHead>
                    <TableHead className="w-[100px]">Actions</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {campaigns?.content.map((campaign) => (
                    <TableRow key={campaign.id}>
                      <TableCell>
                        <div>
                          <Link
                            href={`/campaigns/${campaign.id}`}
                            className="font-medium text-gray-900 hover:text-blue-600"
                          >
                            {campaign.name}
                          </Link>
                          <p className="text-sm text-gray-500">
                            Template: {campaign.templateName}
                          </p>
                        </div>
                      </TableCell>
                      <TableCell>
                        <div>
                          <CampaignStatusBadge status={campaign.status} />
                          {campaign.status === "SCHEDULED" && campaign.scheduledAt && (
                            <p className="text-xs text-purple-600 mt-1 flex items-center gap-1">
                              <Clock className="h-3 w-3" />
                              {formatDateTime(campaign.scheduledAt)}
                            </p>
                          )}
                        </div>
                      </TableCell>
                      <TableCell>
                        {formatNumber(campaign.totalRecipients)}
                      </TableCell>
                      <TableCell>
                        <div className="space-y-1">
                          <div className="flex items-center gap-2">
                            <div className="flex-1 h-2 bg-gray-100 rounded-full overflow-hidden">
                              <div
                                className="h-full bg-emerald-500 rounded-full"
                                style={{
                                  width: `${campaign.completionPercentage}%`,
                                }}
                              />
                            </div>
                            <span className="text-sm text-gray-500 w-12">
                              {formatPercentage(campaign.completionPercentage)}
                            </span>
                          </div>
                          <p className="text-xs text-gray-500">
                            {formatNumber(campaign.sentCount)} sent,{" "}
                            {formatNumber(campaign.failedCount)} failed
                          </p>
                        </div>
                      </TableCell>
                      <TableCell className="text-sm text-gray-500">
                        {formatDateTime(campaign.createdAt)}
                      </TableCell>
                      <TableCell>
                        <div className="flex items-center gap-1">
                          <Link href={`/campaigns/${campaign.id}`}>
                            <Button variant="ghost" size="icon">
                              <Eye className="h-4 w-4" />
                            </Button>
                          </Link>
                          {campaign.status === "DRAFT" && (
                            <>
                              <Link href={`/campaigns/${campaign.id}/edit`}>
                                <Button variant="ghost" size="icon">
                                  <Pencil className="h-4 w-4" />
                                </Button>
                              </Link>
                              <Button
                                variant="ghost"
                                size="icon"
                                onClick={() => handleAction("send", campaign)}
                                title="Send now"
                              >
                                <Send className="h-4 w-4 text-blue-600" />
                              </Button>
                              <Button
                                variant="ghost"
                                size="icon"
                                onClick={() => openScheduleModal(campaign)}
                                title="Schedule"
                              >
                                <Clock className="h-4 w-4 text-purple-600" />
                              </Button>
                            </>
                          )}
                          {campaign.status === "RUNNING" && (
                            <>
                              <Button
                                variant="ghost"
                                size="icon"
                                onClick={() => handleAction("pause", campaign)}
                                title="Pause"
                              >
                                <Pause className="h-4 w-4 text-amber-600" />
                              </Button>
                              <Button
                                variant="ghost"
                                size="icon"
                                onClick={() => handleAction("reprocess", campaign)}
                                title="Reprocess pending emails"
                              >
                                <RefreshCw className="h-4 w-4 text-blue-600" />
                              </Button>
                            </>
                          )}
                          {campaign.status === "PAUSED" && (
                            <>
                              <Button
                                variant="ghost"
                                size="icon"
                                onClick={() => handleAction("resume", campaign)}
                                title="Resume"
                              >
                                <Play className="h-4 w-4 text-emerald-600" />
                              </Button>
                              <Button
                                variant="ghost"
                                size="icon"
                                onClick={() => handleAction("reprocess", campaign)}
                                title="Reprocess pending emails"
                              >
                                <RefreshCw className="h-4 w-4 text-blue-600" />
                              </Button>
                            </>
                          )}
                          {campaign.status === "SCHEDULED" && (
                            <Button
                              variant="ghost"
                              size="icon"
                              onClick={() => handleAction("cancel", campaign)}
                              title="Cancel scheduled"
                            >
                              <X className="h-4 w-4 text-red-600" />
                            </Button>
                          )}
                          {["DRAFT", "COMPLETED", "FAILED", "CANCELLED"].includes(
                            campaign.status
                          ) && (
                            <Button
                              variant="ghost"
                              size="icon"
                              onClick={() => handleAction("delete", campaign)}
                            >
                              <Trash2 className="h-4 w-4 text-red-600" />
                            </Button>
                          )}
                        </div>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>

              {campaigns && campaigns.totalPages > 1 && (
                <Pagination
                  currentPage={campaigns.pageNumber}
                  totalPages={campaigns.totalPages}
                  onPageChange={setCurrentPage}
                  isFirst={campaigns.isFirst}
                  isLast={campaigns.isLast}
                />
              )}
            </>
          )}
        </Card>
      </div>

      {/* Schedule Modal */}
      {scheduleModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center">
          <div
            className="absolute inset-0 bg-black/50"
            onClick={() => setScheduleModalOpen(false)}
          />
          <div className="relative bg-white rounded-lg shadow-xl w-full max-w-md p-6">
            <div className="flex items-center justify-between mb-4">
              <h3 className="text-lg font-semibold">Schedule Campaign</h3>
              <Button
                variant="ghost"
                size="icon"
                onClick={() => setScheduleModalOpen(false)}
              >
                <X className="h-4 w-4" />
              </Button>
            </div>

            <div className="space-y-4">
              <div>
                <p className="text-sm text-gray-600 mb-1">Campaign</p>
                <p className="font-medium">{selectedCampaign?.name}</p>
              </div>

              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">
                  Schedule Date & Time
                </label>
                <Input
                  type="datetime-local"
                  value={scheduledDateTime}
                  onChange={(e) => setScheduledDateTime(e.target.value)}
                  min={new Date().toISOString().slice(0, 16)}
                />
                <p className="text-xs text-gray-500 mt-1">
                  The campaign will be sent automatically at this time.
                </p>
              </div>

              <div className="flex gap-3 pt-4">
                <Button
                  variant="secondary"
                  className="flex-1"
                  onClick={() => setScheduleModalOpen(false)}
                >
                  Cancel
                </Button>
                <Button
                  className="flex-1"
                  onClick={handleSchedule}
                  disabled={scheduling || !scheduledDateTime}
                >
                  {scheduling ? (
                    <>
                      <Spinner size="sm" className="mr-2" />
                      Scheduling...
                    </>
                  ) : (
                    <>
                      <Clock className="h-4 w-4 mr-2" />
                      Schedule
                    </>
                  )}
                </Button>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
