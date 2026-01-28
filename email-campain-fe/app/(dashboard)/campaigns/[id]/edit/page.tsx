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
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Spinner } from "@/components/ui/spinner";
import { campaignService } from "@/services/campaign-service";
import { Campaign } from "@/types";

const updateCampaignSchema = z.object({
  name: z.string().min(1, "Campaign name is required"),
  description: z.string().optional(),
  batchSize: z.number().min(1).max(1000).optional(),
  rateLimitPerMinute: z.number().min(1).max(1000).optional(),
  maxRetries: z.number().min(0).max(10).optional(),
});

type UpdateCampaignFormData = z.infer<typeof updateCampaignSchema>;

export default function EditCampaignPage() {
  const params = useParams();
  const router = useRouter();
  const campaignId = Number(params.id);

  const [campaign, setCampaign] = useState<Campaign | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<UpdateCampaignFormData>({
    resolver: zodResolver(updateCampaignSchema),
  });

  useEffect(() => {
    const fetchCampaign = async () => {
      try {
        const data = await campaignService.getById(campaignId);
        setCampaign(data);
        reset({
          name: data.name,
          description: data.description || "",
          batchSize: data.batchSize,
          rateLimitPerMinute: data.rateLimitPerMinute,
          maxRetries: data.maxRetries,
        });
      } catch (error) {
        console.error("Failed to fetch campaign:", error);
      } finally {
        setLoading(false);
      }
    };
    fetchCampaign();
  }, [campaignId, reset]);

  const onSubmit = async (data: UpdateCampaignFormData) => {
    try {
      setError(null);
      await campaignService.update(campaignId, {
        name: data.name,
        description: data.description,
        batchSize: data.batchSize,
        rateLimitPerMinute: data.rateLimitPerMinute,
        maxRetries: data.maxRetries,
      });
      router.push(`/campaigns/${campaignId}`);
    } catch (err: unknown) {
      const error = err as { response?: { data?: { message?: string } } };
      setError(error.response?.data?.message || "Failed to update campaign");
    }
  };

  if (loading) {
    return (
      <div className="flex h-screen items-center justify-center">
        <Spinner size="lg" />
      </div>
    );
  }

  if (!campaign) {
    return (
      <div className="flex h-screen items-center justify-center">
        <p className="text-gray-500">Campaign not found</p>
      </div>
    );
  }

  if (campaign.status !== "DRAFT") {
    return (
      <div className="flex h-screen flex-col items-center justify-center gap-4">
        <p className="text-gray-500">Only draft campaigns can be edited</p>
        <Button onClick={() => router.back()}>Go Back</Button>
      </div>
    );
  }

  return (
    <div>
      <Header
        title="Edit Campaign"
        description={`Editing: ${campaign.name}`}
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
              <CardTitle>Campaign Details</CardTitle>
            </CardHeader>
            <CardContent className="space-y-4">
              <div className="space-y-2">
                <Label htmlFor="name" required>
                  Campaign Name
                </Label>
                <Input
                  id="name"
                  placeholder="e.g., Monthly Newsletter"
                  error={errors.name?.message}
                  {...register("name")}
                />
              </div>

              <div className="space-y-2">
                <Label htmlFor="description">Description</Label>
                <Textarea
                  id="description"
                  placeholder="Brief description of the campaign..."
                  rows={3}
                  {...register("description")}
                />
              </div>
            </CardContent>
          </Card>

          <Card>
            <CardHeader>
              <CardTitle>Settings</CardTitle>
            </CardHeader>
            <CardContent>
              <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                <div className="space-y-2">
                  <Label htmlFor="batchSize">Batch Size</Label>
                  <Input
                    id="batchSize"
                    type="number"
                    {...register("batchSize", { valueAsNumber: true })}
                  />
                  <p className="text-xs text-gray-500">Emails per batch</p>
                </div>

                <div className="space-y-2">
                  <Label htmlFor="rateLimitPerMinute">Rate Limit</Label>
                  <Input
                    id="rateLimitPerMinute"
                    type="number"
                    {...register("rateLimitPerMinute", { valueAsNumber: true })}
                  />
                  <p className="text-xs text-gray-500">Emails per minute</p>
                </div>

                <div className="space-y-2">
                  <Label htmlFor="maxRetries">Max Retries</Label>
                  <Input
                    id="maxRetries"
                    type="number"
                    {...register("maxRetries", { valueAsNumber: true })}
                  />
                  <p className="text-xs text-gray-500">Retry attempts</p>
                </div>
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
