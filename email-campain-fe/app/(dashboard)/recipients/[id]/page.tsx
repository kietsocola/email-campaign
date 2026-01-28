"use client";

import { useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import Link from "next/link";
import { ArrowLeft, Pencil, Mail, Phone, Building2, Tag, Clock, CheckCircle, XCircle } from "lucide-react";
import { Header } from "@/components/layout/header";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { recipientService } from "@/services/recipient-service";
import { Recipient } from "@/types";
import { formatDateTime } from "@/lib/utils";

export default function RecipientDetailPage() {
  const params = useParams();
  const router = useRouter();
  const recipientId = Number(params.id);

  const [recipient, setRecipient] = useState<Recipient | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const fetchRecipient = async () => {
      try {
        const data = await recipientService.getById(recipientId);
        setRecipient(data);
      } catch (error) {
        console.error("Failed to fetch recipient:", error);
      } finally {
        setLoading(false);
      }
    };
    fetchRecipient();
  }, [recipientId]);

  const handleDelete = async () => {
    if (confirm("Are you sure you want to delete this recipient?")) {
      try {
        await recipientService.delete(recipientId);
        router.push("/recipients");
      } catch (error) {
        console.error("Failed to delete recipient:", error);
      }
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
        title={recipient.fullName || recipient.email}
        description="Recipient details"
        actions={
          <div className="flex gap-2">
            <Link href={`/recipients/${recipientId}/edit`}>
              <Button variant="outline">
                <Pencil className="h-4 w-4 mr-2" />
                Edit
              </Button>
            </Link>
            <Button variant="destructive" onClick={handleDelete}>
              Delete
            </Button>
            <Button variant="outline" onClick={() => router.back()}>
              <ArrowLeft className="h-4 w-4 mr-2" />
              Back
            </Button>
          </div>
        }
      />

      <div className="p-6">
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          {/* Main Info */}
          <div className="lg:col-span-2 space-y-6">
            {/* Contact Card */}
            <Card>
              <CardHeader>
                <CardTitle className="flex items-center justify-between">
                  Contact Information
                  <div className="flex gap-2">
                    <Badge variant={recipient.isActive ? "success" : "default"}>
                      {recipient.isActive ? "Active" : "Inactive"}
                    </Badge>
                    <Badge variant={recipient.isSubscribed ? "success" : "default"}>
                      {recipient.isSubscribed ? "Subscribed" : "Unsubscribed"}
                    </Badge>
                  </div>
                </CardTitle>
              </CardHeader>
              <CardContent className="space-y-4">
                <div className="flex items-center gap-3">
                  <div className="p-2 bg-blue-100 rounded-lg">
                    <Mail className="h-5 w-5 text-blue-600" />
                  </div>
                  <div>
                    <p className="text-sm text-gray-500">Email</p>
                    <p className="font-medium">{recipient.email}</p>
                  </div>
                </div>

                {recipient.phone && (
                  <div className="flex items-center gap-3">
                    <div className="p-2 bg-emerald-100 rounded-lg">
                      <Phone className="h-5 w-5 text-emerald-600" />
                    </div>
                    <div>
                      <p className="text-sm text-gray-500">Phone</p>
                      <p className="font-medium">{recipient.phone}</p>
                    </div>
                  </div>
                )}

                {recipient.company && (
                  <div className="flex items-center gap-3">
                    <div className="p-2 bg-violet-100 rounded-lg">
                      <Building2 className="h-5 w-5 text-violet-600" />
                    </div>
                    <div>
                      <p className="text-sm text-gray-500">Company</p>
                      <p className="font-medium">{recipient.company}</p>
                    </div>
                  </div>
                )}

                {recipient.fullName && (
                  <div className="pt-2 border-t">
                    <p className="text-sm text-gray-500">Full Name</p>
                    <p className="font-medium">{recipient.fullName}</p>
                  </div>
                )}
              </CardContent>
            </Card>

            {/* Tags */}
            {recipient.tags && recipient.tags.length > 0 && (
              <Card>
                <CardHeader>
                  <CardTitle className="flex items-center gap-2">
                    <Tag className="h-5 w-5" />
                    Tags
                  </CardTitle>
                </CardHeader>
                <CardContent>
                  <div className="flex flex-wrap gap-2">
                    {recipient.tags.map((tag) => (
                      <Badge key={tag} variant="secondary">
                        {tag}
                      </Badge>
                    ))}
                  </div>
                </CardContent>
              </Card>
            )}

            {/* Metadata */}
            {recipient.metadata && Object.keys(recipient.metadata).length > 0 && (
              <Card>
                <CardHeader>
                  <CardTitle>Custom Fields</CardTitle>
                </CardHeader>
                <CardContent>
                  <div className="grid grid-cols-2 gap-4">
                    {Object.entries(recipient.metadata).map(([key, value]) => (
                      <div key={key}>
                        <p className="text-sm text-gray-500">{key}</p>
                        <p className="font-medium">{String(value)}</p>
                      </div>
                    ))}
                  </div>
                </CardContent>
              </Card>
            )}
          </div>

          {/* Sidebar */}
          <div className="space-y-6">
            {/* Status Card */}
            <Card>
              <CardHeader>
                <CardTitle>Status</CardTitle>
              </CardHeader>
              <CardContent className="space-y-4">
                <div className="flex items-center justify-between">
                  <span className="text-sm text-gray-500">Active Status</span>
                  {recipient.isActive ? (
                    <div className="flex items-center gap-1 text-emerald-600">
                      <CheckCircle className="h-4 w-4" />
                      <span className="text-sm font-medium">Active</span>
                    </div>
                  ) : (
                    <div className="flex items-center gap-1 text-gray-500">
                      <XCircle className="h-4 w-4" />
                      <span className="text-sm font-medium">Inactive</span>
                    </div>
                  )}
                </div>

                <div className="flex items-center justify-between">
                  <span className="text-sm text-gray-500">Subscription</span>
                  {recipient.isSubscribed ? (
                    <div className="flex items-center gap-1 text-emerald-600">
                      <CheckCircle className="h-4 w-4" />
                      <span className="text-sm font-medium">Subscribed</span>
                    </div>
                  ) : (
                    <div className="flex items-center gap-1 text-gray-500">
                      <XCircle className="h-4 w-4" />
                      <span className="text-sm font-medium">Unsubscribed</span>
                    </div>
                  )}
                </div>

                <div className="flex items-center justify-between">
                  <span className="text-sm text-gray-500">Bounce Count</span>
                  <Badge variant={recipient.bounceCount > 0 ? "danger" : "default"}>
                    {recipient.bounceCount}
                  </Badge>
                </div>
              </CardContent>
            </Card>

            {/* Timestamps */}
            <Card>
              <CardHeader>
                <CardTitle className="flex items-center gap-2">
                  <Clock className="h-5 w-5" />
                  Timeline
                </CardTitle>
              </CardHeader>
              <CardContent className="space-y-3">
                <div>
                  <p className="text-sm text-gray-500">Created</p>
                  <p className="font-medium">{formatDateTime(recipient.createdAt)}</p>
                </div>
                <div>
                  <p className="text-sm text-gray-500">Updated</p>
                  <p className="font-medium">{formatDateTime(recipient.updatedAt)}</p>
                </div>
              </CardContent>
            </Card>
          </div>
        </div>
      </div>
    </div>
  );
}
