"use client";

import { useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { ArrowLeft, Eye } from "lucide-react";
import { Header } from "@/components/layout/header";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Spinner } from "@/components/ui/spinner";
import { templateService } from "@/services/template-service";
import { EmailTemplate } from "@/types";

const updateTemplateSchema = z.object({
  name: z.string().min(1, "Template name is required"),
  description: z.string().optional(),
  subject: z.string().min(1, "Subject is required"),
  htmlBody: z.string().min(1, "Email body is required"),
  plainTextBody: z.string().optional(),
  category: z.string().optional(),
  isActive: z.boolean().optional(),
});

type UpdateTemplateFormData = z.infer<typeof updateTemplateSchema>;

export default function EditTemplatePage() {
  const params = useParams();
  const router = useRouter();
  const templateId = Number(params.id);

  const [template, setTemplate] = useState<EmailTemplate | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [showPreview, setShowPreview] = useState(false);

  const {
    register,
    handleSubmit,
    reset,
    watch,
    formState: { errors, isSubmitting },
  } = useForm<UpdateTemplateFormData>({
    resolver: zodResolver(updateTemplateSchema),
  });

  const watchHtmlBody = watch("htmlBody");
  const watchSubject = watch("subject");

  useEffect(() => {
    const fetchTemplate = async () => {
      try {
        const data = await templateService.getById(templateId);
        setTemplate(data);
        reset({
          name: data.name,
          description: data.description || "",
          subject: data.subject,
          htmlBody: data.htmlBody,
          plainTextBody: data.plainTextBody || "",
          category: data.category || "",
          isActive: data.isActive,
        });
      } catch (error) {
        console.error("Failed to fetch template:", error);
      } finally {
        setLoading(false);
      }
    };
    fetchTemplate();
  }, [templateId, reset]);

  const onSubmit = async (data: UpdateTemplateFormData) => {
    try {
      setError(null);
      await templateService.update(templateId, {
        name: data.name,
        description: data.description,
        subject: data.subject,
        htmlBody: data.htmlBody,
        plainTextBody: data.plainTextBody,
        category: data.category,
        isActive: data.isActive,
      });
      router.push(`/templates/${templateId}`);
    } catch (err: unknown) {
      const error = err as { response?: { data?: { message?: string } } };
      setError(error.response?.data?.message || "Failed to update template");
    }
  };

  // Extract variables
  const extractVariables = (text: string) => {
    const regex = /\{\{\s*(\w+)\s*\}\}/g;
    const matches: string[] = [];
    let match;
    while ((match = regex.exec(text)) !== null) {
      if (!matches.includes(match[1])) {
        matches.push(match[1]);
      }
    }
    return matches;
  };

  const variables = extractVariables((watchHtmlBody || "") + " " + (watchSubject || ""));

  if (loading) {
    return (
      <div className="flex h-screen items-center justify-center">
        <Spinner size="lg" />
      </div>
    );
  }

  if (!template) {
    return (
      <div className="flex h-screen items-center justify-center">
        <p className="text-gray-500">Template not found</p>
      </div>
    );
  }

  return (
    <div>
      <Header
        title="Edit Template"
        description={`Editing: ${template.name}`}
        actions={
          <div className="flex gap-2">
            <Button
              variant="outline"
              onClick={() => setShowPreview(!showPreview)}
            >
              <Eye className="h-4 w-4 mr-2" />
              {showPreview ? "Hide Preview" : "Preview"}
            </Button>
            <Button variant="outline" onClick={() => router.back()}>
              <ArrowLeft className="h-4 w-4 mr-2" />
              Back
            </Button>
          </div>
        }
      />

      <div className="p-6">
        <div className={`grid gap-6 ${showPreview ? "grid-cols-2" : "grid-cols-1 max-w-4xl"}`}>
          {/* Form */}
          <form onSubmit={handleSubmit(onSubmit)} className="space-y-6">
            {error && (
              <div className="p-4 text-red-600 bg-red-50 border border-red-200 rounded-lg">
                {error}
              </div>
            )}

            <Card>
              <CardHeader>
                <CardTitle>Template Details</CardTitle>
              </CardHeader>
              <CardContent className="space-y-4">
                <div className="grid grid-cols-2 gap-4">
                  <div className="space-y-2">
                    <Label htmlFor="name" required>
                      Template Name
                    </Label>
                    <Input
                      id="name"
                      error={errors.name?.message}
                      {...register("name")}
                    />
                  </div>
                  <div className="space-y-2">
                    <Label htmlFor="category">Category</Label>
                    <Input id="category" {...register("category")} />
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

                <div className="space-y-2">
                  <Label htmlFor="subject" required>
                    Email Subject
                  </Label>
                  <Input
                    id="subject"
                    error={errors.subject?.message}
                    {...register("subject")}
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

            <Card>
              <CardHeader>
                <div className="flex items-center justify-between">
                  <CardTitle>Email Body (HTML)</CardTitle>
                  {variables.length > 0 && (
                    <div className="flex flex-wrap gap-1">
                      {variables.map((v) => (
                        <span
                          key={v}
                          className="px-2 py-0.5 text-xs bg-violet-100 text-violet-700 rounded"
                        >
                          {`{{${v}}}`}
                        </span>
                      ))}
                    </div>
                  )}
                </div>
              </CardHeader>
              <CardContent>
                <Textarea
                  id="htmlBody"
                  rows={20}
                  className="font-mono text-sm"
                  error={errors.htmlBody?.message}
                  {...register("htmlBody")}
                />
              </CardContent>
            </Card>

            <Card>
              <CardHeader>
                <CardTitle>Plain Text Version (Optional)</CardTitle>
              </CardHeader>
              <CardContent>
                <Textarea
                  id="plainTextBody"
                  rows={6}
                  {...register("plainTextBody")}
                />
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

          {/* Preview */}
          {showPreview && (
            <div className="space-y-6">
              <Card className="sticky top-6">
                <CardHeader>
                  <CardTitle>Preview</CardTitle>
                </CardHeader>
                <CardContent>
                  <div className="mb-4 p-3 bg-gray-50 rounded-lg">
                    <p className="text-sm text-gray-500">Subject:</p>
                    <p className="font-medium">{watchSubject || "(No subject)"}</p>
                  </div>
                  <div className="border rounded-lg overflow-hidden">
                    <iframe
                      srcDoc={watchHtmlBody}
                      className="w-full h-[600px] bg-white"
                      title="Email Preview"
                    />
                  </div>
                </CardContent>
              </Card>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
