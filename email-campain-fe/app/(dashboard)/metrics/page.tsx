"use client";

import { useEffect, useState, useCallback } from "react";
import {
  Activity,
  TrendingUp,
  AlertTriangle,
  CheckCircle,
  Clock,
  RefreshCw,
  Settings,
  Zap,
  Timer,
  BarChart3,
  ArrowUp,
  ArrowDown,
  Gauge,
} from "lucide-react";
import { Header } from "@/components/layout/header";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { metricsService } from "@/services/metrics-service";
import { MetricsSummary, MetricsConfig } from "@/types";
import { formatNumber, formatDateTime } from "@/lib/utils";

// Stat Card Component
function StatCard({
  title,
  value,
  icon: Icon,
  color,
  subValue,
  trend,
}: {
  title: string;
  value: string;
  icon: React.ElementType;
  color: string;
  subValue?: string;
  trend?: "up" | "down" | null;
}) {
  return (
    <Card className="card-hover">
      <CardContent className="p-4">
        <div className="flex items-center justify-between">
          <div className="flex-1">
            <p className="text-xs font-medium text-gray-500 uppercase tracking-wide">
              {title}
            </p>
            <div className="flex items-center gap-2 mt-1">
              <p className="text-2xl font-bold text-gray-900">{value}</p>
              {trend && (
                <span
                  className={`flex items-center text-xs ${
                    trend === "up" ? "text-green-500" : "text-red-500"
                  }`}
                >
                  {trend === "up" ? (
                    <ArrowUp className="h-3 w-3" />
                  ) : (
                    <ArrowDown className="h-3 w-3" />
                  )}
                </span>
              )}
            </div>
            {subValue && (
              <p className="text-xs text-gray-500 mt-1">{subValue}</p>
            )}
          </div>
          <div className={`p-3 rounded-full ${color}`}>
            <Icon className="h-5 w-5 text-white" />
          </div>
        </div>
      </CardContent>
    </Card>
  );
}

// Progress Bar Component
function ProgressBar({
  value,
  max,
  color = "bg-blue-500",
  label,
}: {
  value: number;
  max: number;
  color?: string;
  label?: string;
}) {
  const percentage = max > 0 ? (value / max) * 100 : 0;
  return (
    <div className="w-full">
      {label && (
        <div className="flex justify-between text-xs text-gray-500 mb-1">
          <span>{label}</span>
          <span>{percentage.toFixed(1)}%</span>
        </div>
      )}
      <div className="w-full bg-gray-200 rounded-full h-2">
        <div
          className={`h-2 rounded-full transition-all duration-300 ${color}`}
          style={{ width: `${Math.min(percentage, 100)}%` }}
        />
      </div>
    </div>
  );
}

// Error Distribution Component
function ErrorDistribution({
  distribution,
}: {
  distribution: Record<string, number>;
}) {
  const total = Object.values(distribution).reduce((a, b) => a + b, 0);
  const colors: Record<string, string> = {
    PERMANENT: "bg-red-500",
    TRANSIENT: "bg-yellow-500",
    RATE_LIMITED: "bg-orange-500",
    MAX_RETRIES_EXCEEDED: "bg-purple-500",
    UNKNOWN: "bg-gray-500",
  };

  if (total === 0) {
    return (
      <div className="text-center text-gray-500 py-4">
        No errors recorded
      </div>
    );
  }

  return (
    <div className="space-y-3">
      {Object.entries(distribution).map(([type, count]) => (
        <div key={type}>
          <div className="flex justify-between items-center mb-1">
            <span className="text-sm font-medium text-gray-700">{type}</span>
            <span className="text-sm text-gray-500">
              {count} ({((count / total) * 100).toFixed(1)}%)
            </span>
          </div>
          <ProgressBar
            value={count}
            max={total}
            color={colors[type] || "bg-gray-500"}
          />
        </div>
      ))}
    </div>
  );
}

// Config Control Component
function ConfigControl({
  label,
  value,
  unit,
  enabled,
  onToggle,
  onUpdate,
  min = 0,
  max = 10000,
}: {
  label: string;
  value: number;
  unit: string;
  enabled: boolean;
  onToggle: (enabled: boolean) => void;
  onUpdate: (value: number) => void;
  min?: number;
  max?: number;
}) {
  const [inputValue, setInputValue] = useState(value.toString());
  const [isUpdating, setIsUpdating] = useState(false);

  const handleUpdate = async () => {
    const numValue = parseInt(inputValue);
    if (isNaN(numValue) || numValue < min || numValue > max) return;

    setIsUpdating(true);
    try {
      await onUpdate(numValue);
    } finally {
      setIsUpdating(false);
    }
  };

  return (
    <div className="p-4 border rounded-lg">
      <div className="flex items-center justify-between mb-3">
        <Label className="text-sm font-medium">{label}</Label>
        <button
          onClick={() => onToggle(!enabled)}
          className={`relative inline-flex h-6 w-11 items-center rounded-full transition-colors ${
            enabled ? "bg-blue-600" : "bg-gray-200"
          }`}
        >
          <span
            className={`inline-block h-4 w-4 transform rounded-full bg-white transition-transform ${
              enabled ? "translate-x-6" : "translate-x-1"
            }`}
          />
        </button>
      </div>
      <div className="flex items-center gap-2">
        <Input
          type="number"
          value={inputValue}
          onChange={(e) => setInputValue(e.target.value)}
          className="flex-1"
          min={min}
          max={max}
          disabled={!enabled}
        />
        <span className="text-sm text-gray-500 w-16">{unit}</span>
        <Button
          size="sm"
          onClick={handleUpdate}
          disabled={!enabled || isUpdating}
        >
          {isUpdating ? <Spinner size="sm" /> : "Update"}
        </Button>
      </div>
    </div>
  );
}

export default function MetricsPage() {
  const [summary, setSummary] = useState<MetricsSummary | null>(null);
  const [config, setConfig] = useState<MetricsConfig | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [autoRefresh, setAutoRefresh] = useState(true);
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null);

  const fetchData = useCallback(async () => {
    try {
      const [summaryData, configData] = await Promise.all([
        metricsService.getSummary(),
        metricsService.getConfig(),
      ]);
      setSummary(summaryData);
      setConfig(configData);
      setLastUpdated(new Date());
      setError(null);
    } catch (err) {
      setError("Failed to load metrics");
      console.error(err);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchData();
  }, [fetchData]);

  // Auto refresh every 5 seconds
  useEffect(() => {
    if (!autoRefresh) return;

    const interval = setInterval(fetchData, 5000);
    return () => clearInterval(interval);
  }, [autoRefresh, fetchData]);

  const handleResetMetrics = async () => {
    if (!confirm("Are you sure you want to reset all metrics?")) return;

    try {
      await metricsService.resetMetrics();
      await fetchData();
    } catch (err) {
      console.error("Failed to reset metrics", err);
    }
  };

  const handleUpdateGlobalRate = async (value: number) => {
    try {
      await metricsService.updateGlobalRateLimit(value);
      await fetchData();
    } catch (err) {
      console.error("Failed to update global rate limit", err);
    }
  };

  const handleToggleGlobalRate = async (enabled: boolean) => {
    try {
      await metricsService.toggleGlobalRateLimit(enabled);
      await fetchData();
    } catch (err) {
      console.error("Failed to toggle global rate limit", err);
    }
  };

  const handleUpdateFanoutRate = async (value: number) => {
    try {
      await metricsService.updateFanoutRate(value);
      await fetchData();
    } catch (err) {
      console.error("Failed to update fanout rate", err);
    }
  };

  const handleToggleFanoutPacing = async (enabled: boolean) => {
    try {
      await metricsService.toggleFanoutPacing(enabled);
      await fetchData();
    } catch (err) {
      console.error("Failed to toggle fanout pacing", err);
    }
  };

  if (loading) {
    return (
      <div className="flex h-screen items-center justify-center">
        <Spinner size="lg" />
      </div>
    );
  }

  if (error) {
    return (
      <div className="flex h-screen items-center justify-center">
        <div className="text-center">
          <AlertTriangle className="h-12 w-12 text-red-500 mx-auto mb-4" />
          <p className="text-red-500 mb-4">{error}</p>
          <Button onClick={fetchData}>Retry</Button>
        </div>
      </div>
    );
  }

  return (
    <div>
      <Header
        title="System Metrics"
        description="Monitor email sending performance and system health"
      />

      <div className="p-6 space-y-6">
        {/* Controls */}
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-4">
            <Badge
              variant={autoRefresh ? "success" : "secondary"}
              className="flex items-center gap-1"
            >
              <Activity className="h-3 w-3" />
              {autoRefresh ? "Live" : "Paused"}
            </Badge>
            {lastUpdated && (
              <span className="text-sm text-gray-500">
                Last updated: {formatDateTime(lastUpdated)}
              </span>
            )}
          </div>
          <div className="flex items-center gap-2">
            <Button
              variant="outline"
              size="sm"
              onClick={() => setAutoRefresh(!autoRefresh)}
            >
              {autoRefresh ? "Pause" : "Resume"} Auto-refresh
            </Button>
            <Button variant="outline" size="sm" onClick={fetchData}>
              <RefreshCw className="h-4 w-4 mr-1" />
              Refresh
            </Button>
            <Button
              variant="outline"
              size="sm"
              onClick={handleResetMetrics}
              className="text-red-600 hover:text-red-700"
            >
              Reset Metrics
            </Button>
          </div>
        </div>

        {/* Summary Stats */}
        <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-4">
          <StatCard
            title="Emails Sent"
            value={formatNumber(summary?.totalSent || 0)}
            icon={CheckCircle}
            color="bg-emerald-500"
          />
          <StatCard
            title="Failed"
            value={formatNumber(summary?.totalFailed || 0)}
            icon={AlertTriangle}
            color="bg-red-500"
          />
          <StatCard
            title="Retried"
            value={formatNumber(summary?.totalRetried || 0)}
            icon={RefreshCw}
            color="bg-yellow-500"
          />
          <StatCard
            title="Permanent Failed"
            value={formatNumber(summary?.totalPermanentFailed || 0)}
            icon={AlertTriangle}
            color="bg-purple-500"
          />
          <StatCard
            title="Rate Limited"
            value={formatNumber(summary?.totalRateLimited || 0)}
            icon={Gauge}
            color="bg-orange-500"
          />
          <StatCard
            title="Success Rate"
            value={`${(summary?.successRate || 0).toFixed(1)}%`}
            icon={TrendingUp}
            color="bg-blue-500"
          />
        </div>

        {/* Latency & Error Distribution */}
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          {/* Latency Stats */}
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <Timer className="h-5 w-5" />
                Latency Statistics
              </CardTitle>
            </CardHeader>
            <CardContent>
              <div className="grid grid-cols-3 gap-4">
                <div className="text-center p-4 bg-gray-50 rounded-lg">
                  <p className="text-xs text-gray-500 uppercase">Min</p>
                  <p className="text-2xl font-bold text-green-600">
                    {summary?.minLatencyMs || 0}
                  </p>
                  <p className="text-xs text-gray-500">ms</p>
                </div>
                <div className="text-center p-4 bg-gray-50 rounded-lg">
                  <p className="text-xs text-gray-500 uppercase">Average</p>
                  <p className="text-2xl font-bold text-blue-600">
                    {(summary?.avgLatencyMs || 0).toFixed(0)}
                  </p>
                  <p className="text-xs text-gray-500">ms</p>
                </div>
                <div className="text-center p-4 bg-gray-50 rounded-lg">
                  <p className="text-xs text-gray-500 uppercase">Max</p>
                  <p className="text-2xl font-bold text-red-600">
                    {summary?.maxLatencyMs || 0}
                  </p>
                  <p className="text-xs text-gray-500">ms</p>
                </div>
              </div>

              {/* Latency Visual */}
              <div className="mt-6">
                <div className="flex items-center justify-between text-sm mb-2">
                  <span className="text-gray-500">Latency Range</span>
                  <span className="text-gray-700">
                    {summary?.minLatencyMs || 0}ms - {summary?.maxLatencyMs || 0}ms
                  </span>
                </div>
                <div className="relative h-4 bg-gradient-to-r from-green-200 via-yellow-200 to-red-200 rounded-full">
                  <div
                    className="absolute h-6 w-1 bg-blue-600 rounded -top-1"
                    style={{
                      left: `${
                        summary?.maxLatencyMs
                          ? Math.min(
                              ((summary?.avgLatencyMs || 0) /
                                summary.maxLatencyMs) *
                                100,
                              100
                            )
                          : 0
                      }%`,
                    }}
                  />
                </div>
                <div className="flex justify-between text-xs text-gray-400 mt-1">
                  <span>Fast</span>
                  <span>Slow</span>
                </div>
              </div>
            </CardContent>
          </Card>

          {/* Error Distribution */}
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <BarChart3 className="h-5 w-5" />
                Error Distribution
              </CardTitle>
            </CardHeader>
            <CardContent>
              <ErrorDistribution
                distribution={summary?.errorDistribution || {}}
              />
            </CardContent>
          </Card>
        </div>

        {/* System Configuration */}
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <Settings className="h-5 w-5" />
              System Configuration
            </CardTitle>
          </CardHeader>
          <CardContent>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              {/* Global Rate Limiter */}
              <div>
                <h4 className="font-medium mb-3 flex items-center gap-2">
                  <Gauge className="h-4 w-4" />
                  Global Rate Limiter
                </h4>
                <ConfigControl
                  label="Rate Limit"
                  value={config?.globalRateLimiter.currentRate
                    ? Math.round(config.globalRateLimiter.currentRate * 60)
                    : 500}
                  unit="/min"
                  enabled={config?.globalRateLimiter.enabled || false}
                  onToggle={handleToggleGlobalRate}
                  onUpdate={handleUpdateGlobalRate}
                  min={10}
                  max={10000}
                />
                <div className="mt-3 grid grid-cols-2 gap-2 text-sm">
                  <div className="p-2 bg-gray-50 rounded">
                    <p className="text-gray-500">Acquired</p>
                    <p className="font-medium">
                      {formatNumber(config?.globalRateLimiter.acquiredCount || 0)}
                    </p>
                  </div>
                  <div className="p-2 bg-gray-50 rounded">
                    <p className="text-gray-500">Waited</p>
                    <p className="font-medium">
                      {formatNumber(config?.globalRateLimiter.waitedCount || 0)}
                    </p>
                  </div>
                </div>
              </div>

              {/* Fanout Pacing */}
              <div>
                <h4 className="font-medium mb-3 flex items-center gap-2">
                  <Zap className="h-4 w-4" />
                  Fanout Pacing
                </h4>
                <ConfigControl
                  label="Pacing Rate"
                  value={config?.fanoutPacing.ratePerSecond || 1000}
                  unit="/sec"
                  enabled={config?.fanoutPacing.enabled || false}
                  onToggle={handleToggleFanoutPacing}
                  onUpdate={handleUpdateFanoutRate}
                  min={100}
                  max={10000}
                />
                <div className="mt-3 grid grid-cols-3 gap-2 text-sm">
                  <div className="p-2 bg-gray-50 rounded">
                    <p className="text-gray-500">Burst Size</p>
                    <p className="font-medium">
                      {config?.fanoutPacing.burstSize || 0}
                    </p>
                  </div>
                  <div className="p-2 bg-gray-50 rounded">
                    <p className="text-gray-500">Total Queued</p>
                    <p className="font-medium">
                      {formatNumber(config?.fanoutPacing.totalQueued || 0)}
                    </p>
                  </div>
                  <div className="p-2 bg-gray-50 rounded">
                    <p className="text-gray-500">Batches</p>
                    <p className="font-medium">
                      {formatNumber(config?.fanoutPacing.totalBatches || 0)}
                    </p>
                  </div>
                </div>
              </div>
            </div>
          </CardContent>
        </Card>

        {/* Service Info */}
        <Card>
          <CardContent className="p-4">
            <div className="flex items-center justify-between text-sm text-gray-500">
              <div className="flex items-center gap-2">
                <Clock className="h-4 w-4" />
                <span>
                  Metrics since:{" "}
                  {summary?.startTime
                    ? formatDateTime(summary.startTime)
                    : "N/A"}
                </span>
              </div>
              <div className="flex items-center gap-4">
                <span>
                  Total Processed:{" "}
                  {formatNumber(
                    (summary?.totalSent || 0) +
                      (summary?.totalFailed || 0) +
                      (summary?.totalPermanentFailed || 0)
                  )}
                </span>
              </div>
            </div>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
