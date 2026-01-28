"use client";

import { useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { ArrowLeft, Plus, X } from "lucide-react";
import { Header } from "@/components/layout/header";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { recipientService } from "@/services/recipient-service";
import { Recipient } from "@/types";
import { formatDateTime } from "@/lib/utils";

const updateRecipientSchema = z.object({
  fullName: z.string().optional(),
  phone: z.string().optional(),
  company: z.string().optional(),
  isActive: z.boolean().optional(),
  isSubscribed: z.boolean().optional(),
});

type UpdateRecipientFormData = z.infer<typeof updateRecipientSchema>;

export default function EditRecipientPage() {
  const params = useParams();
  const router = useRouter();
  const recipientId = Number(params.id);

  const [recipient, setRecipient] = useState<Recipient | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [tags, setTags] = useState<string[]>([]);
  const [tagInput, setTagInput] = useState("");
  const [metadata, setMetadata] = useState<{ key: string; value: string }[]>([]);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<UpdateRecipientFormData>({
    resolver: zodResolver(updateRecipientSchema),
  });

  useEffect(() => {
    const fetchRecipient = async () => {
      try {
        const data = await recipientService.getById(recipientId);
        setRecipient(data);
        reset({
          fullName: data.fullName || "",
          phone: data.phone || "",
          company: data.company || "",
          isActive: data.isActive,
          isSubscribed: data.isSubscribed,
        });
        setTags(data.tags || []);
        setMetadata(
          Object.entries(data.metadata || {}).map(([key, value]) => ({
            key,
            value: String(value),
          }))
        );
      } catch (error) {
        console.error("Failed to fetch recipient:", error);
      } finally {
        setLoading(false);
      }
    };
    fetchRecipient();
  }, [recipientId, reset]);

  const addTag = () => {
    if (tagInput.trim() && !tags.includes(tagInput.trim())) {
      setTags([...tags, tagInput.trim()]);
      setTagInput("");
    }
  };

  const removeTag = (tag: string) => {
    setTags(tags.filter((t) => t !== tag));
  };

  const addMetadata = () => {
    setMetadata([...metadata, { key: "", value: "" }]);
  };

  const updateMetadata = (index: number, field: "key" | "value", value: string) => {
    const updated = [...metadata];
    updated[index][field] = value;
    setMetadata(updated);
  };

  const removeMetadata = (index: number) => {
    setMetadata(metadata.filter((_, i) => i !== index));
  };

  const onSubmit = async (data: UpdateRecipientFormData) => {
    try {
      setError(null);

      const metadataObj: Record<string, string> = {};
      metadata.forEach(({ key, value }) => {
        if (key.trim()) {
          metadataObj[key.trim()] = value;
        }
      });

      await recipientService.update(recipientId, {
        fullName: data.fullName,
        phone: data.phone,
        company: data.company,
        tags: tags.length > 0 ? tags : undefined,
        metadata: Object.keys(metadataObj).length > 0 ? metadataObj : undefined,
        isActive: data.isActive,
        isSubscribed: data.isSubscribed,
      });
      router.push("/recipients");
    } catch (err: unknown) {
      const error = err as { response?: { data?: { message?: string } } };
      setError(error.response?.data?.message || "Failed to update recipient");
    }
  };

  if (loading) {
    return (
      <div className="flex h-screen items-center justify-center">
        <Spinner size="lg" />
      </div>
    );
  }

  if (!recipient) {
    return (
      <div className="flex h-screen items-center justify-center">
        <p className="text-gray-500">Recipient not found</p>
      </div>
    );
  }

  return (
    <div>
      <Header
        title="Edit Recipient"
        description={recipient.email}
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

          {/* Stats */}
          <Card>
            <CardHeader>
              <CardTitle>Recipient Info</CardTitle>
            </CardHeader>
            <CardContent>
              <div className="grid grid-cols-3 gap-4 text-sm">
                <div>
                  <p className="text-gray-500">Email</p>
                  <p className="font-medium">{recipient.email}</p>
                </div>
                <div>
                  <p className="text-gray-500">Bounce Count</p>
                  <p className={`font-medium ${recipient.bounceCount > 0 ? "text-red-600" : ""}`}>
                    {recipient.bounceCount}
                  </p>
                </div>
                <div>
                  <p className="text-gray-500">Created</p>
                  <p className="font-medium">{formatDateTime(recipient.createdAt)}</p>
                </div>
              </div>
            </CardContent>
          </Card>

          {/* Contact Info */}
          <Card>
            <CardHeader>
              <CardTitle>Contact Information</CardTitle>
            </CardHeader>
            <CardContent className="space-y-4">
              <div className="space-y-2">
                <Label htmlFor="fullName">Full Name</Label>
                <Input id="fullName" {...register("fullName")} />
              </div>

              <div className="grid grid-cols-2 gap-4">
                <div className="space-y-2">
                  <Label htmlFor="phone">Phone</Label>
                  <Input id="phone" {...register("phone")} />
                </div>
                <div className="space-y-2">
                  <Label htmlFor="company">Company</Label>
                  <Input id="company" {...register("company")} />
                </div>
              </div>

              <div className="flex items-center gap-6 pt-2">
                <label className="flex items-center gap-2">
                  <input
                    type="checkbox"
                    className="h-4 w-4 rounded border-gray-300 text-blue-600"
                    {...register("isActive")}
                  />
                  <span className="text-sm text-gray-700">Active</span>
                </label>
                <label className="flex items-center gap-2">
                  <input
                    type="checkbox"
                    className="h-4 w-4 rounded border-gray-300 text-blue-600"
                    {...register("isSubscribed")}
                  />
                  <span className="text-sm text-gray-700">Subscribed</span>
                </label>
              </div>
            </CardContent>
          </Card>

          {/* Tags */}
          <Card>
            <CardHeader>
              <CardTitle>Tags</CardTitle>
            </CardHeader>
            <CardContent className="space-y-4">
              <div className="flex gap-2">
                <Input
                  placeholder="Add a tag..."
                  value={tagInput}
                  onChange={(e) => setTagInput(e.target.value)}
                  onKeyPress={(e) => e.key === "Enter" && (e.preventDefault(), addTag())}
                />
                <Button type="button" variant="outline" onClick={addTag}>
                  <Plus className="h-4 w-4" />
                </Button>
              </div>
              {tags.length > 0 && (
                <div className="flex flex-wrap gap-2">
                  {tags.map((tag) => (
                    <Badge
                      key={tag}
                      variant="secondary"
                      className="gap-1 pr-1"
                    >
                      {tag}
                      <button
                        type="button"
                        onClick={() => removeTag(tag)}
                        className="ml-1 hover:text-red-600"
                      >
                        <X className="h-3 w-3" />
                      </button>
                    </Badge>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>

          {/* Metadata */}
          <Card>
            <CardHeader>
              <div className="flex items-center justify-between">
                <CardTitle>Custom Fields (Metadata)</CardTitle>
                <Button type="button" variant="outline" size="sm" onClick={addMetadata}>
                  <Plus className="h-4 w-4 mr-1" />
                  Add Field
                </Button>
              </div>
            </CardHeader>
            <CardContent>
              {metadata.length === 0 ? (
                <p className="text-sm text-gray-500 text-center py-4">
                  No custom fields. Click &quot;Add Field&quot; to add metadata.
                </p>
              ) : (
                <div className="space-y-3">
                  {metadata.map((item, index) => (
                    <div key={index} className="flex gap-2">
                      <Input
                        placeholder="Field name"
                        value={item.key}
                        onChange={(e) => updateMetadata(index, "key", e.target.value)}
                      />
                      <Input
                        placeholder="Value"
                        value={item.value}
                        onChange={(e) => updateMetadata(index, "value", e.target.value)}
                      />
                      <Button
                        type="button"
                        variant="outline"
                        size="icon"
                        onClick={() => removeMetadata(index)}
                      >
                        <X className="h-4 w-4" />
                      </Button>
                    </div>
                  ))}
                </div>
              )}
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
