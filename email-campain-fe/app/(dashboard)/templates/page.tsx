"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { Plus, Search, FileText, Copy, Pencil, Trash2, Eye } from "lucide-react";
import { Header } from "@/components/layout/header";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Card, CardContent } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Pagination } from "@/components/common/pagination";
import { EmptyState } from "@/components/common/empty-state";
import { Spinner } from "@/components/ui/spinner";
import { templateService } from "@/services/template-service";
import { EmailTemplate, PageResponse } from "@/types";
import { formatDateTime, formatNumber } from "@/lib/utils";

export default function TemplatesPage() {
  const router = useRouter();
  const [templates, setTemplates] = useState<PageResponse<EmailTemplate> | null>(null);
  const [loading, setLoading] = useState(true);
  const [searchQuery, setSearchQuery] = useState("");
  const [currentPage, setCurrentPage] = useState(0);

  const fetchTemplates = async (page: number, search?: string) => {
    setLoading(true);
    try {
      let data;
      if (search) {
        data = await templateService.search(search, page, 12);
      } else {
        data = await templateService.getAll(page, 12);
      }
      setTemplates(data);
    } catch (error) {
      console.error("Failed to fetch templates:", error);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchTemplates(currentPage, searchQuery);
  }, [currentPage]);

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    setCurrentPage(0);
    fetchTemplates(0, searchQuery);
  };

  const handleClone = async (template: EmailTemplate) => {
    const newName = prompt("Enter name for cloned template:", `${template.name} (Copy)`);
    if (newName) {
      try {
        await templateService.clone(template.id, newName);
        fetchTemplates(currentPage, searchQuery);
      } catch (error) {
        console.error("Failed to clone template:", error);
      }
    }
  };

  const handleDelete = async (id: number) => {
    if (confirm("Are you sure you want to delete this template?")) {
      try {
        await templateService.delete(id);
        fetchTemplates(currentPage, searchQuery);
      } catch (error) {
        console.error("Failed to delete template:", error);
      }
    }
  };

  return (
    <div>
      <Header
        title="Email Templates"
        description="Create and manage email templates"
        actions={
          <Link href="/templates/create">
            <Button>
              <Plus className="h-4 w-4 mr-2" />
              Create Template
            </Button>
          </Link>
        }
      />

      <div className="p-6">
        {/* Search */}
        <Card className="mb-6">
          <div className="p-4">
            <form onSubmit={handleSearch} className="flex gap-4">
              <div className="relative flex-1 max-w-md">
                <Search className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-gray-400" />
                <Input
                  placeholder="Search templates..."
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  className="pl-10"
                />
              </div>
              <Button type="submit" variant="secondary">
                Search
              </Button>
            </form>
          </div>
        </Card>

        {/* Templates Grid */}
        {loading ? (
          <div className="flex justify-center py-12">
            <Spinner size="lg" />
          </div>
        ) : templates?.content.length === 0 ? (
          <Card>
            <EmptyState
              icon={FileText}
              title="No templates found"
              description="Create your first email template to get started."
              actionLabel="Create Template"
              onAction={() => router.push("/templates/create")}
            />
          </Card>
        ) : (
          <>
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4 mb-6">
              {templates?.content.map((template) => (
                <Card key={template.id} className="card-hover">
                  <CardContent className="p-5">
                    <div className="flex items-start justify-between mb-3">
                      <div className="flex items-center gap-2">
                        <div className="p-2 bg-blue-100 rounded-lg">
                          <FileText className="h-5 w-5 text-blue-600" />
                        </div>
                        <div>
                          <h3 className="font-medium text-gray-900 line-clamp-1">
                            {template.name}
                          </h3>
                          {template.category && (
                            <p className="text-xs text-gray-500">
                              {template.category}
                            </p>
                          )}
                        </div>
                      </div>
                      <Badge variant={template.isActive ? "success" : "default"}>
                        {template.isActive ? "Active" : "Inactive"}
                      </Badge>
                    </div>

                    <p className="text-sm text-gray-600 mb-3 line-clamp-2">
                      Subject: {template.subject}
                    </p>

                    {template.variables.length > 0 && (
                      <div className="flex flex-wrap gap-1 mb-3">
                        {template.variables.slice(0, 3).map((v) => (
                          <span
                            key={v}
                            className="px-2 py-0.5 text-xs bg-violet-100 text-violet-700 rounded"
                          >
                            {`{{${v}}}`}
                          </span>
                        ))}
                        {template.variables.length > 3 && (
                          <span className="px-2 py-0.5 text-xs bg-gray-100 text-gray-600 rounded">
                            +{template.variables.length - 3}
                          </span>
                        )}
                      </div>
                    )}

                    <div className="flex items-center justify-between text-xs text-gray-500 mb-4">
                      <span>Used {formatNumber(template.usageCount)} times</span>
                      <span>{formatDateTime(template.createdAt)}</span>
                    </div>

                    <div className="flex items-center gap-2 pt-3 border-t">
                      <Link href={`/templates/${template.id}`} className="flex-1">
                        <Button variant="outline" size="sm" className="w-full">
                          <Eye className="h-4 w-4 mr-1" />
                          View
                        </Button>
                      </Link>
                      <Button
                        variant="outline"
                        size="sm"
                        onClick={() => handleClone(template)}
                      >
                        <Copy className="h-4 w-4" />
                      </Button>
                      <Link href={`/templates/${template.id}/edit`}>
                        <Button variant="outline" size="sm">
                          <Pencil className="h-4 w-4" />
                        </Button>
                      </Link>
                      <Button
                        variant="outline"
                        size="sm"
                        onClick={() => handleDelete(template.id)}
                      >
                        <Trash2 className="h-4 w-4 text-red-500" />
                      </Button>
                    </div>
                  </CardContent>
                </Card>
              ))}
            </div>

            {templates && templates.totalPages > 1 && (
              <Card>
                <Pagination
                  currentPage={templates.pageNumber}
                  totalPages={templates.totalPages}
                  onPageChange={setCurrentPage}
                  isFirst={templates.isFirst}
                  isLast={templates.isLast}
                />
              </Card>
            )}
          </>
        )}
      </div>
    </div>
  );
}
