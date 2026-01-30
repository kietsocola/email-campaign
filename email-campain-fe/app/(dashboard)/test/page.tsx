"use client";

import { useEffect, useState, useCallback } from "react";
import {
  Play,
  Zap,
  Users,
  Trash2,
  RefreshCw,
  AlertTriangle,
  CheckCircle,
  Clock,
  Activity,
  Rocket,
  Gauge,
  FlaskConical,
  Send,
  RotateCcw,
  Search,
  RefreshCcw,
} from "lucide-react";
import { Header } from "@/components/layout/header";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { testService, TestStats, CreateCampaignResult, CampaignStatus } from "@/services/test-service";
import { formatNumber } from "@/lib/utils";

// Quick Action Button
function QuickActionButton({
  icon: Icon,
  label,
  description,
  color,
  onClick,
  isLoading,
  disabled,
}: {
  icon: React.ElementType;
  label: string;
  description: string;
  color: string;
  onClick: () => void;
  isLoading?: boolean;
  disabled?: boolean;
}) {
  return (
    <button
      onClick={onClick}
      disabled={isLoading || disabled}
      className={`flex items-center gap-4 p-4 rounded-lg border-2 border-dashed transition-all w-full text-left
        ${disabled ? "opacity-50 cursor-not-allowed" : "hover:border-solid hover:shadow-md cursor-pointer"}
        ${color}`}
    >
      <div className={`p-3 rounded-full ${color.replace("border", "bg").replace("hover:", "")} bg-opacity-20`}>
        {isLoading ? (
          <Spinner size="sm" />
        ) : (
          <Icon className="h-6 w-6" />
        )}
      </div>
      <div className="flex-1">
        <p className="font-medium text-gray-900">{label}</p>
        <p className="text-sm text-gray-500">{description}</p>
      </div>
    </button>
  );
}

// Stat Box Component
function StatBox({
  label,
  value,
  color = "text-gray-900",
}: {
  label: string;
  value: number | string;
  color?: string;
}) {
  return (
    <div className="text-center p-3 bg-gray-50 rounded-lg">
      <p className="text-xs text-gray-500 uppercase">{label}</p>
      <p className={`text-xl font-bold ${color}`}>
        {typeof value === "number" ? formatNumber(value) : value}
      </p>
    </div>
  );
}

// Log Entry Component
function LogEntry({
  type,
  message,
  timestamp,
}: {
  type: "success" | "error" | "info" | "warning";
  message: string;
  timestamp: Date;
}) {
  const colors = {
    success: "bg-green-50 border-green-200 text-green-800",
    error: "bg-red-50 border-red-200 text-red-800",
    info: "bg-blue-50 border-blue-200 text-blue-800",
    warning: "bg-yellow-50 border-yellow-200 text-yellow-800",
  };

  const icons = {
    success: CheckCircle,
    error: AlertTriangle,
    info: Activity,
    warning: Clock,
  };

  const Icon = icons[type];

  return (
    <div className={`flex items-start gap-2 p-2 rounded border ${colors[type]}`}>
      <Icon className="h-4 w-4 mt-0.5 flex-shrink-0" />
      <div className="flex-1 min-w-0">
        <p className="text-sm">{message}</p>
        <p className="text-xs opacity-60">
          {timestamp.toLocaleTimeString()}
        </p>
      </div>
    </div>
  );
}

interface LogItem {
  id: number;
  type: "success" | "error" | "info" | "warning";
  message: string;
  timestamp: Date;
}

export default function TestPage() {
  const [stats, setStats] = useState<TestStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [actionLoading, setActionLoading] = useState<string | null>(null);
  const [logs, setLogs] = useState<LogItem[]>([]);
  const [autoRefresh, setAutoRefresh] = useState(true);

  // Form states
  const [customRecipients, setCustomRecipients] = useState("1000");
  const [customRateLimit, setCustomRateLimit] = useState("3000");
  const [stressCampaigns, setStressCampaigns] = useState("3");
  const [stressRecipients, setStressRecipients] = useState("500");

  // Campaign status
  const [checkCampaignId, setCheckCampaignId] = useState("");
  const [campaignStatus, setCampaignStatus] = useState<CampaignStatus | null>(null);

  const addLog = (type: LogItem["type"], message: string) => {
    setLogs((prev) => [
      { id: Date.now(), type, message, timestamp: new Date() },
      ...prev.slice(0, 49), // Keep last 50 logs
    ]);
  };

  const fetchStats = useCallback(async () => {
    try {
      const data = await testService.getStats();
      setStats(data);
    } catch (err) {
      console.error("Failed to fetch stats", err);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchStats();
  }, [fetchStats]);

  // Auto refresh every 3 seconds
  useEffect(() => {
    if (!autoRefresh) return;
    const interval = setInterval(fetchStats, 3000);
    return () => clearInterval(interval);
  }, [autoRefresh, fetchStats]);

  // Quick Test Handlers
  const handleQuickTest = async (recipients: number, name: string) => {
    const key = `quick-${recipients}`;
    setActionLoading(key);
    addLog("info", `Creating campaign with ${formatNumber(recipients)} recipients...`);

    try {
      // Use high rate limit (3000/min) for faster testing
      const result = await testService.quickStartCampaign(recipients, name, 3000);
      addLog("success", `Campaign #${result.campaignId} started with ${formatNumber(recipients)} recipients`);
      setCheckCampaignId(result.campaignId.toString()); // Auto-set for status checking
      await fetchStats();
    } catch (err: any) {
      addLog("error", `Failed: ${err.message || "Unknown error"}`);
    } finally {
      setActionLoading(null);
    }
  };

  const handleCustomCampaign = async () => {
    const recipients = parseInt(customRecipients);
    const rateLimit = parseInt(customRateLimit);

    if (isNaN(recipients) || recipients < 1) {
      addLog("error", "Invalid recipient count");
      return;
    }

    setActionLoading("custom");
    addLog("info", `Creating custom campaign: ${formatNumber(recipients)} recipients, ${rateLimit}/min rate limit...`);

    try {
      const result = await testService.quickStartCampaign(recipients, "Custom Test", rateLimit);
      addLog("success", `Campaign #${result.campaignId} started successfully`);
      await fetchStats();
    } catch (err: any) {
      addLog("error", `Failed: ${err.message || "Unknown error"}`);
    } finally {
      setActionLoading(null);
    }
  };

  const handleStressTest = async () => {
    const campaigns = parseInt(stressCampaigns);
    const recipients = parseInt(stressRecipients);

    if (isNaN(campaigns) || campaigns < 1 || isNaN(recipients) || recipients < 1) {
      addLog("error", "Invalid stress test parameters");
      return;
    }

    setActionLoading("stress");
    addLog("warning", `Starting STRESS TEST: ${campaigns} campaigns × ${formatNumber(recipients)} recipients = ${formatNumber(campaigns * recipients)} total emails`);

    try {
      const result = await testService.stressTest(campaigns, recipients);
      addLog("success", `Stress test started: ${result.campaignIds.length} campaigns, ${formatNumber(result.totalEmails)} total emails`);
      await fetchStats();
    } catch (err: any) {
      addLog("error", `Stress test failed: ${err.message || "Unknown error"}`);
    } finally {
      setActionLoading(null);
    }
  };

  const handleResetStats = async () => {
    setActionLoading("reset");
    try {
      await testService.resetFakeSmtpStats();
      addLog("info", "Fake SMTP stats reset");
      await fetchStats();
    } catch (err: any) {
      addLog("error", `Reset failed: ${err.message}`);
    } finally {
      setActionLoading(null);
    }
  };

  const handleCleanup = async () => {
    if (!confirm("Are you sure you want to delete ALL test data? This cannot be undone.")) {
      return;
    }

    setActionLoading("cleanup");
    addLog("warning", "Cleaning up all test data...");

    try {
      const result = await testService.cleanup(true);
      addLog("success", `Cleaned up: ${result.campaignsDeleted} campaigns, ${result.emailLogsDeleted} email logs`);
      await fetchStats();
    } catch (err: any) {
      addLog("error", `Cleanup failed: ${err.message}`);
    } finally {
      setActionLoading(null);
    }
  };

  const handleCheckCampaignStatus = async () => {
    const id = parseInt(checkCampaignId);
    if (isNaN(id) || id < 1) {
      addLog("error", "Invalid campaign ID");
      return;
    }

    setActionLoading("check-status");
    try {
      const status = await testService.getCampaignStatus(id);
      setCampaignStatus(status);
      addLog("info", `Campaign #${id}: ${status.sentCount} sent, ${status.pendingCount} pending, ${status.failedCount} failed`);
    } catch (err: any) {
      addLog("error", `Failed to get status: ${err.message}`);
      setCampaignStatus(null);
    } finally {
      setActionLoading(null);
    }
  };

  const handleReprocessPending = async () => {
    const id = parseInt(checkCampaignId);
    if (isNaN(id) || id < 1) {
      addLog("error", "Invalid campaign ID");
      return;
    }

    setActionLoading("reprocess");
    addLog("info", `Reprocessing pending emails for campaign #${id}...`);

    try {
      const result = await testService.reprocessPending(id);
      addLog("success", `Queued ${result.queuedForReprocessing} emails for reprocessing`);
      await fetchStats();
      // Refresh campaign status
      await handleCheckCampaignStatus();
    } catch (err: any) {
      addLog("error", `Reprocess failed: ${err.message}`);
    } finally {
      setActionLoading(null);
    }
  };

  if (loading) {
    return (
      <div className="flex h-screen items-center justify-center">
        <Spinner size="lg" />
      </div>
    );
  }

  return (
    <div>
      <Header
        title="Test Dashboard"
        description="Create test campaigns and simulate email sending scenarios"
      />

      <div className="p-6 space-y-6">
        {/* Controls */}
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Badge variant={autoRefresh ? "success" : "secondary"}>
              <Activity className="h-3 w-3 mr-1" />
              {autoRefresh ? "Live Stats" : "Paused"}
            </Badge>
          </div>
          <div className="flex items-center gap-2">
            <Button
              variant="outline"
              size="sm"
              onClick={() => setAutoRefresh(!autoRefresh)}
            >
              {autoRefresh ? "Pause" : "Resume"}
            </Button>
            <Button variant="outline" size="sm" onClick={fetchStats}>
              <RefreshCw className="h-4 w-4" />
            </Button>
          </div>
        </div>

        {/* Current Stats */}
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          {/* Fake SMTP Stats */}
          <Card>
            <CardHeader className="pb-2">
              <CardTitle className="text-sm flex items-center gap-2">
                <Send className="h-4 w-4" />
                Fake SMTP Provider
              </CardTitle>
            </CardHeader>
            <CardContent>
              <div className="grid grid-cols-3 gap-2">
                <StatBox label="Sent" value={stats?.fakeSmtp.sentCount || 0} color="text-green-600" />
                <StatBox label="Failed" value={stats?.fakeSmtp.failedCount || 0} color="text-red-600" />
                <StatBox
                  label="Status"
                  value={stats?.fakeSmtp.isHealthy ? "OK" : "DOWN"}
                  color={stats?.fakeSmtp.isHealthy ? "text-green-600" : "text-red-600"}
                />
              </div>
            </CardContent>
          </Card>

          {/* Campaign Stats */}
          <Card>
            <CardHeader className="pb-2">
              <CardTitle className="text-sm flex items-center gap-2">
                <Rocket className="h-4 w-4" />
                Campaigns
              </CardTitle>
            </CardHeader>
            <CardContent>
              <div className="grid grid-cols-4 gap-2">
                <StatBox label="Total" value={stats?.campaigns.total || 0} />
                <StatBox label="Running" value={stats?.campaigns.running || 0} color="text-blue-600" />
                <StatBox label="Done" value={stats?.campaigns.completed || 0} color="text-green-600" />
                <StatBox label="Failed" value={stats?.campaigns.failed || 0} color="text-red-600" />
              </div>
            </CardContent>
          </Card>

          {/* Email Log Stats */}
          <Card>
            <CardHeader className="pb-2">
              <CardTitle className="text-sm flex items-center gap-2">
                <Activity className="h-4 w-4" />
                Email Logs
              </CardTitle>
            </CardHeader>
            <CardContent>
              <div className="grid grid-cols-4 gap-2">
                <StatBox label="Pending" value={stats?.emailLogs.pending || 0} color="text-yellow-600" />
                <StatBox label="Sent" value={stats?.emailLogs.sent || 0} color="text-green-600" />
                <StatBox label="Failed" value={stats?.emailLogs.failed || 0} color="text-red-600" />
                <StatBox label="Retrying" value={stats?.emailLogs.retrying || 0} color="text-orange-600" />
              </div>
            </CardContent>
          </Card>
        </div>

        {/* Quick Actions */}
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <Zap className="h-5 w-5" />
              Quick Test Actions
            </CardTitle>
          </CardHeader>
          <CardContent>
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
              <QuickActionButton
                icon={Users}
                label="100 Recipients"
                description="Small test campaign"
                color="border-blue-300 hover:border-blue-500"
                onClick={() => handleQuickTest(100, "Small Test")}
                isLoading={actionLoading === "quick-100"}
              />
              <QuickActionButton
                icon={Users}
                label="1,000 Recipients"
                description="Medium test campaign"
                color="border-green-300 hover:border-green-500"
                onClick={() => handleQuickTest(1000, "Medium Test")}
                isLoading={actionLoading === "quick-1000"}
              />
              <QuickActionButton
                icon={Users}
                label="5,000 Recipients"
                description="Large test campaign"
                color="border-yellow-300 hover:border-yellow-500"
                onClick={() => handleQuickTest(5000, "Large Test")}
                isLoading={actionLoading === "quick-5000"}
              />
              <QuickActionButton
                icon={Users}
                label="10,000 Recipients"
                description="Very large test campaign"
                color="border-red-300 hover:border-red-500"
                onClick={() => handleQuickTest(10000, "XL Test")}
                isLoading={actionLoading === "quick-10000"}
              />
            </div>
          </CardContent>
        </Card>

        {/* Campaign Status Checker */}
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <Search className="h-5 w-5" />
              Campaign Status & Reprocess
            </CardTitle>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="flex gap-4">
              <div className="flex-1">
                <Label>Campaign ID</Label>
                <Input
                  type="number"
                  value={checkCampaignId}
                  onChange={(e) => setCheckCampaignId(e.target.value)}
                  placeholder="Enter campaign ID"
                  min={1}
                />
              </div>
              <div className="flex items-end gap-2">
                <Button
                  variant="outline"
                  onClick={handleCheckCampaignStatus}
                  disabled={actionLoading === "check-status" || !checkCampaignId}
                >
                  {actionLoading === "check-status" ? <Spinner size="sm" /> : <Search className="h-4 w-4" />}
                </Button>
                <Button
                  variant="outline"
                  onClick={handleReprocessPending}
                  disabled={actionLoading === "reprocess" || !checkCampaignId}
                  className="text-orange-600 hover:text-orange-700 hover:border-orange-300"
                >
                  {actionLoading === "reprocess" ? <Spinner size="sm" /> : <RefreshCcw className="h-4 w-4" />}
                </Button>
              </div>
            </div>

            {campaignStatus && (
              <div className="bg-gray-50 rounded-lg p-4 space-y-3">
                <div className="flex items-center justify-between">
                  <span className="font-medium">{campaignStatus.campaignName}</span>
                  <Badge variant={campaignStatus.campaignStatus === "RUNNING" ? "default" : campaignStatus.campaignStatus === "COMPLETED" ? "success" : "secondary"}>
                    {campaignStatus.campaignStatus}
                  </Badge>
                </div>
                <div className="text-sm text-gray-600">
                  Rate Limit: {formatNumber(campaignStatus.rateLimitPerMinute)}/min
                </div>
                <div className="grid grid-cols-4 gap-2">
                  <StatBox label="Pending" value={campaignStatus.pendingCount} color="text-yellow-600" />
                  <StatBox label="Sent" value={campaignStatus.sentCount} color="text-green-600" />
                  <StatBox label="Failed" value={campaignStatus.failedCount} color="text-red-600" />
                  <StatBox label="Retrying" value={campaignStatus.retryingCount} color="text-orange-600" />
                </div>
                <div className="text-xs text-gray-500">
                  Progress: {Math.round((campaignStatus.sentCount / campaignStatus.totalRecipients) * 100)}% complete
                </div>
              </div>
            )}
          </CardContent>
        </Card>

        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          {/* Custom Campaign */}
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <FlaskConical className="h-5 w-5" />
                Custom Campaign
              </CardTitle>
            </CardHeader>
            <CardContent className="space-y-4">
              <div className="grid grid-cols-2 gap-4">
                <div>
                  <Label>Recipients</Label>
                  <Input
                    type="number"
                    value={customRecipients}
                    onChange={(e) => setCustomRecipients(e.target.value)}
                    placeholder="1000"
                    min={1}
                    max={100000}
                  />
                </div>
                <div>
                  <Label>Rate Limit (/min)</Label>
                  <Input
                    type="number"
                    value={customRateLimit}
                    onChange={(e) => setCustomRateLimit(e.target.value)}
                    placeholder="200"
                    min={10}
                    max={10000}
                  />
                </div>
              </div>
              <Button
                className="w-full"
                onClick={handleCustomCampaign}
                disabled={actionLoading === "custom"}
              >
                {actionLoading === "custom" ? (
                  <Spinner size="sm" />
                ) : (
                  <>
                    <Play className="h-4 w-4 mr-2" />
                    Create & Start Campaign
                  </>
                )}
              </Button>
            </CardContent>
          </Card>

          {/* Stress Test */}
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2 text-orange-600">
                <Gauge className="h-5 w-5" />
                Stress Test
              </CardTitle>
            </CardHeader>
            <CardContent className="space-y-4">
              <div className="grid grid-cols-2 gap-4">
                <div>
                  <Label>Campaigns</Label>
                  <Input
                    type="number"
                    value={stressCampaigns}
                    onChange={(e) => setStressCampaigns(e.target.value)}
                    placeholder="3"
                    min={1}
                    max={20}
                  />
                </div>
                <div>
                  <Label>Recipients Each</Label>
                  <Input
                    type="number"
                    value={stressRecipients}
                    onChange={(e) => setStressRecipients(e.target.value)}
                    placeholder="500"
                    min={100}
                    max={10000}
                  />
                </div>
              </div>
              <div className="text-sm text-gray-500 bg-orange-50 p-2 rounded">
                Total: {formatNumber(parseInt(stressCampaigns || "0") * parseInt(stressRecipients || "0"))} emails
              </div>
              <Button
                variant="destructive"
                className="w-full bg-orange-600 hover:bg-orange-700"
                onClick={handleStressTest}
                disabled={actionLoading === "stress"}
              >
                {actionLoading === "stress" ? (
                  <Spinner size="sm" />
                ) : (
                  <>
                    <Zap className="h-4 w-4 mr-2" />
                    Run Stress Test
                  </>
                )}
              </Button>
            </CardContent>
          </Card>
        </div>

        {/* Maintenance Actions */}
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <RotateCcw className="h-5 w-5" />
              Maintenance
            </CardTitle>
          </CardHeader>
          <CardContent>
            <div className="flex flex-wrap gap-4">
              <Button
                variant="outline"
                onClick={handleResetStats}
                disabled={actionLoading === "reset"}
              >
                {actionLoading === "reset" ? <Spinner size="sm" /> : <RefreshCw className="h-4 w-4 mr-2" />}
                Reset SMTP Stats
              </Button>
              <Button
                variant="outline"
                className="text-red-600 hover:text-red-700 hover:border-red-300"
                onClick={handleCleanup}
                disabled={actionLoading === "cleanup"}
              >
                {actionLoading === "cleanup" ? <Spinner size="sm" /> : <Trash2 className="h-4 w-4 mr-2" />}
                Clean Up All Test Data
              </Button>
            </div>
          </CardContent>
        </Card>

        {/* Activity Log */}
        <Card>
          <CardHeader>
            <div className="flex items-center justify-between">
              <CardTitle className="flex items-center gap-2">
                <Activity className="h-5 w-5" />
                Activity Log
              </CardTitle>
              <Button
                variant="ghost"
                size="sm"
                onClick={() => setLogs([])}
                disabled={logs.length === 0}
              >
                Clear
              </Button>
            </div>
          </CardHeader>
          <CardContent>
            <div className="space-y-2 max-h-64 overflow-y-auto">
              {logs.length === 0 ? (
                <p className="text-center text-gray-500 py-4">
                  No activity yet. Run a test to see logs here.
                </p>
              ) : (
                logs.map((log) => (
                  <LogEntry
                    key={log.id}
                    type={log.type}
                    message={log.message}
                    timestamp={log.timestamp}
                  />
                ))
              )}
            </div>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
