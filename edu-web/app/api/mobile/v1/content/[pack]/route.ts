import { contentPack } from "@/lib/mobile/content-packs";
import { fail } from "@/lib/mobile/respond";

// One content pack's JSON, exactly as hashed in the manifest. Its URL never changes, so
// the ETag (the pack's version) lets clients and the CDN revalidate cheaply.
export async function GET(req: Request, { params }: { params: Promise<{ pack: string }> }) {
  const pack = contentPack((await params).pack);
  if (!pack) return fail(404, "Unknown content pack");
  const etag = `"${pack.version}"`;
  const headers = { ETag: etag, "Content-Type": "application/json", "Cache-Control": "public, max-age=60, s-maxage=300" };
  if (req.headers.get("if-none-match") === etag) return new Response(null, { status: 304, headers });
  return new Response(pack.body, { headers });
}
