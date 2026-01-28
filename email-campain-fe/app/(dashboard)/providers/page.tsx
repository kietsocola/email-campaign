"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { Plus, Server, CheckCircle, XCircle, Star, Trash2, PlayCircle, Pencil, Eye } from "lucide-react";
import { Header } from "@/components/layout/header";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { EmptyState } from "@/components/common/empty-state";
import { Spinner } from "@/components/ui/spinner";
import { providerService } from "@/services/provider-service";
import { EmailProvider, PageResponse } from "@/types";
import { formatDateTime, formatNumber } from "@/lib/utils";

const providerTypeIcons: Record<string, { icon: string; color: string }> = {
  SMTP: { icon: "SMTP", color: "bg-gray-500" },
  MAILGUN: { icon: "MG", color: "bg-red-500" },
  SENDGRID: { icon: "SG", color: "bg-blue-500" },
};

export default function ProvidersPage() {
  const router = useRouter();
  const [providers, setProviders] = useState<PageResponse<EmailProvider> | null>(null);
  const [loading, setLoading] = useState(true);
  const [testing, setTesting] = useState<number | null>(null);

  const fetchProviders = async () => {
    setLoading(true);
    try {
      const data = await providerService.getAll(0, 100);
      setProviders(data);
    } catch (error) {
      console.error("Failed to fetch providers:", error);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchProviders();
  }, []);

  const handleSetDefault = async (id: number) => {
    try {
      await providerService.setDefault(id);
      fetchProviders();
    } catch (error) {
      console.error("Failed to set default provider:", error);
    }
  };

  const handleTest = async (id: number) => {
    setTesting(id);
    try {
      await providerService.test(id);
      alert("Connection test successful!");
      fetchProviders();
    } catch (error) {
      alert("Connection test failed!");
      console.error("Failed to test provider:", error);
    } finally {
      setTesting(null);
    }
  };

  const handleDelete = async (id: number) => {
    if (confirm("Are you sure you want to delete this provider?")) {
      try {
        await providerService.delete(id);
        fetchProviders();
      } catch (error) {
        console.error("Failed to delete provider:", error);
      }
    }
  };

  return (
    <div>
      <Header
        title="Email Providers"
        description="Configure email sending providers"
        actions={
          <Link href="/providers/create">
            <Button>
              <Plus className="h-4 w-4 mr-2" />
              Add Provider
            </Button>
          </Link>
        }
      />

      <div className="p-6">
        {loading ? (
          <div className="flex justify-center py-12">
            <Spinner size="lg" />
          </div>
        ) : providers?.content.length === 0 ? (
          <Card>
            <EmptyState
              icon={Server}
              title="No providers configured"
              description="Add an email provider to start sending emails."
              actionLabel="Add Provider"
              onAction={() => router.push("/providers/create")}
            />
          </Card>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {providers?.content.map((provider) => (
              <Card key={provider.id} className="card-hover">
                <CardHeader className="pb-3">
                  <div className="flex items-start justify-between">
                    <div className="flex items-center gap-3">
                      <div
                        className={`w-12 h-12 rounded-lg flex items-center justify-center text-white font-bold text-sm ${
                          providerTypeIcons[provider.type]?.color || "bg-gray-500"
                        }`}
                      >
                        {providerTypeIcons[provider.type]?.icon || "?"}
                      </div>
                      <div>
                        <CardTitle className="text-base flex items-center gap-2">
                          {provider.name}
                          {provider.isDefault && (
                            <Star className="h-4 w-4 text-amber-500 fill-amber-500" />
                          )}
                        </CardTitle>
                        <p className="text-sm text-gray-500">{provider.type}</p>
                      </div>
                    </div>
                    <Badge variant={provider.isActive ? "success" : "default"}>
                      {provider.isActive ? "Active" : "Inactive"}
                    </Badge>
                  </div>
                </CardHeader>
                <CardContent className="space-y-4">
                  {/* Health Status */}
                  <div className="flex items-center gap-2">
                    {provider.lastHealthCheckStatus === "healthy" ? (
                      <CheckCircle className="h-4 w-4 text-emerald-500" />
                    ) : (
                      <XCircle className="h-4 w-4 text-red-500" />
                    )}
                    <span className="text-sm text-gray-600">
                      {provider.lastHealthCheckStatus || "Not checked"}
                    </span>
                    {provider.lastHealthCheckAt && (
                      <span className="text-xs text-gray-400">
                        ({formatDateTime(provider.lastHealthCheckAt)})
                      </span>
                    )}
                  </div>

                  {/* Rate Limits */}
                  <div className="text-sm text-gray-600 space-y-1">
                    <p>
                      Rate: {formatNumber(provider.rateLimitPerMinute)}/min,{" "}
                      {formatNumber(provider.rateLimitPerHour)}/hr
                    </p>
                    {provider.dailyQuota && (
                      <div>
                        <p>
                          Daily: {formatNumber(provider.dailySentCount)}/
                          {formatNumber(provider.dailyQuota)}
                        </p>
                        <div className="h-1.5 bg-gray-100 rounded-full overflow-hidden mt-1">
                          <div
                            className="h-full bg-blue-500 rounded-full"
                            style={{
                              width: `${Math.min(
                                (provider.dailySentCount / provider.dailyQuota) * 100,
                                100
                              )}%`,
                            }}
                          />
                        </div>
                      </div>
                    )}
                  </div>

                  {/* Actions */}
                  <div className="flex items-center gap-2 pt-3 border-t">
                    <Link href={`/providers/${provider.id}`}>
                      <Button variant="outline" size="sm">
                        <Eye className="h-4 w-4 mr-1" />
                        View
                      </Button>
                    </Link>
                    <Link href={`/providers/${provider.id}/edit`}>
                      <Button variant="outline" size="sm">
                        <Pencil className="h-4 w-4 mr-1" />
                        Edit
                      </Button>
                    </Link>
                    {!provider.isDefault && (
                      <Button
                        variant="outline"
                        size="sm"
                        onClick={() => handleSetDefault(provider.id)}
                      >
                        <Star className="h-4 w-4 mr-1" />
                        Default
                      </Button>
                    )}
                    <Button
                      variant="outline"
                      size="sm"
                      onClick={() => handleTest(provider.id)}
                      disabled={testing === provider.id}
                    >
                      <PlayCircle className="h-4 w-4 mr-1" />
                      {testing === provider.id ? "..." : "Test"}
                    </Button>
                    <Button
                      variant="outline"
                      size="sm"
                      onClick={() => handleDelete(provider.id)}
                    >
                      <Trash2 className="h-4 w-4 text-red-500" />
                    </Button>
                  </div>
                </CardContent>
              </Card>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
