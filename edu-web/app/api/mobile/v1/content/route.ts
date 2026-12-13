import { CONTENT_PACKS, FLAG_FILES } from "@/lib/mobile/content-packs";
import { ok } from "@/lib/mobile/respond";

// Content manifest for the mobile apps: every data pack they keep on the device, with a
// content hash. Public — drills are playable signed out. See lib/mobile/content-packs.ts.
export async function GET() {
  return ok(
    {
      packs: CONTENT_PACKS.map(({ name, file, version, bytes }) => ({
        name, file, version, bytes, url: `/api/mobile/v1/content/${name}`,
      })),
      flags: FLAG_FILES,
    },
    { headers: { "Cache-Control": "public, max-age=60, s-maxage=300" } },
  );
}
