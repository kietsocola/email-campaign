"use client";

import { useEffect, useState } from "react";
import {
  Send,
  Users,
  Mail,
  TrendingUp,
  AlertCircle,
  CheckCircle,
} from "lucide-react";
import { Header } from "@/components/layout/header";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { dashboardService } from "@/services/dashboard-service";
import { DashboardStats } from "@/types";
import { formatNumber, formatPercentage } from "@/lib/utils";
import { Spinner } from "@/components/ui/spinner";

function StatCard({
  title,
  value,
  icon: Icon,
  color,
  subValue,
}: {
  title: string;
  value: string;
  icon: React.ElementType;
  color: string;
  subValue?: string;
}) {
  return (
    <Card className="card-hover">
      <CardContent className="p-6">
        <div className="flex items-center justify-between">
          <div>
            <p className="text-sm font-medium text-gray-500">{title}</p>
            <p className="text-2xl font-bold text-gray-900 mt-1">{value}</p>
            {subValue && (
              <p className="text-sm text-gray-500 mt-1">{subValue}</p>
            )}
          </div>
          <div className={`p-3 rounded-full ${color}`}>
            <Icon className="h-6 w-6 text-white" />
          </div>
        </div>
      </CardContent>
    </Card>
  );
}

export default function DashboardPage() {
  const [stats, setStats] = useState<DashboardStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const fetchStats = async () => {
      try {
        const data = await dashboardService.getStats();
        setStats(data);
      } catch (err) {
        setError("Failed to load dashboard stats");
        console.error(err);
      } finally {
        setLoading(false);
      }
    };

    fetchStats();
  }, []);

  if (loading) {
    return (
      <div className="flex h-screen items-center justify-center">
        <Spinner size="lg" />
      </div>
    );
  }

  if (error) {
    return (
      <div className="flex h-screen items-center justify-center text-red-500">
        {error}
      </div>
    );
  }

  return (
    <div>
      <Header
        title="Dashboard"
        description="Welcome back! Here's an overview of your email campaigns."
      />

      <div className="p-6">
        {/* Stats Grid */}
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6 gap-4 mb-8">
          <StatCard
            title="Total Campaigns"
            value={formatNumber(stats?.totalCampaigns || 0)}
            icon={Send}
            color="bg-blue-500"
          />
          <StatCard
            title="Active Campaigns"
            value={formatNumber(stats?.activeCampaigns || 0)}
            icon={TrendingUp}
            color="bg-violet-500"
          />
          <StatCard
            title="Total Recipients"
            value={formatNumber(stats?.totalRecipients || 0)}
            icon={Users}
            color="bg-cyan-500"
          />
          <StatCard
            title="Emails Sent"
            value={formatNumber(stats?.totalEmailsSent || 0)}
            icon={CheckCircle}
            color="bg-emerald-500"
          />
          <StatCard
            title="Emails Failed"
            value={formatNumber(stats?.totalEmailsFailed || 0)}
            icon={AlertCircle}
            color="bg-red-500"
          />
          <StatCard
            title="Success Rate"
            value={formatPercentage(stats?.overallSuccessRate || 0)}
            icon={Mail}
            color="bg-amber-500"
          />
        </div>

        {/* Quick Actions & Recent Activity */}
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          {/* Quick Actions */}
          <Card>
            <CardHeader>
              <CardTitle>Quick Actions</CardTitle>
            </CardHeader>
            <CardContent className="space-y-3">
              <a
                href="/campaigns/create"
                className="flex items-center gap-3 p-3 rounded-lg border border-gray-200 hover:bg-gray-50 transition-colors"
              >
                <div className="p-2 bg-blue-100 rounded-lg">
                  <Send className="h-5 w-5 text-blue-600" />
                </div>
                <div>
                  <p className="font-medium text-gray-900">Create Campaign</p>
                  <p className="text-sm text-gray-500">
                    Start a new email campaign
                  </p>
                </div>
              </a>
              <a
                href="/recipients"
                className="flex items-center gap-3 p-3 rounded-lg border border-gray-200 hover:bg-gray-50 transition-colors"
              >
                <div className="p-2 bg-cyan-100 rounded-lg">
                  <Users className="h-5 w-5 text-cyan-600" />
                </div>
                <div>
                  <p className="font-medium text-gray-900">Manage Recipients</p>
                  <p className="text-sm text-gray-500">
                    Add or import recipients
                  </p>
                </div>
              </a>
              <a
                href="/templates"
                className="flex items-center gap-3 p-3 rounded-lg border border-gray-200 hover:bg-gray-50 transition-colors"
              >
                <div className="p-2 bg-violet-100 rounded-lg">
                  <Mail className="h-5 w-5 text-violet-600" />
                </div>
                <div>
                  <p className="font-medium text-gray-900">Email Templates</p>
                  <p className="text-sm text-gray-500">
                    Create or edit templates
                  </p>
                </div>
              </a>
            </CardContent>
          </Card>

          {/* Tips */}
          <Card>
            <CardHeader>
              <CardTitle>Tips for Better Campaigns</CardTitle>
            </CardHeader>
            <CardContent>
              <ul className="space-y-3">
                <li className="flex items-start gap-2">
                  <CheckCircle className="h-5 w-5 text-emerald-500 mt-0.5 flex-shrink-0" />
                  <span className="text-sm text-gray-600">
                    Personalize your emails with recipient names using{" "}
                    <code className="px-1 bg-gray-100 rounded">{"{{firstName}}"}</code>
                  </span>
                </li>
                <li className="flex items-start gap-2">
                  <CheckCircle className="h-5 w-5 text-emerald-500 mt-0.5 flex-shrink-0" />
                  <span className="text-sm text-gray-600">
                    Test your campaigns with a small group before sending to all
                    recipients
                  </span>
                </li>
                <li className="flex items-start gap-2">
                  <CheckCircle className="h-5 w-5 text-emerald-500 mt-0.5 flex-shrink-0" />
                  <span className="text-sm text-gray-600">
                    Monitor your email logs to track delivery and identify issues
                  </span>
                </li>
                <li className="flex items-start gap-2">
                  <CheckCircle className="h-5 w-5 text-emerald-500 mt-0.5 flex-shrink-0" />
                  <span className="text-sm text-gray-600">
                    Use tags to organize recipients for targeted campaigns
                  </span>
                </li>
              </ul>
            </CardContent>
          </Card>
        </div>
      </div>
    </div>
  );
}
