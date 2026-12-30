import Link from "next/link";
import Image from "next/image";
import type { Metadata } from "next";
import { KIDS_APPS, LYCEUM_APP, type LyceumApp } from "@/lib/apps";

export const metadata: Metadata = {
  title: "Apps",
  description:
    "The Timpson Lyceum's apps: the Lyceum app for iPhone and iPad, plus Sound It Out and Ludus for younger learners. Free, ad-free, and made by a teacher.",
};

export default function AppsPage() {
  return (
    <main className="flex-1">
      <header className="border-b border-crimson-700 py-4">
        <div className="max-w-3xl mx-auto px-6">
          <Link href="/" className="text-sm text-parchment-dim hover:text-parchment transition-colors">
            ← The Timpson Lyceum
          </Link>
        </div>
      </header>

      <div className="max-w-3xl mx-auto px-6 py-14 space-y-12">
        <div className="space-y-4">
          <p className="eyebrow text-gold-400">Timpson Lyceum</p>
          <h1 className="font-bold text-4xl text-parchment leading-tight">Apps</h1>
          <p className="text-parchment-dim text-lg leading-relaxed">
            The Lyceum&rsquo;s courses, and a few things for its youngest learners, made to be just
            as calm and ad-free as the website.
          </p>
        </div>

        {/* The Lyceum app: first and most prominent */}
        <section className="space-y-4">
          <h2 className="section-title">The Lyceum app</h2>
          <Link
            href={LYCEUM_APP.href}
            className="group flex flex-col sm:flex-row sm:items-center gap-5 rounded-xl border-2 border-gold-500 bg-crimson-900 p-6 hover:border-gold-300 transition-colors shadow-lg shadow-gold-500/10"
          >
            <Image
              src={LYCEUM_APP.icon}
              alt="The Timpson Lyceum app icon"
              width={96}
              height={96}
              className="rounded-3xl shrink-0"
              priority
            />
            <div className="min-w-0 space-y-2">
              <p className="text-2xl font-semibold text-parchment group-hover:text-gold-300 transition-colors">
                {LYCEUM_APP.name}
              </p>
              <p className="text-parchment-dim leading-relaxed">{LYCEUM_APP.tagline}</p>
              <p className="text-xs text-parchment-dim">
                Free · No ads · iPhone and iPad · Same account as the website
              </p>
              <p className="text-sm font-ui font-semibold text-gold-300">Learn more →</p>
            </div>
          </Link>
        </section>

        <section className="space-y-4">
          <h2 className="section-title">For younger learners</h2>
          {KIDS_APPS.map((app) => (
            <AppCard key={app.slug} app={app} />
          ))}
        </section>

        <p className="text-parchment-dim text-sm leading-relaxed">
          More is on the way. Everything from the Lyceum, at every age, stays free, private, and made
          by a teacher.
        </p>
      </div>
    </main>
  );
}

function AppCard({ app }: { app: LyceumApp }) {
  return (
    <Link
      href={app.href}
      className="group flex items-start sm:items-center gap-5 rounded-xl border border-crimson-700 bg-crimson-900/40 p-5 hover:border-gold-500 transition-colors"
    >
      <Image
        src={app.icon}
        alt={`${app.name} app icon`}
        width={72}
        height={72}
        className="rounded-2xl shrink-0"
      />
      <div className="min-w-0 space-y-1">
        <p className="text-xl font-semibold text-parchment group-hover:text-gold-300 transition-colors">
          {app.name}
        </p>
        <p className="text-parchment-dim text-sm leading-relaxed">{app.tagline}</p>
        <p className="flex flex-wrap items-baseline gap-x-2 text-sm font-ui font-semibold text-gold-300">
          <span className="whitespace-nowrap">Learn more →</span>{!app.live && <span className="text-xs font-medium text-parchment-dim whitespace-nowrap">Coming soon</span>}
        </p>
      </div>
    </Link>
  );
}
