import Link from "next/link";
import Image from "next/image";
import type { Metadata } from "next";
import { CONTACT_EMAIL } from "@/lib/legal";

// Ludus's App Store Support URL. Mirrors /jr/sound-it-out: what the app is, its privacy
// promise, and how to get help.
export const metadata: Metadata = {
  title: "Ludus",
  description:
    "Ludus: 40 learning games for kids ages 7–12, made by a teacher for his own children. Math, reading, geography, science, history, logic, money and music — ad-free, offline, nothing collected.",
};

export default function LudusPage() {
  return (
    <main className="flex-1">
      <header className="border-b border-crimson-700 py-4">
        <div className="max-w-3xl mx-auto px-6">
          <Link href="/jr" className="text-sm text-parchment-dim hover:text-parchment transition-colors">
            ← Lyceum Jr
          </Link>
        </div>
      </header>

      <div className="max-w-3xl mx-auto px-6 py-14 space-y-12">
        {/* Hero */}
        <div className="flex flex-col sm:flex-row sm:items-center gap-6">
          <Image
            src="/jr/ludus.png"
            alt="Ludus app icon"
            width={104}
            height={104}
            className="rounded-3xl shrink-0"
            priority
          />
          <div className="space-y-2">
            <p className="font-ui font-semibold text-xs tracking-[0.06em] uppercase text-gold-400">
              Timpson Lyceum Jr
            </p>
            <h1 className="font-bold text-4xl text-parchment leading-tight">Ludus</h1>
            <p className="text-parchment-dim text-lg">Learning games for kids, ages 7–12.</p>
          </div>
        </div>

        <p className="text-parchment-dim text-lg leading-relaxed">
          I&rsquo;m a teacher, and I made Ludus for my own children: the games I want them to play,
          to get real general knowledge into them early in a way they enjoy. In Latin,{" "}
          <em>ludus</em> means both &ldquo;play&rdquo; and &ldquo;school&rdquo;, and the app&rsquo;s
          motto, <em>Disce ludendo</em>, means &ldquo;learn by playing&rdquo;.
        </p>

        <p className="text-parchment-dim text-lg leading-relaxed">
          The games live in a painted Roman province with eight landmarks, and every landmark is a
          world of five games: forty in all. Each game starts easy enough for a seven-year-old and keeps
          climbing until a sharp twelve-year-old finds it hard. Everything is read aloud, so a child
          who is still learning to read can play too.
        </p>

        {/* App Store — no link yet; swap in the badge/link once live */}
        <div className="rounded-xl border border-crimson-700 bg-crimson-900/40 px-5 py-4">
          <p className="text-parchment text-sm">
            <span className="text-gold-300">Coming soon to the App Store</span> — for iPhone and iPad.
          </p>
        </div>

        <Section title="The eight worlds">
          <List
            items={[
              ["The Temple — Math", "Number lines, times tables, fractions and balancing equations."],
              ["The Lighthouse — Geography", "Continents, countries, flags and capitals on a real world map."],
              ["The Library — Reading and writing", "Sounds, spelling, kinds of words, sentences and synonyms."],
              ["The Colosseum — Logic", "Clues, patterns, simple coding and seating puzzles."],
              ["Mount Vesuvius — Science", "Melting and freezing, sink or float, balance and animals."],
              ["The Forum — History", "Roman numerals, archaeology, Latin roots and Caesar's cipher."],
              ["The Market — Money", "Coins, making change, telling time, measuring and smart shopping."],
              ["The Theatre — Music", "Melody, rhythm, tempo and dynamics."],
            ]}
          />
        </Section>

        <Section title="Made for families">
          <List
            items={[
              ["Fair rewards", "Every game pays the same coins for the same effort. Coins buy picture-fact cards for an album; each card is earned for good by answering its question."],
              ["Several children", "Brothers and sisters can share one device, each with their own seal and progress, and two can play head to head on one iPad."],
              ["Real prizes", "Grown-ups can write real-world prizes (“pick tonight's dinner”) that children save up for. That area sits behind a grown-up PIN."],
              ["Gentle by design", "No ads, no purchases, no timers that punish, and every miss shows the right answer."],
            ]}
          />
        </Section>

        <Section title="Private by design">
          <p>
            Ludus has no network connection at all. Nothing is collected, nothing is uploaded, nothing
            is stored off your device — ever. It asks for no permissions. Read the full{" "}
            <Link href="/jr/ludus/privacy" className="text-gold-300 hover:text-gold-400 transition-colors">
              privacy policy
            </Link>
            .
          </p>
        </Section>

        <Section title="Support">
          <p>
            Questions, trouble, or an idea? Write to{" "}
            <a href={`mailto:${CONTACT_EMAIL}`} className="text-gold-300 hover:text-gold-400 transition-colors">
              {CONTACT_EMAIL}
            </a>{" "}
            and you will get a real answer — the Lyceum is run by one person.
          </p>
          <p>
            Forgot the prizes PIN? Open the device&apos;s Settings app, scroll to Ludus, turn on
            &ldquo;Reset prizes PIN&rdquo;, then go back to Ludus and choose a new one. Prizes and
            claims are kept.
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
