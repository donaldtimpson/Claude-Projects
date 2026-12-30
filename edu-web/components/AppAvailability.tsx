import { appStoreUrl, type LyceumApp } from "@/lib/apps";

// Where to get an app: an App Store button once it is live (a "coming soon" note
// until then), plus the Google Play note. A plain site-styled button, not Apple's
// badge artwork, which the site doesn't carry.
export default function AppAvailability({ app }: { app: LyceumApp }) {
  return (
    <div className="rounded-xl border border-crimson-700 bg-crimson-900/40 px-5 py-4 space-y-3">
      {app.live ? (
        <div className="flex flex-col sm:flex-row sm:items-center gap-3 sm:gap-4">
          <a
            href={appStoreUrl(app)}
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex items-center justify-center gap-2 rounded-lg bg-gold-500 hover:bg-gold-400 text-crimson-950 font-ui font-semibold text-sm px-5 py-2.5 transition-colors w-fit whitespace-nowrap"
          >
            Download on the App Store
            <span aria-hidden="true">↗</span>
          </a>
          <p className="text-parchment-dim text-sm">Free, for iPhone and iPad.</p>
        </div>
      ) : (
        <p className="text-parchment text-sm">
          <span className="text-gold-300">Coming soon to the App Store</span> — for iPhone and iPad.
        </p>
      )}
      <p className="text-parchment-dim text-sm">
        <span className="text-parchment">Android:</span> coming soon to Google Play.
      </p>
    </div>
  );
}
