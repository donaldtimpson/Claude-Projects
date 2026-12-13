import { getUserId } from "@/lib/current-user";
import { getScholarByHandle } from "@/lib/gamification/engine";
import { ok, fail } from "@/lib/mobile/respond";

export async function GET(
  req: Request,
  { params }: { params: Promise<{ handle: string }> },
) {
  const { handle } = await params;
  const scholar = await getScholarByHandle(handle, await getUserId(req));
  if (!scholar) return fail(404, "Scholar not found.");
  return ok({ scholar });
}
