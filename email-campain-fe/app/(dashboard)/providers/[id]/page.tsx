"use client";

import { useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import Link from "next/link";
import { ArrowLeft, Pencil, Star, TestTube, Server, Settings, Clock, CheckCircle, XCircle, Loader2 } from "lucide-react";
import { Header } from "@/components/layout/header";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { providerService } from "@/services/provider-service";
import { EmailProvider } from "@/types";
import { formatDateTime, formatNumber } from "@/lib/utils";

export default function ProviderDetailPage() {
  const params = useParams();
  const router = useRouter();
  const providerId = Number(params.id);

  const [provider, setProvider] = useState<EmailProvider | null>(null);
  const [loading, setLoading] = useState(true);
  const [testLoading, setTestLoading] = useState(false);
  const [testResult, setTestResult] = useState<{ success: boolean; message: string } | null>(null);
  const [setDefaultLoading, setSetDefaultLoading] = useState(false);

  useEffect(() => {
    const fetchProvider = async () => {
      try {
        const data = await providerService.getById(providerId);
        setProvider(data);
      } catch (error) {
        console.error("Failed to fetch provider:", error);
      } finally {
        setLoading(false);
      }
    };
    fetchProvider();
  }, [providerId]);

  const handleTest = async () => {
    setTestLoading(true);
    setTestResult(null);
    try {
      await providerService.test(providerId);
      setTestResult({ success: true, message: "Connection test successful!" });
    } catch (error) {
      setTestResult({ success: false, message: "Connection test failed. Please check your configuration." });
    } finally {
      setTestLoading(false);
    }
  };

  const handleSetDefault = async () => {
    setSetDefaultLoading(true);
    try {
      const updated = await providerService.setDefault(providerId);
      setProvider(updated);
    } catch (error) {
      console.error("Failed to set as default:", error);
    } finally {
      setSetDefaultLoading(false);
    }
  };

  const handleDelete = async () => {
    if (confirm("Are you sure you want to delete this provider?")) {
      try {
        await providerService.delete(providerId);
        router.push("/providers");
      } catch (error) {
        console.error("Failed to delete provider:", error);
      }
    }
  };

  if (loading) {
    return (
      <div className="flex h-screen items-center justify-center">
        <Spinner size="lg" />
      </div>
    );
  }

  if (!provider) {
    return (
      <div className="flex h-screen items-center justify-center">
        <p className="text-gray-500">Provider not found</p>
      </div>
    );
  }

  const getProviderTypeColor = (type: string) => {
    switch (type) {
      case "SMTP":
        return "bg-blue-100 text-blue-700";
      case "SENDGRID":
        return "bg-violet-100 text-violet-700";
      case "MAILGUN":
        return "bg-red-100 text-red-700";
      case "AWS_SES":
        return "bg-amber-100 text-amber-700";
      default:
        return "bg-gray-100 text-gray-700";
    }
  };

  return (
    <div>
      <Header
        title={provider.name}
        description={`${provider.type} email provider`}
        actions={
          <div className="flex gap-2">
            {!provider.isDefault && (
              <Button
                variant="outline"
                onClick={handleSetDefault}
                disabled={setDefaultLoading}
              >
                {setDefaultLoading ? (
                  <Loader2 className="h-4 w-4 mr-2 animate-spin" />
                ) : (
                  <Star className="h-4 w-4 mr-2" />
                )}
                Set as Default
              </Button>
            )}
            <Button variant="outline" onClick={handleTest} disabled={testLoading}>
              {testLoading ? (
                <Loader2 className="h-4 w-4 mr-2 animate-spin" />
              ) : (
                <TestTube className="h-4 w-4 mr-2" />
              )}
              Test Connection
            </Button>
            <Link href={`/providers/${providerId}/edit`}>
              <Button variant="outline">
                <Pencil className="h-4 w-4 mr-2" />
                Edit
              </Button>
            </Link>
            <Button variant="destructive" onClick={handleDelete}>
              Delete
            </Button>
            <Button variant="outline" onClick={() => router.back()}>
              <ArrowLeft className="h-4 w-4 mr-2" />
              Back
            </Button>
          </div>
        }
      />

      <div className="p-6">
        {/* Test Result Alert */}
        {testResult && (
          <div
            className={`mb-6 p-4 rounded-lg flex items-center gap-2 ${
              testResult.success
                ? "bg-emerald-50 text-emerald-700 border border-emerald-200"
                : "bg-red-50 text-red-700 border border-red-200"
            }`}
          >
            {testResult.success ? (
              <CheckCircle className="h-5 w-5" />
            ) : (
              <XCircle className="h-5 w-5" />
            )}
            {testResult.message}
          </div>
        )}

        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          {/* Main Info */}
          <div className="lg:col-span-2 space-y-6">
            {/* Provider Info Card */}
            <Card>
              <CardHeader>
                <CardTitle className="flex items-center justify-between">
                  Provider Details
                  <div className="flex gap-2">
                    {provider.isDefault && (
                      <Badge className="bg-amber-100 text-amber-700">
                        <Star className="h-3 w-3 mr-1 fill-current" />
                        Default
                      </Badge>
                    )}
                    <Badge variant={provider.isActive ? "success" : "default"}>
                      {provider.isActive ? "Active" : "Inactive"}
                    </Badge>
                  </div>
                </CardTitle>
              </CardHeader>
              <CardContent className="space-y-4">
                <div className="grid grid-cols-2 gap-4">
                  <div className="flex items-center gap-3">
                    <div className="p-2 bg-blue-100 rounded-lg">
                      <Server className="h-5 w-5 text-blue-600" />
                    </div>
                    <div>
                      <p className="text-sm text-gray-500">Provider Type</p>
                      <Badge className={getProviderTypeColor(provider.type)}>
                        {provider.type}
                      </Badge>
                    </div>
                  </div>

                  <div>
                    <p className="text-sm text-gray-500">Priority</p>
                    <p className="font-medium">{provider.priority}</p>
                  </div>
                </div>

                {provider.description && (
                  <div className="pt-4 border-t">
                    <p className="text-sm text-gray-500">Description</p>
                    <p className="font-medium">{provider.description}</p>
                  </div>
                )}
              </CardContent>
            </Card>

            {/* Connection Settings */}
            <Card>
              <CardHeader>
                <CardTitle className="flex items-center gap-2">
                  <Settings className="h-5 w-5" />
                  Connection Settings
                </CardTitle>
              </CardHeader>
              <CardContent>
                <div className="grid grid-cols-2 gap-4">
                  {provider.host && (
                    <div>
                      <p className="text-sm text-gray-500">Host</p>
                      <p className="font-medium font-mono text-sm">{provider.host}</p>
                    </div>
                  )}
                  {provider.port && (
                    <div>
                      <p className="text-sm text-gray-500">Port</p>
                      <p className="font-medium">{provider.port}</p>
                    </div>
                  )}
                  {provider.username && (
                    <div>
                      <p className="text-sm text-gray-500">Username</p>
                      <p className="font-medium font-mono text-sm">{provider.username}</p>
                    </div>
                  )}
                  {provider.fromEmail && (
                    <div>
                      <p className="text-sm text-gray-500">From Email</p>
                      <p className="font-medium">{provider.fromEmail}</p>
                    </div>
                  )}
                  {provider.fromName && (
                    <div>
                      <p className="text-sm text-gray-500">From Name</p>
                      <p className="font-medium">{provider.fromName}</p>
                    </div>
                  )}
                  <div>
                    <p className="text-sm text-gray-500">TLS Enabled</p>
                    <Badge variant={provider.tlsEnabled ? "success" : "default"}>
                      {provider.tlsEnabled ? "Yes" : "No"}
                    </Badge>
                  </div>
                </div>
              </CardContent>
            </Card>

            {/* Rate Limits */}
            <Card>
              <CardHeader>
                <CardTitle>Rate Limits</CardTitle>
              </CardHeader>
              <CardContent>
                <div className="grid grid-cols-3 gap-4">
                  <div>
                    <p className="text-sm text-gray-500">Daily Limit</p>
                    <p className="font-medium">{formatNumber(provider.dailyLimit)}</p>
                  </div>
                  <div>
                    <p className="text-sm text-gray-500">Hourly Limit</p>
                    <p className="font-medium">{formatNumber(provider.hourlyLimit)}</p>
                  </div>
                  <div>
                    <p className="text-sm text-gray-500">Per Minute Limit</p>
                    <p className="font-medium">{formatNumber(provider.perMinuteLimit)}</p>
                  </div>
                </div>
              </CardContent>
            </Card>
          </div>

          {/* Sidebar */}
          <div className="space-y-6">
            {/* Usage Stats */}
            <Card>
              <CardHeader>
                <CardTitle>Usage Statistics</CardTitle>
              </CardHeader>
              <CardContent className="space-y-4">
                <div className="flex items-center justify-between">
                  <span className="text-sm text-gray-500">Total Sent</span>
                  <span className="font-bold text-lg">{formatNumber(provider.sentCount)}</span>
                </div>
                <div className="flex items-center justify-between">
                  <span className="text-sm text-gray-500">Failed</span>
                  <span className="font-bold text-lg text-red-600">{formatNumber(provider.failedCount)}</span>
                </div>
                {provider.sentCount > 0 && (
                  <div className="pt-2 border-t">
                    <div className="flex items-center justify-between">
                      <span className="text-sm text-gray-500">Success Rate</span>
                      <Badge
                        variant={
                          ((provider.sentCount - provider.failedCount) / provider.sentCount) * 100 >= 90
                            ? "success"
                            : "warning"
                        }
                      >
                        {(((provider.sentCount - provider.failedCount) / provider.sentCount) * 100).toFixed(1)}%
                      </Badge>
                    </div>
                  </div>
                )}
              </CardContent>
            </Card>

            {/* Timeline */}
            <Card>
              <CardHeader>
                <CardTitle className="flex items-center gap-2">
                  <Clock className="h-5 w-5" />
                  Timeline
                </CardTitle>
              </CardHeader>
              <CardContent className="space-y-3">
                <div>
                  <p className="text-sm text-gray-500">Created</p>
                  <p className="font-medium">{formatDateTime(provider.createdAt)}</p>
                </div>
                <div>
                  <p className="text-sm text-gray-500">Updated</p>
                  <p className="font-medium">{formatDateTime(provider.updatedAt)}</p>
                </div>
                {provider.lastUsedAt && (
                  <div>
                    <p className="text-sm text-gray-500">Last Used</p>
                    <p className="font-medium">{formatDateTime(provider.lastUsedAt)}</p>
                  </div>
                )}
              </CardContent>
            </Card>
          </div>
        </div>
      </div>
    </div>
  );
}
