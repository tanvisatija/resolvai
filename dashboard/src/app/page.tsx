import Link from "next/link";
import { Button } from "@/components/ui/Button";
import {
  ArrowRight,
  BarChart3,
  Clock,
  Shield,
  Users,
} from "lucide-react";

export default function LandingPage() {
  return (
    <div className="min-h-screen bg-canvas">
      <header className="border-b border-border bg-surface">
        <div className="mx-auto flex max-w-content items-center justify-between px-6 py-4">
          <span className="font-heading text-lg font-semibold text-primary">
            ResolveAI
          </span>
          <nav className="flex items-center gap-4" aria-label="Main">
            <Link
              href="/sign-in"
              className="text-sm text-ink-muted hover:text-ink focus-visible:outline-none focus-visible:ring-[var(--focus-ring)] rounded-sm px-2 py-1"
            >
              Sign in
            </Link>
            <Link href="/register">
              <Button>Get started</Button>
            </Link>
          </nav>
        </div>
      </header>

      <main>
        <section className="mx-auto max-w-content px-6 py-20 lg:py-28">
          <div className="max-w-2xl">
            <p className="text-sm font-medium text-primary mb-4">
              Support operations, restructured
            </p>
            <h1 className="font-heading text-3xl lg:text-4xl font-semibold text-ink leading-tight">
              Resolve tickets faster with intelligent routing and SLA visibility
            </h1>
            <p className="mt-6 text-lg text-ink-muted leading-relaxed">
              ResolveAI connects customers, engineers, and managers in one
              workspace — with real-time SLA tracking, knowledge base integration,
              and AI-assisted troubleshooting built for enterprise teams.
            </p>
            <div className="mt-10 flex flex-wrap gap-4">
              <Link href="/register">
                <Button className="h-11 px-6">
                  Start free trial
                  <ArrowRight className="h-4 w-4" aria-hidden="true" />
                </Button>
              </Link>
              <Link href="/sign-in">
                <Button variant="secondary" className="h-11 px-6">
                  Sign in to portal
                </Button>
              </Link>
            </div>
          </div>
        </section>

        <section className="border-t border-border bg-surface">
          <div className="mx-auto max-w-content px-6 py-16">
            <h2 className="font-heading text-xl font-semibold text-ink mb-10">
              Built for every role in support
            </h2>
            <div className="grid gap-8 md:grid-cols-2 lg:grid-cols-4">
              {[
                {
                  icon: Users,
                  title: "Customer portal",
                  desc: "Submit tickets, track progress, and search the knowledge base without email chains.",
                },
                {
                  icon: Clock,
                  title: "Engineer workspace",
                  desc: "Work queue with SLA countdowns, internal notes, and AI troubleshooting suggestions.",
                },
                {
                  icon: Shield,
                  title: "SLA command center",
                  desc: "Managers monitor at-risk tickets, team workload, and compliance in real time.",
                },
                {
                  icon: BarChart3,
                  title: "Operations analytics",
                  desc: "Volume trends, category breakdowns, and engineer performance metrics.",
                },
              ].map(({ icon: Icon, title, desc }) => (
                <article key={title} className="rounded-lg border border-border p-6">
                  <Icon className="h-8 w-8 text-primary mb-4" aria-hidden="true" />
                  <h3 className="font-heading text-base font-semibold text-ink">
                    {title}
                  </h3>
                  <p className="mt-2 text-sm text-ink-muted leading-relaxed">{desc}</p>
                </article>
              ))}
            </div>
          </div>
        </section>

        <section className="border-t border-border">
          <div className="mx-auto max-w-content px-6 py-16 text-center">
            <h2 className="font-heading text-xl font-semibold text-ink">
              Ready to streamline your support operations?
            </h2>
            <p className="mt-3 text-ink-muted">
              Deploy with Docker Compose or connect to your existing backend.
            </p>
            <Link href="/register" className="inline-block mt-8">
              <Button>Create your account</Button>
            </Link>
          </div>
        </section>
      </main>

      <footer className="border-t border-border bg-surface py-8">
        <div className="mx-auto max-w-content px-6 flex flex-wrap justify-between gap-4 text-sm text-ink-muted">
          <span>© {new Date().getFullYear()} ResolveAI</span>
          <nav className="flex gap-6" aria-label="Footer">
            <Link href="/sign-in" className="hover:text-ink">
              Sign in
            </Link>
            <Link href="/register" className="hover:text-ink">
              Register
            </Link>
          </nav>
        </div>
      </footer>
    </div>
  );
}
