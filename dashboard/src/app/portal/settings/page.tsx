"use client";

import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { apiFetch } from "@/lib/api";
import type { User } from "@/lib/types";
import { PageHeader } from "@/components/PageHeader";
import { Input } from "@/components/ui/Input";
import { Button } from "@/components/ui/Button";
import { SkeletonCard } from "@/components/Skeleton";
import { ErrorState } from "@/components/ErrorState";
import { useState } from "react";
import { ApiRequestError } from "@/lib/api";

const schema = z.object({
  firstName: z.string().min(1),
  lastName: z.string().min(1),
});

type FormData = z.infer<typeof schema>;

export default function SettingsPage() {
  const queryClient = useQueryClient();
  const [success, setSuccess] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["user", "me"],
    queryFn: () => apiFetch<User>("/users/me"),
  });

  const {
    register,
    handleSubmit,
    formState: { isSubmitting },
  } = useForm<FormData>({
    resolver: zodResolver(schema),
    values: data
      ? { firstName: data.firstName ?? "", lastName: data.lastName ?? "" }
      : undefined,
  });

  const updateProfile = useMutation({
    mutationFn: (body: FormData) =>
      apiFetch<User>("/users/me", { method: "PATCH", body }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["user", "me"] });
      setSuccess(true);
      setError(null);
    },
    onError: (e) => {
      if (e instanceof ApiRequestError) setError(e.message);
    },
  });

  if (isLoading) return <SkeletonCard />;
  if (isError || !data) {
    return (
      <ErrorState message="Could not load profile." onRetry={() => refetch()} />
    );
  }

  return (
    <div className="max-w-lg">
      <PageHeader title="Settings" description="Manage your account" />

      <form
        onSubmit={handleSubmit((d) => updateProfile.mutate(d))}
        className="rounded-lg border border-border bg-surface p-6 space-y-4"
      >
        {success && (
          <p className="text-sm text-teal" role="status">
            Profile updated successfully.
          </p>
        )}
        {error && (
          <p className="text-sm text-danger" role="alert">
            {error}
          </p>
        )}
        <Input label="Email" value={data.email} disabled readOnly />
        <Input label="First name" {...register("firstName")} />
        <Input label="Last name" {...register("lastName")} />
        <Button
          type="submit"
          loading={isSubmitting || updateProfile.isPending}
        >
          Save changes
        </Button>
      </form>
    </div>
  );
}
