import Link from "next/link";
import type { Metadata } from "next";
import { CONTACT_EMAIL } from "@/lib/legal";

// Ludus is a separate app from the Lyceum courses: no account, no network, nothing
// collected. Like Sound It Out it gets its own policy rather than reusing the
// Lyceum's, which is account-based. This URL is the one App Review reads.
const UPDATED = "December 30, 2026";

export const metadata: Metadata = {
  title: "Ludus — Privacy Policy",
  description: "Ludus collects nothing and has no network connection. Here is exactly what that means.",
  // No Smart App Banner: this page is about Ludus, not the Lyceum app.
  itunes: null,
};

export default function LudusPrivacyPage() {
  return (
    <main className="flex-1">
      <header className="border-b border-crimson-700 py-4">
        <div className="max-w-3xl mx-auto px-6">
          <Link href="/apps/ludus" className="text-sm text-parchment-dim hover:text-parchment transition-colors">
            ← Ludus
          </Link>
        </div>
      </header>

      <div className="max-w-3xl mx-auto px-6 py-10 space-y-10">
        <div>
          <h1 className="font-bold text-2xl text-parchment mb-1">Ludus — Privacy Policy</h1>
          <p className="text-parchment-dim text-sm">Last updated {UPDATED}</p>
        </div>

        <Section title="The short version">
          <p className="text-parchment">
            Ludus collects no data. None. It has no network connection at all.
          </p>
          <p>
            Ludus is a set of learning games for children. It was built so there is nothing to
            protect and nothing to ask permission for: the app never sends, uploads, or receives
            anything, and it contains no advertising, no analytics, no in-app purchases, and no
            third-party SDKs. It asks for no permissions: no microphone, camera, photos, location,
            contacts, or notifications.
          </p>
        </Section>

        <Section title="What the app stores">
          <p>
            Everything the app remembers is stored only on your device, in the app&apos;s own
            storage:
          </p>
          <ul className="list-disc pl-5 space-y-2">
            <li>
              Each player&apos;s name or nickname (or just an animal, for a child who can&apos;t type
              yet) and their seal, so brothers and sisters can share one device.
            </li>
            <li>Game progress: levels reached, laurels won, the coins earned and the album cards collected.</li>
            <li>
              Prizes a grown-up writes for the family, and the grown-up PIN that protects them.
            </li>
            <li>Settings, such as sound on or off and relaxed timing.</li>
          </ul>
          <p>
            None of it ever leaves the device. Deleting the app deletes all of it. Nothing is tied to
            an account, because there are no accounts.
          </p>
        </Section>

        <Section title="Children's privacy">
          <p>
            Ludus is designed for children and complies with the U.S. Children&apos;s Online Privacy
            Protection Act (COPPA) and Apple&apos;s Kids Category requirements. It collects no
            personal information from anyone, children included. There are no links out of the app,
            no purchases, no chat, no leaderboards, and no way to contact anyone from inside it. The
            only grown-up area, where real-world prizes are written and handed out, is behind a
            grown-up PIN.
          </p>
        </Section>

        <Section title="Third parties">
          <p>There are none. No data is shared with anyone, because no data is collected.</p>
        </Section>

        <Section title="Changes">
          <p>
            If this policy ever changes, the updated version will be posted at this address with a new
            date above.
          </p>
        </Section>

        <Section title="Contact">
          <p>
            Questions about this policy? Write to{" "}
            <a href={`mailto:${CONTACT_EMAIL}`} className="text-gold-300 hover:text-gold-400 transition-colors">
              {CONTACT_EMAIL}
            </a>
            .
          </p>
        </Section>
      </div>
    </main>
  );
}

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="space-y-4">
      <h2 className="section-title">
        {title}
      </h2>
      <div className="space-y-4 text-sm text-parchment-dim leading-relaxed">{children}</div>
    </section>
  );
}
