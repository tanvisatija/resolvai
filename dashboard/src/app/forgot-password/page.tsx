"use client";

import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import Link from "next/link";
import { Input } from "@/components/ui/Input";
import { Button } from "@/components/ui/Button";
import { apiFetch } from "@/lib/api";
import { ApiRequestError } from "@/lib/api";
import { useState } from "react";

const schema = z.object({
  email: z.string().email("Enter a valid email"),
});

type FormData = z.infer<typeof schema>;

export default function ForgotPasswordPage() {
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState(false);

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<FormData>({ resolver: zodResolver(schema) });

  const onSubmit = async (data: FormData) => {
    setError(null);
    try {
      await apiFetch("/auth/forgot-password", {
        method: "POST",
        body: data,
        skipAuth: true,
      });
      setSuccess(true);
    } catch (e) {
      if (e instanceof ApiRequestError) {
        setError(e.message);
      } else {
        setError("Request failed. Please try again.");
      }
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-canvas px-4">
      <div className="w-full max-w-md">
        <div className="text-center mb-8">
          <Link href="/" className="font-heading text-xl font-semibold text-primary">
            ResolveAI
          </Link>
          <h1 className="mt-6 font-heading text-2xl font-semibold text-ink">
            Reset password
          </h1>
        </div>

        {success ? (
          <div className="rounded-lg border border-border bg-surface p-6 space-y-4">
            <p className="text-sm text-ink">
              If an account exists for that email, a reset link has been sent.
            </p>
            <div className="rounded-md bg-surface-subtle p-4 text-xs text-ink-muted">
              <p className="font-medium text-ink mb-2">Development flow</p>
              <p>
                In development, the backend logs the password reset link to the
                console instead of sending email. Check your backend logs for a
                URL containing the reset token, then use{" "}
                <code className="font-mono">POST /auth/reset-password</code> with
                the token and new password.
              </p>
            </div>
            <Link href="/sign-in">
              <Button variant="secondary" className="w-full">
                Back to sign in
              </Button>
            </Link>
          </div>
        ) : (
          <form
            onSubmit={handleSubmit(onSubmit)}
            className="rounded-lg border border-border bg-surface p-6 space-y-4"
            noValidate
          >
            {error && (
              <div className="rounded-md bg-danger-subtle p-3 text-sm text-danger" role="alert">
                {error}
              </div>
            )}
            <p className="text-sm text-ink-muted">
              Enter your email and we&apos;ll send reset instructions.
            </p>
            <Input
              label="Email"
              type="email"
              autoComplete="email"
              error={errors.email?.message}
              {...register("email")}
            />
            <Button type="submit" className="w-full" loading={isSubmitting}>
              Send reset link
            </Button>
          </form>
        )}

        <p className="mt-6 text-center text-sm text-ink-muted">
          <Link href="/sign-in" className="text-primary hover:underline">
            Back to sign in
          </Link>
        </p>
      </div>
    </div>
  );
}
