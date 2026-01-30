"use client";

import { useEffect, useState, useCallback } from "react";
import {
  Activity,
  TrendingUp,
  AlertTriangle,
  CheckCircle,
  Clock,
  RefreshCw,
  Zap,
  Timer,
  BarChart3,
  Database,
  Server,
  Cpu,
  HardDrive,
  Users,
  Mail,
  ArrowUp,
  ArrowDown,
  Gauge,
  Layers,
  AlertCircle,
} from "lucide-react";
import { Header } from "@/components/layout/header";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import {
  metricsService,
  BenchmarkReport,
  PerformanceDashboard,
  ErrorMetrics,
} from "@/services/metrics-service";

// Format number with commas
const formatNumber = (num: number): string => {
  return new Intl.NumberFormat().format(num);
};

// Status color mapping
const statusColors: Record<string, string> = {
  EXCELLENT: "bg-emerald-500",
  GOOD: "bg-blue-500",
  ACCEPTABLE: "bg-yellow-500",
  NEEDS_IMPROVEMENT: "bg-red-500",
  HIGH: "bg-emerald-500",
  MEDIUM: "bg-yellow-500",
  LOW: "bg-red-500",
  SLOW: "bg-red-500",
};

const statusTextColors: Record<string, string> = {
  EXCELLENT: "text-emerald-600",
  GOOD: "text-blue-600",
  ACCEPTABLE: "text-yellow-600",
  NEEDS_IMPROVEMENT: "text-red-600",
  HIGH: "text-emerald-600",
  MEDIUM: "text-yellow-600",
  LOW: "text-red-600",
  SLOW: "text-red-600",
};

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
  value: string | number;
  icon: React.ElementType;
  color: string;
  subValue?: string;
  trend?: "up" | "down" | null;
}) {
  return (
    <Card className="hover:shadow-md transition-shadow">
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
  showPercentage = true,
}: {
  value: number;
  max: number;
  color?: string;
  label?: string;
  showPercentage?: boolean;
}) {
  const percentage = max > 0 ? (value / max) * 100 : 0;
  return (
    <div className="w-full">
      {label && (
        <div className="flex justify-between text-xs text-gray-500 mb-1">
          <span>{label}</span>
          {showPercentage && <span>{percentage.toFixed(1)}%</span>}
        </div>
      )}
      <div className="w-full bg-gray-200 rounded-full h-2">
        <div
          className={`h-2 rounded-full transition-all duration-500 ${color}`}
          style={{ width: `${Math.min(percentage, 100)}%` }}
        />
      </div>
    </div>
  );
}

// Latency Card Component
function LatencyCard({
  title,
  avg,
  p95,
  p99,
  icon: Icon,
}: {
  title: string;
  avg: string;
  p95?: string;
  p99?: string;
  icon: React.ElementType;
}) {
  const avgNum = parseFloat(avg) || 0;
  const getLatencyColor = (ms: number) => {
    if (ms < 50) return "text-emerald-600";
    if (ms < 100) return "text-blue-600";
    if (ms < 500) return "text-yellow-600";
    return "text-red-600";
  };

  return (
    <div className="p-4 bg-gray-50 rounded-lg">
      <div className="flex items-center gap-2 mb-3">
        <Icon className="h-4 w-4 text-gray-500" />
        <span className="text-sm font-medium text-gray-700">{title}</span>
      </div>
      <div className="grid grid-cols-3 gap-2 text-center">
        <div>
          <p className="text-xs text-gray-500">AVG</p>
          <p className={`text-lg font-bold ${getLatencyColor(avgNum)}`}>
            {avg}
          </p>
          <p className="text-xs text-gray-400">ms</p>
        </div>
        {p95 && (
          <div>
            <p className="text-xs text-gray-500">P95</p>
            <p className="text-lg font-bold text-gray-700">{p95}</p>
            <p className="text-xs text-gray-400">ms</p>
          </div>
        )}
        {p99 && (
          <div>
            <p className="text-xs text-gray-500">P99</p>
            <p className="text-lg font-bold text-gray-700">{p99}</p>
            <p className="text-xs text-gray-400">ms</p>
          </div>
        )}
      </div>
    </div>
  );
}

// Assessment Badge Component
function AssessmentBadge({
  label,
  status,
}: {
  label: string;
  status: string;
}) {
  return (
    <div className="flex items-center justify-between p-3 bg-gray-50 rounded-lg">
      <span className="text-sm text-gray-600">{label}</span>
      <span
        className={`px-3 py-1 rounded-full text-xs font-semibold text-white ${
          statusColors[status] || "bg-gray-500"
        }`}
      >
        {status.replace(/_/g, " ")}
      </span>
    </div>
  );
}

// Error Distribution Component
function ErrorDistribution({ errors }: { errors: ErrorMetrics | null }) {
  if (!errors) return null;

  const total =
    errors.totalFailed + errors.totalRetried + errors.totalPermanentFailed;

  if (total === 0) {
    return (
      <div className="text-center text-gray-500 py-8">
        <CheckCircle className="h-12 w-12 mx-auto mb-2 text-emerald-500" />
        <p>No errors recorded</p>
      </div>
    );
  }

  const errorTypes = Object.entries(errors.byType || {});
  const colors: Record<string, string> = {
    PERMANENT: "bg-red-500",
    TRANSIENT: "bg-yellow-500",
    RATE_LIMITED: "bg-orange-500",
    MAX_RETRIES_EXCEEDED: "bg-purple-500",
    UNKNOWN: "bg-gray-500",
  };

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-3 gap-4 text-center">
        <div className="p-3 bg-red-50 rounded-lg">
          <p className="text-2xl font-bold text-red-600">{errors.totalFailed}</p>
          <p className="text-xs text-gray-500">Failed</p>
        </div>
        <div className="p-3 bg-yellow-50 rounded-lg">
          <p className="text-2xl font-bold text-yellow-600">
            {errors.totalRetried}
          </p>
          <p className="text-xs text-gray-500">Retried</p>
        </div>
        <div className="p-3 bg-purple-50 rounded-lg">
          <p className="text-2xl font-bold text-purple-600">
            {errors.totalPermanentFailed}
          </p>
          <p className="text-xs text-gray-500">Permanent</p>
        </div>
      </div>

      {errorTypes.length > 0 && (
        <div className="space-y-2">
          <p className="text-sm font-medium text-gray-700">By Error Type</p>
          {errorTypes.map(([type, count]) => (
            <div key={type}>
              <div className="flex justify-between text-xs mb-1">
                <span className="text-gray-600">{type}</span>
                <span className="text-gray-500">{count}</span>
              </div>
              <ProgressBar
                value={count}
                max={Math.max(...Object.values(errors.byType))}
                color={colors[type] || "bg-gray-500"}
                showPercentage={false}
              />
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

export default function MetricsPage() {
  const [dashboard, setDashboard] = useState<PerformanceDashboard | null>(null);
  const [benchmark, setBenchmark] = useState<BenchmarkReport | null>(null);
  const [errors, setErrors] = useState<ErrorMetrics | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [autoRefresh, setAutoRefresh] = useState(true);
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null);

  const fetchData = useCallback(async () => {
    try {
      const [dashboardData, benchmarkData, errorsData] = await Promise.all([
        metricsService.getDashboard(),
        metricsService.getBenchmark(),
        metricsService.getErrors(),
      ]);
      setDashboard(dashboardData);
      setBenchmark(benchmarkData);
      setErrors(errorsData);
      setLastUpdated(new Date());
      setError(null);
    } catch (err) {
      setError("Failed to load metrics. Make sure the backend is running.");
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

  if (loading) {
    return (
      <div className="flex h-screen items-center justify-center">
        <div className="text-center">
          <Spinner size="lg" />
          <p className="mt-4 text-gray-500">Loading metrics...</p>
        </div>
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

  const emails = dashboard?.emails;
  const jvm = dashboard?.jvm;
  const queue = dashboard?.queue;

  return (
    <div>
      <Header
        title="Performance Metrics"
        description="Real-time system performance monitoring and benchmarks"
      />

      <div className="p-6 space-y-6">
        {/* Controls */}
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-4">
            <Badge
              variant={autoRefresh ? "default" : "secondary"}
              className={`flex items-center gap-1 ${
                autoRefresh ? "bg-emerald-500" : ""
              }`}
            >
              <Activity className="h-3 w-3" />
              {autoRefresh ? "Live" : "Paused"}
            </Badge>
            {lastUpdated && (
              <span className="text-sm text-gray-500">
                Updated: {lastUpdated.toLocaleTimeString()}
              </span>
            )}
            {benchmark?.systemUptime && (
              <span className="text-sm text-gray-400">
                Uptime: {benchmark.systemUptime}
              </span>
            )}
          </div>
          <div className="flex items-center gap-2">
            <Button
              variant="outline"
              size="sm"
              onClick={() => setAutoRefresh(!autoRefresh)}
            >
              {autoRefresh ? "Pause" : "Resume"}
            </Button>
            <Button variant="outline" size="sm" onClick={fetchData}>
              <RefreshCw className="h-4 w-4 mr-1" />
              Refresh
            </Button>
          </div>
        </div>

        {/* Assessment Summary */}
        {benchmark?.assessment && (
          <Card className="border-2 border-blue-100 bg-blue-50/50">
            <CardContent className="p-4">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-3">
                  <div
                    className={`p-2 rounded-full ${
                      statusColors[benchmark.assessment.overallStatus]
                    }`}
                  >
                    <TrendingUp className="h-5 w-5 text-white" />
                  </div>
                  <div>
                    <p className="text-sm text-gray-500">System Status</p>
                    <p
                      className={`text-xl font-bold ${
                        statusTextColors[benchmark.assessment.overallStatus]
                      }`}
                    >
                      {benchmark.assessment.overallStatus.replace(/_/g, " ")}
                    </p>
                  </div>
                </div>
                <div className="flex gap-6">
                  <div className="text-center">
                    <p className="text-xs text-gray-500">Latency</p>
                    <p
                      className={`font-semibold ${
                        statusTextColors[benchmark.assessment.latencyStatus]
                      }`}
                    >
                      {benchmark.assessment.latencyStatus}
                    </p>
                  </div>
                  <div className="text-center">
                    <p className="text-xs text-gray-500">Throughput</p>
                    <p
                      className={`font-semibold ${
                        statusTextColors[benchmark.assessment.throughputStatus]
                      }`}
                    >
                      {benchmark.assessment.throughputStatus}
                    </p>
                  </div>
                  <div className="text-center">
                    <p className="text-xs text-gray-500">Success Rate</p>
                    <p className="font-semibold text-emerald-600">
                      {benchmark.reliability?.successRate || "0%"}
                    </p>
                  </div>
                </div>
              </div>
            </CardContent>
          </Card>
        )}

        {/* Main Stats */}
        <div className="grid grid-cols-2 md:grid-cols-4 lg:grid-cols-6 gap-4">
          <StatCard
            title="Emails Sent"
            value={formatNumber(emails?.totalSent || 0)}
            icon={Mail}
            color="bg-emerald-500"
            subValue={`${benchmark?.throughput?.emailsSentPerSecond || "0"}/sec`}
          />
          <StatCard
            title="Failed"
            value={formatNumber(emails?.totalFailed || 0)}
            icon={AlertTriangle}
            color="bg-red-500"
          />
          <StatCard
            title="Retried"
            value={formatNumber(emails?.totalRetried || 0)}
            icon={RefreshCw}
            color="bg-yellow-500"
          />
          <StatCard
            title="Queue Depth"
            value={formatNumber(emails?.currentQueueDepth || 0)}
            icon={Layers}
            color="bg-blue-500"
          />
          <StatCard
            title="Active Workers"
            value={emails?.activeWorkers || 0}
            icon={Users}
            color="bg-purple-500"
          />
          <StatCard
            title="Success Rate"
            value={`${(emails?.successRate || 0).toFixed(1)}%`}
            icon={CheckCircle}
            color="bg-teal-500"
          />
        </div>

        {/* Throughput & Latency */}
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          {/* Throughput */}
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <Zap className="h-5 w-5 text-yellow-500" />
                Throughput
              </CardTitle>
            </CardHeader>
            <CardContent>
              <div className="grid grid-cols-3 gap-4 text-center">
                <div className="p-4 bg-gradient-to-br from-emerald-50 to-emerald-100 rounded-lg">
                  <p className="text-3xl font-bold text-emerald-600">
                    {benchmark?.throughput?.emailsSentPerSecond || "0"}
                  </p>
                  <p className="text-sm text-gray-500">emails/sec</p>
                </div>
                <div className="p-4 bg-gradient-to-br from-blue-50 to-blue-100 rounded-lg">
                  <p className="text-3xl font-bold text-blue-600">
                    {benchmark?.throughput?.emailsSentPerMinute || "0"}
                  </p>
                  <p className="text-sm text-gray-500">emails/min</p>
                </div>
                <div className="p-4 bg-gradient-to-br from-purple-50 to-purple-100 rounded-lg">
                  <p className="text-3xl font-bold text-purple-600">
                    {benchmark?.throughput?.peakThroughput || "0"}
                  </p>
                  <p className="text-sm text-gray-500">peak/sec</p>
                </div>
              </div>

              <div className="mt-6 space-y-3">
                <div className="flex justify-between text-sm">
                  <span className="text-gray-500">Total Fanout</span>
                  <span className="font-medium">
                    {formatNumber(emails?.totalFanout || 0)}
                  </span>
                </div>
                <div className="flex justify-between text-sm">
                  <span className="text-gray-500">DB Queries</span>
                  <span className="font-medium">
                    {formatNumber(emails?.totalDbQueries || 0)}
                  </span>
                </div>
              </div>
            </CardContent>
          </Card>

          {/* Latency */}
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <Timer className="h-5 w-5 text-blue-500" />
                Latency (ms)
              </CardTitle>
            </CardHeader>
            <CardContent>
              <div className="grid grid-cols-2 gap-4">
                <LatencyCard
                  title="SMTP Send"
                  avg={benchmark?.latency?.smtp_avg_ms || "0"}
                  p95={benchmark?.latency?.smtp_p95_ms}
                  p99={benchmark?.latency?.smtp_p99_ms}
                  icon={Mail}
                />
                <LatencyCard
                  title="Queue Wait"
                  avg={benchmark?.latency?.queue_wait_avg_ms || "0"}
                  p95={benchmark?.latency?.queue_wait_p95_ms}
                  icon={Clock}
                />
                <LatencyCard
                  title="End-to-End"
                  avg={benchmark?.latency?.end_to_end_avg_ms || "0"}
                  p95={benchmark?.latency?.end_to_end_p95_ms}
                  icon={TrendingUp}
                />
                <LatencyCard
                  title="DB Query"
                  avg={benchmark?.latency?.db_query_avg_ms || "0"}
                  icon={Database}
                />
              </div>
            </CardContent>
          </Card>
        </div>

        {/* Errors & Resources */}
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          {/* Error Distribution */}
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <AlertCircle className="h-5 w-5 text-red-500" />
                Error Distribution
              </CardTitle>
            </CardHeader>
            <CardContent>
              <ErrorDistribution errors={errors} />
            </CardContent>
          </Card>

          {/* System Resources */}
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <Server className="h-5 w-5 text-gray-500" />
                System Resources
              </CardTitle>
            </CardHeader>
            <CardContent>
              <div className="space-y-4">
                {/* Memory */}
                <div>
                  <div className="flex justify-between text-sm mb-1">
                    <span className="flex items-center gap-1 text-gray-600">
                      <HardDrive className="h-4 w-4" />
                      Heap Memory
                    </span>
                    <span className="text-gray-500">
                      {jvm?.heapUsedMB || 0} / {jvm?.heapMaxMB || 0} MB
                    </span>
                  </div>
                  <ProgressBar
                    value={jvm?.heapUsedMB || 0}
                    max={jvm?.heapMaxMB || 1}
                    color={
                      (jvm?.heapUsedMB || 0) / (jvm?.heapMaxMB || 1) > 0.8
                        ? "bg-red-500"
                        : "bg-blue-500"
                    }
                    showPercentage={false}
                  />
                </div>

                {/* Threads */}
                <div>
                  <div className="flex justify-between text-sm mb-1">
                    <span className="flex items-center gap-1 text-gray-600">
                      <Cpu className="h-4 w-4" />
                      Threads
                    </span>
                    <span className="text-gray-500">
                      {jvm?.threadCount || 0} (peak: {jvm?.peakThreadCount || 0})
                    </span>
                  </div>
                  <ProgressBar
                    value={jvm?.threadCount || 0}
                    max={jvm?.peakThreadCount || 100}
                    color="bg-purple-500"
                    showPercentage={false}
                  />
                </div>

                {/* DB Connections */}
                <div>
                  <div className="flex justify-between text-sm mb-1">
                    <span className="flex items-center gap-1 text-gray-600">
                      <Database className="h-4 w-4" />
                      DB Connections
                    </span>
                    <span className="text-gray-500">
                      {dashboard?.connectionPool?.activeConnections || 0} active /{" "}
                      {dashboard?.connectionPool?.maxConnections || 10} max
                    </span>
                  </div>
                  <ProgressBar
                    value={dashboard?.connectionPool?.activeConnections || 0}
                    max={dashboard?.connectionPool?.maxConnections || 10}
                    color="bg-emerald-500"
                    showPercentage={false}
                  />
                </div>

                {/* Queue Stats */}
                <div className="grid grid-cols-2 gap-4 mt-4 pt-4 border-t">
                  <div className="text-center p-3 bg-gray-50 rounded-lg">
                    <p className="text-xl font-bold text-gray-700">
                      {formatNumber(queue?.totalEnqueued || 0)}
                    </p>
                    <p className="text-xs text-gray-500">Total Enqueued</p>
                  </div>
                  <div className="text-center p-3 bg-gray-50 rounded-lg">
                    <p className="text-xl font-bold text-gray-700">
                      {queue?.currentDepth || 0}
                    </p>
                    <p className="text-xs text-gray-500">Current Depth</p>
                  </div>
                </div>
              </div>
            </CardContent>
          </Card>
        </div>

        {/* System Info Footer */}
        <Card>
          <CardContent className="p-4">
            <div className="flex flex-wrap items-center justify-between text-sm text-gray-500 gap-4">
              <div className="flex items-center gap-2">
                <Clock className="h-4 w-4" />
                <span>Report: {benchmark?.reportGeneratedAt || "N/A"}</span>
              </div>
              <div className="flex items-center gap-4">
                <span>Java: {dashboard?.system?.javaVersion || "N/A"}</span>
                <span>CPUs: {dashboard?.system?.availableProcessors || "N/A"}</span>
                <span>Uptime: {dashboard?.system?.uptime || "N/A"}</span>
              </div>
            </div>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
