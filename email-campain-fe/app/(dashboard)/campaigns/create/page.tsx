"use client";

import { useEffect, useState, useCallback } from "react";
import { useRouter } from "next/navigation";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { ArrowLeft, Search, Loader2 } from "lucide-react";
import { Header } from "@/components/layout/header";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { Select } from "@/components/ui/select";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { campaignService } from "@/services/campaign-service";
import { templateService } from "@/services/template-service";
import { recipientService } from "@/services/recipient-service";
import { EmailTemplate, Recipient } from "@/types";

const createCampaignSchema = z.object({
  name: z.string().min(1, "Campaign name is required"),
  description: z.string().optional(),
  templateId: z.string().min(1, "Template is required"),
  batchSize: z.number().min(1).max(1000).optional(),
  rateLimitPerMinute: z.number().min(1).max(1000).optional(),
  maxRetries: z.number().min(0).max(10).optional(),
});

type CreateCampaignFormData = z.infer<typeof createCampaignSchema>;

const PAGE_SIZE = 50;

export default function CreateCampaignPage() {
  const router = useRouter();
  const [templates, setTemplates] = useState<EmailTemplate[]>([]);
  const [recipients, setRecipients] = useState<Recipient[]>([]);
  const [selectedRecipients, setSelectedRecipients] = useState<number[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Pagination state
  const [currentPage, setCurrentPage] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loadingMore, setLoadingMore] = useState(false);

  // Search state
  const [searchQuery, setSearchQuery] = useState("");
  const [searching, setSearching] = useState(false);

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<CreateCampaignFormData>({
    resolver: zodResolver(createCampaignSchema),
    defaultValues: {
      batchSize: 50,
      rateLimitPerMinute: 100,
      maxRetries: 3,
    },
  });

  // Initial data fetch
  useEffect(() => {
    const fetchData = async () => {
      try {
        const [templatesData, recipientsData] = await Promise.all([
          templateService.getActive(0, 100),
          recipientService.getAll(0, PAGE_SIZE),
        ]);
        setTemplates(templatesData.content);
        setRecipients(recipientsData.content);
        setTotalElements(recipientsData.totalElements);
        setTotalPages(recipientsData.totalPages);
        setCurrentPage(0);
      } catch (error) {
        console.error("Failed to fetch data:", error);
      } finally {
        setLoading(false);
      }
    };
    fetchData();
  }, []);

  // Load more recipients
  const loadMore = async () => {
    if (loadingMore || currentPage + 1 >= totalPages) return;

    setLoadingMore(true);
    try {
      const nextPage = currentPage + 1;
      const data = searchQuery
        ? await recipientService.search(searchQuery, nextPage, PAGE_SIZE)
        : await recipientService.getAll(nextPage, PAGE_SIZE);

      setRecipients((prev) => [...prev, ...data.content]);
      setCurrentPage(nextPage);
    } catch (error) {
      console.error("Failed to load more recipients:", error);
    } finally {
      setLoadingMore(false);
    }
  };

  // Search recipients with debounce
  const searchRecipients = useCallback(async (query: string) => {
    setSearching(true);
    setCurrentPage(0);
    try {
      const data = query
        ? await recipientService.search(query, 0, PAGE_SIZE)
        : await recipientService.getAll(0, PAGE_SIZE);

      setRecipients(data.content);
      setTotalElements(data.totalElements);
      setTotalPages(data.totalPages);
    } catch (error) {
      console.error("Failed to search recipients:", error);
    } finally {
      setSearching(false);
    }
  }, []);

  // Debounced search
  useEffect(() => {
    const timer = setTimeout(() => {
      searchRecipients(searchQuery);
    }, 300);
    return () => clearTimeout(timer);
  }, [searchQuery, searchRecipients]);

  const onSubmit = async (data: CreateCampaignFormData) => {
    try {
      setError(null);
      await campaignService.create({
        name: data.name,
        description: data.description,
        templateId: parseInt(data.templateId),
        recipientIds: selectedRecipients.length > 0 ? selectedRecipients : undefined,
        batchSize: data.batchSize,
        rateLimitPerMinute: data.rateLimitPerMinute,
        maxRetries: data.maxRetries,
      });
      router.push("/campaigns");
    } catch (err: unknown) {
      const error = err as { response?: { data?: { message?: string } } };
      setError(error.response?.data?.message || "Failed to create campaign");
    }
  };

  const toggleRecipient = (id: number) => {
    setSelectedRecipients((prev) =>
      prev.includes(id) ? prev.filter((r) => r !== id) : [...prev, id]
    );
  };

  const selectAllLoaded = () => {
    const loadedIds = recipients.map((r) => r.id);
    const allSelected = loadedIds.every((id) => selectedRecipients.includes(id));

    if (allSelected) {
      // Deselect all loaded
      setSelectedRecipients((prev) => prev.filter((id) => !loadedIds.includes(id)));
    } else {
      // Select all loaded (merge with existing selections)
      setSelectedRecipients((prev) => [...new Set([...prev, ...loadedIds])]);
    }
  };

  const clearSelection = () => {
    setSelectedRecipients([]);
  };

  const hasMore = currentPage + 1 < totalPages;

  return (
    <div>
      <Header
        title="Create Campaign"
        description="Set up a new email campaign"
        actions={
          <Button variant="outline" onClick={() => router.back()}>
            <ArrowLeft className="h-4 w-4 mr-2" />
            Back
          </Button>
        }
      />

      <div className="p-6 max-w-4xl">
        <form onSubmit={handleSubmit(onSubmit)} className="space-y-6">
          {error && (
            <div className="p-4 text-red-600 bg-red-50 border border-red-200 rounded-lg">
              {error}
            </div>
          )}

          {/* Basic Info */}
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
                  placeholder="e.g., Monthly Newsletter - January"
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

              <div className="space-y-2">
                <Label htmlFor="templateId" required>
                  Email Template
                </Label>
                <Select
                  id="templateId"
                  placeholder="Select a template"
                  options={templates.map((t) => ({
                    value: t.id.toString(),
                    label: t.name,
                  }))}
                  error={errors.templateId?.message}
                  {...register("templateId")}
                />
              </div>
            </CardContent>
          </Card>

          {/* Recipients */}
          <Card>
            <CardHeader>
              <div className="flex items-center justify-between">
                <CardTitle>Recipients</CardTitle>
                <div className="flex gap-2">
                  {selectedRecipients.length > 0 && (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={clearSelection}
                    >
                      Clear ({selectedRecipients.length})
                    </Button>
                  )}
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={selectAllLoaded}
                  >
                    {recipients.every((r) => selectedRecipients.includes(r.id))
                      ? "Deselect Page"
                      : "Select Page"}
                  </Button>
                </div>
              </div>
            </CardHeader>
            <CardContent>
              {/* Search */}
              <div className="relative mb-4">
                <Search className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-gray-400" />
                <Input
                  placeholder="Search by email or name..."
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  className="pl-10"
                />
              </div>

              {/* Stats */}
              <div className="flex items-center justify-between mb-4">
                <p className="text-sm text-gray-500">
                  Selected: <span className="font-semibold text-blue-600">{selectedRecipients.length}</span>
                  {" | "}
                  Showing: {recipients.length} of {totalElements} recipients
                </p>
                {searching && (
                  <Loader2 className="h-4 w-4 animate-spin text-gray-400" />
                )}
              </div>

              {/* Recipients list */}
              <div className="max-h-80 overflow-y-auto border rounded-lg divide-y">
                {loading ? (
                  <div className="p-8 text-center text-gray-500">
                    <Loader2 className="h-6 w-6 animate-spin mx-auto mb-2" />
                    Loading recipients...
                  </div>
                ) : recipients.length === 0 ? (
                  <div className="p-8 text-center text-gray-500">
                    {searchQuery ? "No recipients found matching your search" : "No recipients available"}
                  </div>
                ) : (
                  recipients.map((recipient) => (
                    <label
                      key={recipient.id}
                      className="flex items-center gap-3 p-3 hover:bg-gray-50 cursor-pointer"
                    >
                      <input
                        type="checkbox"
                        checked={selectedRecipients.includes(recipient.id)}
                        onChange={() => toggleRecipient(recipient.id)}
                        className="h-4 w-4 text-blue-600 rounded border-gray-300"
                      />
                      <div className="flex-1 min-w-0">
                        <p className="font-medium text-gray-900 truncate">
                          {recipient.fullName || recipient.email}
                        </p>
                        <p className="text-sm text-gray-500 truncate">
                          {recipient.email}
                        </p>
                      </div>
                      {recipient.tags?.length > 0 && (
                        <div className="flex gap-1">
                          {recipient.tags.slice(0, 2).map((tag) => (
                            <span
                              key={tag}
                              className="px-2 py-0.5 text-xs bg-gray-100 text-gray-600 rounded"
                            >
                              {tag}
                            </span>
                          ))}
                        </div>
                      )}
                    </label>
                  ))
                )}
              </div>

              {/* Load more button */}
              {hasMore && (
                <div className="mt-4 text-center">
                  <Button
                    type="button"
                    variant="outline"
                    onClick={loadMore}
                    disabled={loadingMore}
                  >
                    {loadingMore ? (
                      <>
                        <Loader2 className="h-4 w-4 animate-spin mr-2" />
                        Loading...
                      </>
                    ) : (
                      `Load More (${totalElements - recipients.length} remaining)`
                    )}
                  </Button>
                </div>
              )}
            </CardContent>
          </Card>

          {/* Advanced Settings */}
          <Card>
            <CardHeader>
              <CardTitle>Advanced Settings</CardTitle>
            </CardHeader>
            <CardContent>
              <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                <div className="space-y-2">
                  <Label htmlFor="batchSize">Batch Size</Label>
                  <Input
                    id="batchSize"
                    type="number"
                    placeholder="50"
                    {...register("batchSize", { valueAsNumber: true })}
                  />
                  <p className="text-xs text-gray-500">
                    Emails per batch
                  </p>
                </div>

                <div className="space-y-2">
                  <Label htmlFor="rateLimitPerMinute">Rate Limit</Label>
                  <Input
                    id="rateLimitPerMinute"
                    type="number"
                    placeholder="100"
                    {...register("rateLimitPerMinute", { valueAsNumber: true })}
                  />
                  <p className="text-xs text-gray-500">
                    Emails per minute
                  </p>
                </div>

                <div className="space-y-2">
                  <Label htmlFor="maxRetries">Max Retries</Label>
                  <Input
                    id="maxRetries"
                    type="number"
                    placeholder="3"
                    {...register("maxRetries", { valueAsNumber: true })}
                  />
                  <p className="text-xs text-gray-500">
                    Retry attempts for failed emails
                  </p>
                </div>
              </div>
            </CardContent>
          </Card>

          {/* Submit */}
          <div className="flex justify-end gap-4">
            <Button
              type="button"
              variant="outline"
              onClick={() => router.back()}
            >
              Cancel
            </Button>
            <Button type="submit" isLoading={isSubmitting}>
              Create Campaign
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
}
