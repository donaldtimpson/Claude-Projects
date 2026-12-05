import { NextResponse } from "next/server";
import type { NextRequest } from "next/server";
import { isBlockedBot } from "@/lib/bots";

export function proxy(request: NextRequest) {
  const { pathname } = request.nextUrl;

  // Blocked crawlers get a 403 before any page code (and so the database) runs.
  // robots.txt stays reachable so a polite bot can still learn it's unwelcome.
  if (pathname !== "/robots.txt" && isBlockedBot(request.headers.get("user-agent"))) {
    return new NextResponse("Crawling is not permitted on this site.", { status: 403 });
  }

  if (!pathname.startsWith("/admin")) return NextResponse.next();
  if (pathname === "/admin/login") return NextResponse.next();

  const cookie = request.cookies.get("admin_auth")?.value;
  const expected = process.env.ADMIN_PASSWORD;

  if (cookie === expected) return NextResponse.next();

  const loginUrl = new URL("/admin/login", request.url);
  return NextResponse.redirect(loginUrl);
}

// Every route except build assets and static files (the bot check needs to see
// page and API requests; the admin guard above only acts on /admin).
export const config = {
  matcher: ["/((?!_next/static|_next/image|favicon.ico|.*\\.(?:png|jpg|jpeg|gif|svg|webp|ico|txt|xml|woff2?)$).*)"],
};
