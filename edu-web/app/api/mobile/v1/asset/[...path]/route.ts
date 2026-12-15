import { readFile } from "node:fs/promises";
import { join } from "node:path";
import { fail } from "@/lib/mobile/respond";

// Site images the mobile apps show (category covers, state flags), served through the
// app API. The site's bot protection challenges non-browser requests for static files,
// so the apps can't load /categories/*.png or /flags/*.png directly; /api/mobile/v1/* is
// not challenged. Only these folders, only PNGs. (Bundled via outputFileTracingIncludes.)
const FOLDERS = new Set(["categories", "flags"]);

export async function GET(_req: Request, { params }: { params: Promise<{ path: string[] }> }) {
  const path = (await params).path;
  if (path.length !== 2 || !FOLDERS.has(path[0]) || !/^[a-z0-9-]+\.png$/.test(path[1])) {
    return fail(404, "Not found");
  }
  try {
    const bytes = await readFile(join(process.cwd(), "public", path[0], path[1]));
    return new Response(new Uint8Array(bytes), {
      headers: { "Content-Type": "image/png", "Cache-Control": "public, max-age=86400, s-maxage=604800" },
    });
  } catch {
    return fail(404, "Not found");
  }
}
