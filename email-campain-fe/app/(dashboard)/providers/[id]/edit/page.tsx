"use client";

import { useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { ArrowLeft } from "lucide-react";
import { Header } from "@/components/layout/header";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { Select } from "@/components/ui/select";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Spinner } from "@/components/ui/spinner";
import { providerService } from "@/services/provider-service";
import { EmailProvider } from "@/types";

const updateProviderSchema = z.object({
  name: z.string().min(1, "Provider name is required"),
  description: z.string().optional(),
  type: z.enum(["SMTP", "SENDGRID", "MAILGUN", "AWS_SES"]),
  host: z.string().optional(),
  port: z.number().optional(),
  username: z.string().optional(),
  password: z.string().optional(),
  apiKey: z.string().optional(),
  fromEmail: z.string().email("Invalid email").optional().or(z.literal("")),
  fromName: z.string().optional(),
  tlsEnabled: z.boolean().optional(),
  priority: z.number().min(1).max(100).optional(),
  dailyLimit: z.number().min(1).optional(),
  hourlyLimit: z.number().min(1).optional(),
  perMinuteLimit: z.number().min(1).optional(),
  isActive: z.boolean().optional(),
});

type UpdateProviderFormData = z.infer<typeof updateProviderSchema>;

const providerOptions = [
  { value: "SMTP", label: "SMTP" },
  { value: "SENDGRID", label: "SendGrid" },
  { value: "MAILGUN", label: "Mailgun" },
  { value: "AWS_SES", label: "AWS SES" },
];

export default function EditProviderPage() {
  const params = useParams();
  const router = useRouter();
  const providerId = Number(params.id);

  const [provider, setProvider] = useState<EmailProvider | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    watch,
    formState: { errors, isSubmitting },
  } = useForm<UpdateProviderFormData>({
    resolver: zodResolver(updateProviderSchema),
  });

  const providerType = watch("type");

  useEffect(() => {
    const fetchProvider = async () => {
      try {
        const data = await providerService.getById(providerId);
        setProvider(data);
        reset({
          name: data.name,
          description: data.description || "",
          type: data.type as "SMTP" | "SENDGRID" | "MAILGUN" | "AWS_SES",
          host: data.host || "",
          port: data.port || 587,
          username: data.username || "",
          password: "",
          apiKey: "",
          fromEmail: data.fromEmail || "",
          fromName: data.fromName || "",
          tlsEnabled: data.tlsEnabled,
          priority: data.priority,
          dailyLimit: data.dailyLimit,
          hourlyLimit: data.hourlyLimit,
          perMinuteLimit: data.perMinuteLimit,
          isActive: data.isActive,
        });
      } catch (error) {
        console.error("Failed to fetch provider:", error);
      } finally {
        setLoading(false);
      }
    };
    fetchProvider();
  }, [providerId, reset]);

  const onSubmit = async (data: UpdateProviderFormData) => {
    try {
      setError(null);

      const updateData: Record<string, unknown> = {
        name: data.name,
        description: data.description,
        type: data.type,
        fromEmail: data.fromEmail || undefined,
        fromName: data.fromName,
        tlsEnabled: data.tlsEnabled,
        priority: data.priority,
        dailyLimit: data.dailyLimit,
        hourlyLimit: data.hourlyLimit,
        perMinuteLimit: data.perMinuteLimit,
        isActive: data.isActive,
      };

      if (data.type === "SMTP") {
        updateData.host = data.host;
        updateData.port = data.port;
        updateData.username = data.username;
        if (data.password) {
          updateData.password = data.password;
        }
      } else {
        if (data.apiKey) {
          updateData.apiKey = data.apiKey;
        }
      }

      await providerService.update(providerId, updateData);
      router.push(`/providers/${providerId}`);
    } catch (err: unknown) {
      const error = err as { response?: { data?: { message?: string } } };
      setError(error.response?.data?.message || "Failed to update provider");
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

  return (
    <div>
      <Header
        title="Edit Provider"
        description={`Editing: ${provider.name}`}
        actions={
          <Button variant="outline" onClick={() => router.back()}>
            <ArrowLeft className="h-4 w-4 mr-2" />
            Back
          </Button>
        }
      />

      <div className="p-6 max-w-2xl">
        <form onSubmit={handleSubmit(onSubmit)} className="space-y-6">
          {error && (
            <div className="p-4 text-red-600 bg-red-50 border border-red-200 rounded-lg">
              {error}
            </div>
          )}

          {/* Basic Info */}
          <Card>
            <CardHeader>
              <CardTitle>Provider Details</CardTitle>
            </CardHeader>
            <CardContent className="space-y-4">
              <div className="grid grid-cols-2 gap-4">
                <div className="space-y-2">
                  <Label htmlFor="name" required>
                    Provider Name
                  </Label>
                  <Input
                    id="name"
                    error={errors.name?.message}
                    {...register("name")}
                  />
                </div>
                <div className="space-y-2">
                  <Label htmlFor="type" required>
                    Provider Type
                  </Label>
                  <Select id="type" options={providerOptions} {...register("type")} />
                </div>
              </div>

              <div className="space-y-2">
                <Label htmlFor="description">Description</Label>
                <Textarea
                  id="description"
                  rows={2}
                  {...register("description")}
                />
              </div>

              <div className="flex items-center gap-2">
                <input
                  type="checkbox"
                  id="isActive"
                  className="h-4 w-4 rounded border-gray-300 text-blue-600"
                  {...register("isActive")}
                />
                <Label htmlFor="isActive">Active</Label>
              </div>
            </CardContent>
          </Card>

          {/* Connection Settings */}
          <Card>
            <CardHeader>
              <CardTitle>Connection Settings</CardTitle>
            </CardHeader>
            <CardContent className="space-y-4">
              {providerType === "SMTP" ? (
                <>
                  <div className="grid grid-cols-2 gap-4">
                    <div className="space-y-2">
                      <Label htmlFor="host">SMTP Host</Label>
                      <Input
                        id="host"
                        placeholder="smtp.example.com"
                        {...register("host")}
                      />
                    </div>
                    <div className="space-y-2">
                      <Label htmlFor="port">Port</Label>
                      <Input
                        id="port"
                        type="number"
                        {...register("port", { valueAsNumber: true })}
                      />
                    </div>
                  </div>
                  <div className="grid grid-cols-2 gap-4">
                    <div className="space-y-2">
                      <Label htmlFor="username">Username</Label>
                      <Input id="username" {...register("username")} />
                    </div>
                    <div className="space-y-2">
                      <Label htmlFor="password">Password</Label>
                      <Input
                        id="password"
                        type="password"
                        placeholder="Leave blank to keep current"
                        {...register("password")}
                      />
                    </div>
                  </div>
                  <div className="flex items-center gap-2">
                    <input
                      type="checkbox"
                      id="tlsEnabled"
                      className="h-4 w-4 rounded border-gray-300 text-blue-600"
                      {...register("tlsEnabled")}
                    />
                    <Label htmlFor="tlsEnabled">Enable TLS</Label>
                  </div>
                </>
              ) : (
                <div className="space-y-2">
                  <Label htmlFor="apiKey">API Key</Label>
                  <Input
                    id="apiKey"
                    type="password"
                    placeholder="Leave blank to keep current"
                    {...register("apiKey")}
                  />
                </div>
              )}
            </CardContent>
          </Card>

          {/* Sender Settings */}
          <Card>
            <CardHeader>
              <CardTitle>Sender Settings</CardTitle>
            </CardHeader>
            <CardContent className="space-y-4">
              <div className="grid grid-cols-2 gap-4">
                <div className="space-y-2">
                  <Label htmlFor="fromEmail">From Email</Label>
                  <Input
                    id="fromEmail"
                    type="email"
                    placeholder="noreply@example.com"
                    error={errors.fromEmail?.message}
                    {...register("fromEmail")}
                  />
                </div>
                <div className="space-y-2">
                  <Label htmlFor="fromName">From Name</Label>
                  <Input
                    id="fromName"
                    placeholder="Your Company"
                    {...register("fromName")}
                  />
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
                <div className="space-y-2">
                  <Label htmlFor="dailyLimit">Daily Limit</Label>
                  <Input
                    id="dailyLimit"
                    type="number"
                    {...register("dailyLimit", { valueAsNumber: true })}
                  />
                </div>
                <div className="space-y-2">
                  <Label htmlFor="hourlyLimit">Hourly Limit</Label>
                  <Input
                    id="hourlyLimit"
                    type="number"
                    {...register("hourlyLimit", { valueAsNumber: true })}
                  />
                </div>
                <div className="space-y-2">
                  <Label htmlFor="perMinuteLimit">Per Minute Limit</Label>
                  <Input
                    id="perMinuteLimit"
                    type="number"
                    {...register("perMinuteLimit", { valueAsNumber: true })}
                  />
                </div>
              </div>
            </CardContent>
          </Card>

          {/* Priority */}
          <Card>
            <CardHeader>
              <CardTitle>Priority</CardTitle>
            </CardHeader>
            <CardContent>
              <div className="space-y-2">
                <Label htmlFor="priority">Priority (1-100)</Label>
                <Input
                  id="priority"
                  type="number"
                  min={1}
                  max={100}
                  {...register("priority", { valueAsNumber: true })}
                />
                <p className="text-xs text-gray-500">
                  Lower number = higher priority. Provider with lowest priority will be used first.
                </p>
              </div>
            </CardContent>
          </Card>

          <div className="flex justify-end gap-4">
            <Button type="button" variant="outline" onClick={() => router.back()}>
              Cancel
            </Button>
            <Button type="submit" isLoading={isSubmitting}>
              Save Changes
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
}
