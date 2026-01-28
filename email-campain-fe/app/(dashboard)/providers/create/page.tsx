"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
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
import { providerService } from "@/services/provider-service";
import { ProviderType } from "@/types";

const createProviderSchema = z.object({
  name: z.string().min(1, "Provider name is required"),
  type: z.enum(["SMTP", "MAILGUN", "SENDGRID"]),
  description: z.string().optional(),
  isDefault: z.boolean().optional(),
  priority: z.number().optional(),
  rateLimitPerMinute: z.number().min(1).optional(),
  rateLimitPerHour: z.number().min(1).optional(),
  rateLimitPerDay: z.number().min(1).optional(),
  dailyQuota: z.number().optional(),
  // SMTP config
  smtpHost: z.string().optional(),
  smtpPort: z.number().optional(),
  smtpUsername: z.string().optional(),
  smtpPassword: z.string().optional(),
  smtpUseTls: z.boolean().optional(),
  // Mailgun config
  mailgunApiKey: z.string().optional(),
  mailgunDomain: z.string().optional(),
  mailgunRegion: z.string().optional(),
  // SendGrid config
  sendgridApiKey: z.string().optional(),
});

type CreateProviderFormData = z.infer<typeof createProviderSchema>;

const providerTypes = [
  { value: "SMTP", label: "SMTP Server" },
  { value: "MAILGUN", label: "Mailgun" },
  { value: "SENDGRID", label: "SendGrid" },
];

export default function CreateProviderPage() {
  const router = useRouter();
  const [error, setError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    watch,
    formState: { errors, isSubmitting },
  } = useForm<CreateProviderFormData>({
    resolver: zodResolver(createProviderSchema),
    defaultValues: {
      type: "SMTP",
      rateLimitPerMinute: 100,
      rateLimitPerHour: 1000,
      rateLimitPerDay: 10000,
      smtpPort: 587,
      smtpUseTls: true,
    },
  });

  const selectedType = watch("type");

  const onSubmit = async (data: CreateProviderFormData) => {
    try {
      setError(null);

      let config: Record<string, unknown> = {};

      switch (data.type) {
        case "SMTP":
          config = {
            host: data.smtpHost,
            port: data.smtpPort,
            username: data.smtpUsername,
            password: data.smtpPassword,
            useTls: data.smtpUseTls,
          };
          break;
        case "MAILGUN":
          config = {
            apiKey: data.mailgunApiKey,
            domain: data.mailgunDomain,
            region: data.mailgunRegion || "US",
          };
          break;
        case "SENDGRID":
          config = {
            apiKey: data.sendgridApiKey,
          };
          break;
      }

      await providerService.create({
        name: data.name,
        type: data.type as ProviderType,
        description: data.description,
        config,
        isDefault: data.isDefault,
        priority: data.priority,
        rateLimitPerMinute: data.rateLimitPerMinute,
        rateLimitPerHour: data.rateLimitPerHour,
        rateLimitPerDay: data.rateLimitPerDay,
        dailyQuota: data.dailyQuota,
      });

      router.push("/providers");
    } catch (err: unknown) {
      const error = err as { response?: { data?: { message?: string } } };
      setError(error.response?.data?.message || "Failed to create provider");
    }
  };

  return (
    <div>
      <Header
        title="Add Email Provider"
        description="Configure a new email sending provider"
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
                    placeholder="e.g., Production SMTP"
                    error={errors.name?.message}
                    {...register("name")}
                  />
                </div>
                <div className="space-y-2">
                  <Label htmlFor="type" required>
                    Provider Type
                  </Label>
                  <Select
                    id="type"
                    options={providerTypes}
                    {...register("type")}
                  />
                </div>
              </div>

              <div className="space-y-2">
                <Label htmlFor="description">Description</Label>
                <Textarea
                  id="description"
                  placeholder="Brief description..."
                  rows={2}
                  {...register("description")}
                />
              </div>

              <div className="flex items-center gap-4">
                <label className="flex items-center gap-2">
                  <input
                    type="checkbox"
                    className="h-4 w-4 rounded border-gray-300 text-blue-600"
                    {...register("isDefault")}
                  />
                  <span className="text-sm text-gray-700">Set as default provider</span>
                </label>
              </div>
            </CardContent>
          </Card>

          {/* SMTP Configuration */}
          {selectedType === "SMTP" && (
            <Card>
              <CardHeader>
                <CardTitle>SMTP Configuration</CardTitle>
              </CardHeader>
              <CardContent className="space-y-4">
                <div className="grid grid-cols-2 gap-4">
                  <div className="space-y-2">
                    <Label htmlFor="smtpHost">SMTP Host</Label>
                    <Input
                      id="smtpHost"
                      placeholder="smtp.example.com"
                      {...register("smtpHost")}
                    />
                  </div>
                  <div className="space-y-2">
                    <Label htmlFor="smtpPort">Port</Label>
                    <Input
                      id="smtpPort"
                      type="number"
                      placeholder="587"
                      {...register("smtpPort", { valueAsNumber: true })}
                    />
                  </div>
                </div>
                <div className="grid grid-cols-2 gap-4">
                  <div className="space-y-2">
                    <Label htmlFor="smtpUsername">Username</Label>
                    <Input
                      id="smtpUsername"
                      placeholder="username@example.com"
                      {...register("smtpUsername")}
                    />
                  </div>
                  <div className="space-y-2">
                    <Label htmlFor="smtpPassword">Password</Label>
                    <Input
                      id="smtpPassword"
                      type="password"
                      placeholder="Password"
                      {...register("smtpPassword")}
                    />
                  </div>
                </div>
                <label className="flex items-center gap-2">
                  <input
                    type="checkbox"
                    className="h-4 w-4 rounded border-gray-300 text-blue-600"
                    {...register("smtpUseTls")}
                  />
                  <span className="text-sm text-gray-700">Use TLS/SSL</span>
                </label>
              </CardContent>
            </Card>
          )}

          {/* Mailgun Configuration */}
          {selectedType === "MAILGUN" && (
            <Card>
              <CardHeader>
                <CardTitle>Mailgun Configuration</CardTitle>
              </CardHeader>
              <CardContent className="space-y-4">
                <div className="space-y-2">
                  <Label htmlFor="mailgunApiKey">API Key</Label>
                  <Input
                    id="mailgunApiKey"
                    type="password"
                    placeholder="key-xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"
                    {...register("mailgunApiKey")}
                  />
                </div>
                <div className="grid grid-cols-2 gap-4">
                  <div className="space-y-2">
                    <Label htmlFor="mailgunDomain">Domain</Label>
                    <Input
                      id="mailgunDomain"
                      placeholder="mg.yourdomain.com"
                      {...register("mailgunDomain")}
                    />
                  </div>
                  <div className="space-y-2">
                    <Label htmlFor="mailgunRegion">Region</Label>
                    <Select
                      id="mailgunRegion"
                      options={[
                        { value: "US", label: "US" },
                        { value: "EU", label: "EU" },
                      ]}
                      {...register("mailgunRegion")}
                    />
                  </div>
                </div>
              </CardContent>
            </Card>
          )}

          {/* SendGrid Configuration */}
          {selectedType === "SENDGRID" && (
            <Card>
              <CardHeader>
                <CardTitle>SendGrid Configuration</CardTitle>
              </CardHeader>
              <CardContent className="space-y-4">
                <div className="space-y-2">
                  <Label htmlFor="sendgridApiKey">API Key</Label>
                  <Input
                    id="sendgridApiKey"
                    type="password"
                    placeholder="SG.xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"
                    {...register("sendgridApiKey")}
                  />
                </div>
              </CardContent>
            </Card>
          )}

          {/* Rate Limits */}
          <Card>
            <CardHeader>
              <CardTitle>Rate Limits</CardTitle>
            </CardHeader>
            <CardContent>
              <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
                <div className="space-y-2">
                  <Label htmlFor="rateLimitPerMinute">Per Minute</Label>
                  <Input
                    id="rateLimitPerMinute"
                    type="number"
                    placeholder="100"
                    {...register("rateLimitPerMinute", { valueAsNumber: true })}
                  />
                </div>
                <div className="space-y-2">
                  <Label htmlFor="rateLimitPerHour">Per Hour</Label>
                  <Input
                    id="rateLimitPerHour"
                    type="number"
                    placeholder="1000"
                    {...register("rateLimitPerHour", { valueAsNumber: true })}
                  />
                </div>
                <div className="space-y-2">
                  <Label htmlFor="rateLimitPerDay">Per Day</Label>
                  <Input
                    id="rateLimitPerDay"
                    type="number"
                    placeholder="10000"
                    {...register("rateLimitPerDay", { valueAsNumber: true })}
                  />
                </div>
                <div className="space-y-2">
                  <Label htmlFor="dailyQuota">Daily Quota</Label>
                  <Input
                    id="dailyQuota"
                    type="number"
                    placeholder="Optional"
                    {...register("dailyQuota", { valueAsNumber: true })}
                  />
                </div>
              </div>
            </CardContent>
          </Card>

          <div className="flex justify-end gap-4">
            <Button type="button" variant="outline" onClick={() => router.back()}>
              Cancel
            </Button>
            <Button type="submit" isLoading={isSubmitting}>
              Add Provider
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
}
