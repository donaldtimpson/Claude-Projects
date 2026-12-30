import Link from "next/link";
import Image from "next/image";
import type { Metadata } from "next";
import { CONTACT_EMAIL } from "@/lib/legal";
import { LYCEUM_APP } from "@/lib/apps";
import AppAvailability from "@/components/AppAvailability";

export const metadata: Metadata = {
  title: "The Lyceum app",
  description:
    "The Timpson Lyceum for iPhone and iPad: lectures, notes, quizzes, course tests, daily review, drills and the Hall of Scholars, with one account and progress shared with the website. Free, no ads.",
};

const link = "text-gold-300 hover:text-gold-400 transition-colors";

export default function LyceumAppPage() {
  return (
    <main className="flex-1">
      <header className="border-b border-crimson-700 py-4">
        <div className="max-w-3xl mx-auto px-6">
          <Link href="/apps" className="text-sm text-parchment-dim hover:text-parchment transition-colors">
            ← Apps
          </Link>
        </div>
      </header>

      <div className="max-w-3xl mx-auto px-6 py-14 space-y-12">
        {/* Hero */}
        <div className="flex flex-col sm:flex-row sm:items-center gap-6">
          <Image
            src={LYCEUM_APP.icon}
            alt="The Timpson Lyceum app icon"
            width={104}
            height={104}
            className="rounded-3xl shrink-0"
            priority
          />
          <div className="space-y-2">
            <p className="eyebrow text-gold-400">Timpson Lyceum · Apps</p>
            <h1 className="font-bold text-4xl text-parchment leading-tight">The Timpson Lyceum</h1>
            <p className="text-parchment-dim text-lg">The courses, in your pocket.</p>
          </div>
        </div>

        <p className="text-parchment-dim text-lg leading-relaxed">
          Everything on this website, made for iPhone and iPad: the same complete courses in
          mathematics, physics, logic, and philosophy, the same notes and quizzes, and the same
          account. Start a lecture on your laptop and pick it up on your phone.
        </p>

        <AppAvailability app={LYCEUM_APP} />

        <Section title="What's inside">
          <List
            items={[
              ["Lectures", "Every course as a complete lecture series, in order, with chapter markers so you can find the part you need."],
              ["Notes", "Companion notes for most lectures, with the mathematics properly typeset, to read instead of scrub through."],
              ["Quizzes and course tests", "Ten questions per lecture and a test for each course, with an explanation on every answer."],
              ["Daily review", "Questions you have answered come back in one daily deck across all your courses, just as they start to fade."],
              ["Practice drills", "Grammar, geography, arithmetic, trigonometry and more. Drills run on the device, so they work with no connection."],
              ["Hall of Scholars", "Streaks, badges, and your place among the Lyceum's students."],
            ]}
          />
        </Section>

        <Section title="One account, everywhere">
          <p>
            Sign in with the same email and password you use on this website. Your progress, streak,
            badges, and review queue sync both ways, so whichever you pick up, you are where you left
            off. Anything you finish offline is saved and synced when you are back online.
          </p>
        </Section>

        <Section title="Free, and nothing sold">
          <p>
            No ads, no purchases, no subscription, and no trackers. Your account exists to keep your
            progress, and nothing about you is sold or shared for advertising. Read the full{" "}
            <Link href="/privacy" className={link}>
              privacy policy
            </Link>
            .
          </p>
          <p>
            You can delete your account, and everything attached to it, at any time: in the app under{" "}
            <span className="text-parchment">Progress → Settings → Delete account</span>, or{" "}
            <Link href="/account/delete" className={link}>
              here on the website
            </Link>
            .
          </p>
        </Section>

        <Section title="Support">
          <p>
            Questions, trouble, or an idea? See the{" "}
            <Link href="/support" className={link}>
              support page
            </Link>{" "}
            or write to{" "}
            <a href={`mailto:${CONTACT_EMAIL}`} className={link}>
              {CONTACT_EMAIL}
            </a>{" "}
            and you will get a real answer — the Lyceum is run by one person.
          </p>
        </Section>
      </div>
    </main>
  );
}

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="space-y-4">
      <h2 className="section-title">{title}</h2>
      <div className="space-y-4 text-sm text-parchment-dim leading-relaxed">{children}</div>
    </section>
  );
}

function List({ items }: { items: [string, string][] }) {
  return (
    <ul className="space-y-3">
      {items.map(([label, body]) => (
        <li key={label}>
          <span className="text-parchment">{label}.</span> {body}
        </li>
      ))}
    </ul>
  );
}
