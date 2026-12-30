import Link from "next/link";
import type { Metadata } from "next";
import { getServerSession } from "next-auth";
import { authOptions } from "@/lib/auth";
import { db } from "@/lib/db";
import { CONTACT_EMAIL } from "@/lib/legal";
import DeleteAccountForm from "./DeleteAccountForm";

export const metadata: Metadata = {
  title: "Delete your account",
  description: "Permanently delete your Timpson Lyceum account and everything attached to it.",
};

export const dynamic = "force-dynamic";

// The same list the apps show before deleting (iOS DeleteAccountSheet).
const LOSSES = [
  "Your progress through every lecture",
  "Your quiz and drill history, and your high scores",
  "Your review queue, streak, and badges",
  "Your place in the Hall of Scholars",
  "Any comments you have posted",
  "Your class enrollment and homework submissions",
];

// Account deletion on the web, for anyone without the app to hand (and the link
// Google Play asks for). Signed out, it explains and offers sign-in; signed in, it
// asks for the typed DELETE the apps use; afterwards, it confirms.
export default async function DeleteAccountPage({
  searchParams,
}: {
  searchParams: Promise<{ done?: string }>;
}) {
  const { done } = await searchParams;
  const session = await getServerSession(authOptions);
  const user = session?.user?.id
    ? await db.user.findUnique({ where: { id: session.user.id }, select: { email: true } })
    : null;

  return (
    <main className="flex-1">
      <header className="border-b border-crimson-700 py-4">
        <div className="max-w-xl mx-auto px-6">
          <Link href="/" className="font-ui text-sm text-parchment-dim hover:text-parchment transition-colors">
            ← All Courses
          </Link>
        </div>
      </header>

      <div className="max-w-xl mx-auto px-6 py-10 space-y-6">
        <h1 className="font-bold text-2xl text-parchment">Delete your account</h1>

        {done && !user ? (
          <div className="bg-crimson-900 border border-crimson-700 rounded-xl p-6 space-y-2">
            <p className="text-parchment">Your account has been deleted.</p>
            <p className="text-parchment-dim text-sm">
              Everything attached to it is gone. Thank you for studying at the Lyceum.
            </p>
          </div>
        ) : !user ? (
          <>
            <p className="text-parchment-dim">
              How to delete your account for The Timpson Lyceum, on the website or in the Lyceum
              app for iPhone, iPad and Android. You don&apos;t need the app installed to do it.
            </p>
            <div className="bg-crimson-900 border border-crimson-700 rounded-xl p-6 space-y-4">
              <h2 className="font-semibold text-parchment">On this website</h2>
              <p className="text-parchment">
                Sign in with the account you want to delete. You will then be asked to type DELETE to
                confirm.
              </p>
              <Link
                href="/auth/signin?callbackUrl=/account/delete"
                className="inline-block font-ui font-semibold rounded-lg px-4 py-2 bg-gold-500 hover:bg-gold-400 text-crimson-950 transition-colors"
              >
                Sign in to continue
              </Link>
            </div>
            <div className="bg-crimson-900 border border-crimson-700 rounded-xl p-6 space-y-2">
              <h2 className="font-semibold text-parchment">In the app</h2>
              <p className="text-parchment-dim">
                Open <span className="text-parchment">Progress → Settings → Delete account</span>,
                type DELETE, and confirm.
              </p>
            </div>
            <div className="bg-crimson-900 border border-crimson-700 rounded-xl p-6 space-y-2">
              <h2 className="font-semibold text-parchment">By email</h2>
              <p className="text-parchment-dim">
                If you can&apos;t sign in, write to{" "}
                <a
                  href={`mailto:${CONTACT_EMAIL}?subject=${encodeURIComponent("Delete my Lyceum account")}`}
                  className="text-gold-300 hover:text-gold-400 transition-colors"
                >
                  {CONTACT_EMAIL}
                </a>{" "}
                from the email address on the account and ask for it to be deleted. It will be done
                for you, and you will get a reply when it is.
              </p>
            </div>
            <div className="space-y-2">
              <h2 className="font-semibold text-parchment">What is deleted</h2>
              <ul className="space-y-1">
                <li className="flex gap-2 text-parchment-dim">
                  <span aria-hidden>•</span>
                  <span>Your account: email address, name and @handle</span>
                </li>
                {LOSSES.map((item) => (
                  <li key={item} className="flex gap-2 text-parchment-dim">
                    <span aria-hidden>•</span>
                    <span>{item}</span>
                  </li>
                ))}
              </ul>
              <p className="text-parchment-dim text-sm">
                Deletion is immediate and permanent; nothing is kept on purpose. Copies may survive
                only in the encrypted nightly database backups, which are deleted after 30 days.
              </p>
            </div>
          </>
        ) : (
          <>
            <p className="font-bold text-xl text-red-400">This cannot be undone.</p>
            <div className="bg-crimson-900 border border-crimson-700 rounded-xl p-6 space-y-3">
              <p className="text-parchment">
                Deleting <span className="font-semibold">{user.email}</span> permanently removes:
              </p>
              <ul className="space-y-1">
                {LOSSES.map((item) => (
                  <li key={item} className="flex gap-2 text-parchment-dim">
                    <span aria-hidden>•</span>
                    <span>{item}</span>
                  </li>
                ))}
              </ul>
            </div>
            <DeleteAccountForm />
          </>
        )}
      </div>
    </main>
  );
}
