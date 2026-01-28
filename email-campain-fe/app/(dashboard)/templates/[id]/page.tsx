"use client";

import { useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import Link from "next/link";
import { ArrowLeft, Pencil, Copy, Eye } from "lucide-react";
import { Header } from "@/components/layout/header";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Spinner } from "@/components/ui/spinner";
import { templateService } from "@/services/template-service";
import { EmailTemplate } from "@/types";
import { formatDateTime, formatNumber } from "@/lib/utils";

export default function TemplateDetailPage() {
  const params = useParams();
  const router = useRouter();
  const templateId = Number(params.id);

  const [template, setTemplate] = useState<EmailTemplate | null>(null);
  const [loading, setLoading] = useState(true);
  const [previewMode, setPreviewMode] = useState(false);
  const [previewVariables, setPreviewVariables] = useState<Record<string, string>>({});
  const [previewHtml, setPreviewHtml] = useState<string>("");

  useEffect(() => {
    const fetchTemplate = async () => {
      try {
        const data = await templateService.getById(templateId);
        setTemplate(data);
        // Initialize preview variables
        const vars: Record<string, string> = {};
        data.variables.forEach((v) => {
          vars[v] = `[${v}]`;
        });
        setPreviewVariables(vars);
      } catch (error) {
        console.error("Failed to fetch template:", error);
      } finally {
        setLoading(false);
      }
    };
    fetchTemplate();
  }, [templateId]);

  const handleClone = async () => {
    const newName = prompt("Enter name for cloned template:", `${template?.name} (Copy)`);
    if (newName) {
      try {
        const cloned = await templateService.clone(templateId, newName);
        router.push(`/templates/${cloned.id}/edit`);
      } catch (error) {
        console.error("Failed to clone template:", error);
      }
    }
  };

  const handlePreview = async () => {
    try {
      const html = await templateService.preview(templateId, previewVariables);
      setPreviewHtml(html);
      setPreviewMode(true);
    } catch (error) {
      console.error("Failed to preview template:", error);
      // Fallback: use local replacement
      let html = template?.htmlBody || "";
      Object.entries(previewVariables).forEach(([key, value]) => {
        html = html.replace(new RegExp(`\\{\\{\\s*${key}\\s*\\}\\}`, "g"), value);
      });
      setPreviewHtml(html);
      setPreviewMode(true);
    }
  };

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
        title={template.name}
        description={template.description || "Email template details"}
        actions={
          <div className="flex gap-2">
            <Button variant="outline" onClick={handleClone}>
              <Copy className="h-4 w-4 mr-2" />
              Clone
            </Button>
            <Link href={`/templates/${templateId}/edit`}>
              <Button variant="outline">
                <Pencil className="h-4 w-4 mr-2" />
                Edit
              </Button>
            </Link>
            <Button variant="outline" onClick={() => router.back()}>
              <ArrowLeft className="h-4 w-4 mr-2" />
              Back
            </Button>
          </div>
        }
      />

      <div className="p-6">
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          {/* Template Info */}
          <div className="lg:col-span-2 space-y-6">
            {/* Details Card */}
            <Card>
              <CardHeader>
                <CardTitle className="flex items-center justify-between">
                  Template Details
                  <Badge variant={template.isActive ? "success" : "default"}>
                    {template.isActive ? "Active" : "Inactive"}
                  </Badge>
                </CardTitle>
              </CardHeader>
              <CardContent className="space-y-4">
                <div className="grid grid-cols-2 gap-4">
                  <div>
                    <p className="text-sm text-gray-500">Category</p>
                    <p className="font-medium">{template.category || "Uncategorized"}</p>
                  </div>
                  <div>
                    <p className="text-sm text-gray-500">Version</p>
                    <p className="font-medium">v{template.version}</p>
                  </div>
                  <div>
                    <p className="text-sm text-gray-500">Usage Count</p>
                    <p className="font-medium">{formatNumber(template.usageCount)} times</p>
                  </div>
                  <div>
                    <p className="text-sm text-gray-500">Last Used</p>
                    <p className="font-medium">
                      {template.lastUsedAt ? formatDateTime(template.lastUsedAt) : "Never"}
                    </p>
                  </div>
                  <div>
                    <p className="text-sm text-gray-500">Created</p>
                    <p className="font-medium">{formatDateTime(template.createdAt)}</p>
                  </div>
                  <div>
                    <p className="text-sm text-gray-500">Updated</p>
                    <p className="font-medium">{formatDateTime(template.updatedAt)}</p>
                  </div>
                </div>

                {template.tags?.length > 0 && (
                  <div>
                    <p className="text-sm text-gray-500 mb-2">Tags</p>
                    <div className="flex flex-wrap gap-2">
                      {template.tags.map((tag) => (
                        <Badge key={tag} variant="secondary">
                          {tag}
                        </Badge>
                      ))}
                    </div>
                  </div>
                )}
              </CardContent>
            </Card>

            {/* Subject */}
            <Card>
              <CardHeader>
                <CardTitle>Subject Line</CardTitle>
              </CardHeader>
              <CardContent>
                <p className="font-medium text-lg">{template.subject}</p>
              </CardContent>
            </Card>

            {/* Preview / HTML Body */}
            <Card>
              <CardHeader>
                <CardTitle className="flex items-center justify-between">
                  {previewMode ? "Preview" : "HTML Body"}
                  <Button
                    variant="outline"
                    size="sm"
                    onClick={() => setPreviewMode(!previewMode)}
                  >
                    <Eye className="h-4 w-4 mr-1" />
                    {previewMode ? "View Source" : "Preview"}
                  </Button>
                </CardTitle>
              </CardHeader>
              <CardContent>
                {previewMode ? (
                  <div className="border rounded-lg overflow-hidden">
                    <iframe
                      srcDoc={previewHtml || template.htmlBody}
                      className="w-full h-[500px] bg-white"
                      title="Email Preview"
                    />
                  </div>
                ) : (
                  <pre className="bg-gray-50 p-4 rounded-lg overflow-auto max-h-[500px] text-sm">
                    <code>{template.htmlBody}</code>
                  </pre>
                )}
              </CardContent>
            </Card>
          </div>

          {/* Sidebar */}
          <div className="space-y-6">
            {/* Variables */}
            <Card>
              <CardHeader>
                <CardTitle>Template Variables</CardTitle>
              </CardHeader>
              <CardContent>
                {template.variables.length === 0 ? (
                  <p className="text-sm text-gray-500">No variables detected</p>
                ) : (
                  <div className="space-y-3">
                    {template.variables.map((variable) => (
                      <div key={variable} className="space-y-1">
                        <Label className="text-xs">{`{{${variable}}}`}</Label>
                        <Input
                          size={1}
                          value={previewVariables[variable] || ""}
                          onChange={(e) =>
                            setPreviewVariables((prev) => ({
                              ...prev,
                              [variable]: e.target.value,
                            }))
                          }
                          placeholder={`Enter ${variable}`}
                        />
                      </div>
                    ))}
                    <Button className="w-full mt-4" onClick={handlePreview}>
                      <Eye className="h-4 w-4 mr-2" />
                      Preview with Values
                    </Button>
                  </div>
                )}
              </CardContent>
            </Card>

            {/* Plain Text */}
            {template.plainTextBody && (
              <Card>
                <CardHeader>
                  <CardTitle>Plain Text Version</CardTitle>
                </CardHeader>
                <CardContent>
                  <pre className="bg-gray-50 p-3 rounded text-sm whitespace-pre-wrap">
                    {template.plainTextBody}
                  </pre>
                </CardContent>
              </Card>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
