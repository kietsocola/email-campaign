"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { Plus, Search, Users, Upload, Download, Pencil, Trash2 } from "lucide-react";
import { Header } from "@/components/layout/header";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Card } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { Pagination } from "@/components/common/pagination";
import { EmptyState } from "@/components/common/empty-state";
import { Spinner } from "@/components/ui/spinner";
import { recipientService } from "@/services/recipient-service";
import { Recipient, PageResponse } from "@/types";
import { formatDateTime } from "@/lib/utils";

export default function RecipientsPage() {
  const router = useRouter();
  const [recipients, setRecipients] = useState<PageResponse<Recipient> | null>(null);
  const [loading, setLoading] = useState(true);
  const [searchQuery, setSearchQuery] = useState("");
  const [currentPage, setCurrentPage] = useState(0);
  const [selectedIds, setSelectedIds] = useState<number[]>([]);

  const fetchRecipients = async (page: number, search?: string) => {
    setLoading(true);
    try {
      let data;
      if (search) {
        data = await recipientService.search(search, page, 10);
      } else {
        data = await recipientService.getAll(page, 10);
      }
      setRecipients(data);
    } catch (error) {
      console.error("Failed to fetch recipients:", error);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchRecipients(currentPage, searchQuery);
  }, [currentPage]);

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    setCurrentPage(0);
    fetchRecipients(0, searchQuery);
  };

  const handleDelete = async (id: number) => {
    if (confirm("Are you sure you want to delete this recipient?")) {
      try {
        await recipientService.delete(id);
        fetchRecipients(currentPage, searchQuery);
      } catch (error) {
        console.error("Failed to delete recipient:", error);
      }
    }
  };

  const handleExport = async () => {
    try {
      const blob = await recipientService.export(
        selectedIds.length > 0 ? selectedIds : undefined
      );
      const url = window.URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = `recipients-${new Date().toISOString().split("T")[0]}.csv`;
      a.click();
      window.URL.revokeObjectURL(url);
    } catch (error) {
      console.error("Failed to export recipients:", error);
    }
  };

  const toggleSelect = (id: number) => {
    setSelectedIds((prev) =>
      prev.includes(id) ? prev.filter((i) => i !== id) : [...prev, id]
    );
  };

  const toggleSelectAll = () => {
    if (recipients) {
      if (selectedIds.length === recipients.content.length) {
        setSelectedIds([]);
      } else {
        setSelectedIds(recipients.content.map((r) => r.id));
      }
    }
  };

  return (
    <div>
      <Header
        title="Recipients"
        description="Manage your email recipients"
        actions={
          <div className="flex gap-2">
            <Button variant="outline" onClick={handleExport}>
              <Download className="h-4 w-4 mr-2" />
              Export
            </Button>
            <Link href="/recipients/import">
              <Button variant="outline">
                <Upload className="h-4 w-4 mr-2" />
                Import
              </Button>
            </Link>
            <Link href="/recipients/create">
              <Button>
                <Plus className="h-4 w-4 mr-2" />
                Add Recipient
              </Button>
            </Link>
          </div>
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
                  placeholder="Search by email, name, or company..."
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

        {/* Table */}
        <Card>
          {loading ? (
            <div className="flex justify-center py-12">
              <Spinner size="lg" />
            </div>
          ) : recipients?.content.length === 0 ? (
            <EmptyState
              icon={Users}
              title="No recipients found"
              description="Add your first recipient or import from a CSV file."
              actionLabel="Add Recipient"
              onAction={() => router.push("/recipients/create")}
            />
          ) : (
            <>
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead className="w-12">
                      <input
                        type="checkbox"
                        checked={
                          recipients?.content.length === selectedIds.length &&
                          selectedIds.length > 0
                        }
                        onChange={toggleSelectAll}
                        className="h-4 w-4 rounded border-gray-300"
                      />
                    </TableHead>
                    <TableHead>Contact</TableHead>
                    <TableHead>Tags</TableHead>
                    <TableHead>Status</TableHead>
                    <TableHead>Bounces</TableHead>
                    <TableHead>Created</TableHead>
                    <TableHead className="w-[80px]">Actions</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {recipients?.content.map((recipient) => (
                    <TableRow key={recipient.id}>
                      <TableCell>
                        <input
                          type="checkbox"
                          checked={selectedIds.includes(recipient.id)}
                          onChange={() => toggleSelect(recipient.id)}
                          className="h-4 w-4 rounded border-gray-300"
                        />
                      </TableCell>
                      <TableCell>
                        <Link href={`/recipients/${recipient.id}`} className="block hover:underline">
                          <p className="font-medium text-gray-900">
                            {recipient.fullName || "-"}
                          </p>
                          <p className="text-sm text-gray-500">
                            {recipient.email}
                          </p>
                          {recipient.company && (
                            <p className="text-xs text-gray-400">
                              {recipient.company}
                            </p>
                          )}
                        </Link>
                      </TableCell>
                      <TableCell>
                        <div className="flex flex-wrap gap-1">
                          {recipient.tags?.slice(0, 3).map((tag) => (
                            <Badge key={tag} variant="secondary">
                              {tag}
                            </Badge>
                          ))}
                          {recipient.tags?.length > 3 && (
                            <Badge variant="secondary">
                              +{recipient.tags.length - 3}
                            </Badge>
                          )}
                        </div>
                      </TableCell>
                      <TableCell>
                        <div className="flex flex-col gap-1">
                          <Badge
                            variant={recipient.isActive ? "success" : "danger"}
                          >
                            {recipient.isActive ? "Active" : "Inactive"}
                          </Badge>
                          {!recipient.isSubscribed && (
                            <Badge variant="warning">Unsubscribed</Badge>
                          )}
                        </div>
                      </TableCell>
                      <TableCell>
                        {recipient.bounceCount > 0 ? (
                          <span className="text-red-600 font-medium">
                            {recipient.bounceCount}
                          </span>
                        ) : (
                          <span className="text-gray-400">0</span>
                        )}
                      </TableCell>
                      <TableCell className="text-sm text-gray-500">
                        {formatDateTime(recipient.createdAt)}
                      </TableCell>
                      <TableCell>
                        <div className="flex items-center gap-1">
                          <Link href={`/recipients/${recipient.id}/edit`}>
                            <Button variant="ghost" size="icon">
                              <Pencil className="h-4 w-4" />
                            </Button>
                          </Link>
                          <Button
                            variant="ghost"
                            size="icon"
                            onClick={() => handleDelete(recipient.id)}
                          >
                            <Trash2 className="h-4 w-4 text-red-500" />
                          </Button>
                        </div>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>

              {recipients && recipients.totalPages > 1 && (
                <Pagination
                  currentPage={recipients.pageNumber}
                  totalPages={recipients.totalPages}
                  onPageChange={setCurrentPage}
                  isFirst={recipients.isFirst}
                  isLast={recipients.isLast}
                />
              )}
            </>
          )}
        </Card>
      </div>
    </div>
  );
}
