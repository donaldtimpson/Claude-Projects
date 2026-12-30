// The Lyceum's apps: one record per app, read by /apps, each app's page, the
// home page's "Get the app" link and the Smart App Banner metadata.
//
// To mark an app live on the App Store, flip its `live` flag to true. That is the
// whole change: the "Coming soon" note becomes an App Store button everywhere.

export type AppSlug = "lyceum" | "sound-it-out" | "ludus";

export type LyceumApp = {
  slug: AppSlug;
  /** Name as shown on the site. */
  name: string;
  /** Name as listed on the App Store. */
  storeName: string;
  /** App Store (Apple) app id. */
  appStoreId: string;
  /** True once the app is approved and downloadable on the App Store. */
  live: boolean;
  /** Path under /public. */
  icon: string;
  /** This site's page for the app. */
  href: string;
  /** One-line description for cards. */
  tagline: string;
};

export function appStoreUrl(app: Pick<LyceumApp, "appStoreId">): string {
  return `https://apps.apple.com/app/id${app.appStoreId}`;
}

export const LYCEUM_APP: LyceumApp = {
  slug: "lyceum",
  name: "The Timpson Lyceum",
  storeName: "The Timpson Lyceum",
  appStoreId: "6804510418",
  live: true,
  icon: "/apps/lyceum.png",
  href: "/apps/lyceum",
  tagline:
    "The website's courses in your pocket: lectures, notes, quizzes, course tests, daily review, drills and the Hall of Scholars, with your progress synced both ways.",
};

export const SOUND_IT_OUT_APP: LyceumApp = {
  slug: "sound-it-out",
  name: "Sound It Out",
  storeName: "Sound It Out: Phonics",
  appStoreId: "6812583311",
  live: true,
  icon: "/apps/sound-it-out.png",
  href: "/apps/sound-it-out",
  tagline:
    "A phonics reading app for young children: sound out letters and words, trace them with a finger, and play.",
};

export const LUDUS_APP: LyceumApp = {
  slug: "ludus",
  name: "Ludus",
  storeName: "Ludus: Learning Games for Kids",
  appStoreId: "6854358134",
  // ↓ Flip to true when Apple approves Ludus 1.0.
  live: false,
  icon: "/apps/ludus.png",
  href: "/apps/ludus",
  tagline:
    "40 learning games for kids ages 7–12, made by a teacher for his own children: math, reading, geography, science, history, logic, money and music.",
};

/** Apps for younger learners, in the order /apps lists them. */
export const KIDS_APPS: LyceumApp[] = [SOUND_IT_OUT_APP, LUDUS_APP];
