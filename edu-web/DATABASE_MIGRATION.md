# Move the database from Neon to Supabase (winter break 2026)

## Status: DONE 2026-12-22 (production on Supabase since ~19:05 UTC)

- Supabase project `timpson-lyceum` (ref `xaakeyyyqrqaaokwwuqb`), AWS us-east-1, free plan.
  Data API off; `anon`/`authenticated` have no grants on `public` (default privileges revoked too).
- Final copy 18:50 UTC: 35 tables / 12,342 rows / 83 indexes matched Neon; no writes reached Neon
  between the copy and the deploy (counts and timestamps checked afterwards).
- Vercel `DATABASE_URL` (transaction pooler) + `DIRECT_URL` (session pooler) set for Production and
  Development. A probe account created through the live app landed in Supabase, not Neon.
- Nightly encrypted backup: `.github/workflows/db-backup.yml` (first run verified: decrypts, 35
  tables, user count matches). Restore steps are in the workflow's header comment.
- **Rollback** (until Neon is retired): set Vercel `DATABASE_URL` back to `NEON_DATABASE_URL` from
  `edu-web/.env` (and `DIRECT_URL` to the same), redeploy. Writes made on Supabase since the switch
  would need copying back.
- **Still to do:** retire the Neon project (TimpsonCourses, `withered-bird-72032326`) after ~2027-01-05,
  then drop `NEON_DATABASE_URL` from `.env` and the `neon-postgres` agent skills.

Lessons from the day:
- The `db.<ref>.supabase.co` direct host is IPv6-only; use the **session pooler** (5432) for dumps
  and `prisma migrate`.
- `pg_dump --schema=public` emits `CREATE SCHEMA public` (filter it from the restore list) and leaves
  out extensions: `pg_trgm` must be created by hand (`with schema public`).
- Run `analyze` after a restore, or the first queries plan badly.
- A Vercel build can fail fetching Google Fonts (`next/font/google queries have exactly one entry`);
  it's transient — `vercel redeploy`.

---

*The original plan follows, kept for reference.*


**Decided 2026-12-06. Do it during winter break: starts Dec 18, finish before ~Dec 28.**

## Why

Neon's free plan bills for the hours the database is *awake* (100 CU-hours/month).
A public website keeps it awake even with no students on it — bots, crawlers,
cache refreshes. Nov 2026 ran out and the site was down for days. The Dec 5 bot
fixes (see CLAUDE.md "Database cost") cut usage by about a third, but the month
still projects to ~105 CU-hours (25.06 on Dec 6, ~3.2/day).

Supabase's free plan is the same Postgres, with no awake-hours limit. Its limit is
size: 500 MB, and this database is ~82 MB.

## Why waiting until the 18th is safe

Neon compute is capped at 0.25 CU, so the worst possible day is 6 CU-hours (awake
around the clock). From 25 on Dec 6, even awake every hour, the meter reaches ~97
by Dec 18. At the current pace it reaches ~63. At the current pace the cap is hit
around Dec 30, which is why the move has to be done by ~Dec 28. The allowance
resets on Jan 1.

Checkpoint: a Neon reading around **Dec 12** under ~70 means everything is on track.

## What we give up

| Neon has | Supabase free | What we do about it |
| --- | --- | --- |
| 6-hour "history" (restore the DB to any moment in the last 6 h) | **No backups at all** on the free plan | Nightly `pg_dump` from a GitHub Action into a private store (also counts as activity, see pausing) |
| Branching (instant copies for testing) | Not on free | We never used it (one branch; local and prod share the DB) |
| Neon MCP tools Claude uses for diagnostics | Supabase has its own MCP | Swap tools; update `.claude/skills/neon-postgres` mentions |
| `@prisma/adapter-neon` (HTTP driver made for serverless) | Normal Postgres over Supabase's pooler | Change `lib/db.ts`; see "Code changes" |

## New things to watch for

1. **Pausing after a quiet week.** Supabase pauses a free project after a week
   without enough database activity, and someone must press Resume in the
   dashboard. Term time is never that quiet, but a long break might be. Mitigation:
   the nightly backup job touches the database every day.
2. **The automatic web API.** Every Supabase project ships a REST "Data API" over
   the `public` schema, which is where Prisma puts all our tables. With row-level
   security off, anyone with the project's anon key could read or write them.
   **Turn the Data API off** in the project settings (we only use Prisma), or
   lock the schema down. Do this before the data goes in.
3. **Connection pooling on Vercel.** Serverless functions open many short
   connections. Use the pooled connection string (transaction mode, port 6543,
   `?pgbouncer=true`) as `DATABASE_URL`, and the direct one as `DIRECT_URL` for
   migrations (`directUrl` in `prisma/schema.prisma`).
4. **Region.** Create the project in AWS us-east-1 (N. Virginia), next to Vercel
   and where Neon is today, or every page gets slower.
5. **Two active projects max** on the free plan. Fine: we need one.

## What we gain

- No awake-hours meter, so none of this monthly watching.
- No cold start. Neon takes a moment to wake after 5 idle minutes; Supabase stays up.

## Code changes

- `lib/db.ts`: drop `PrismaNeon`. Plain `new PrismaClient()` (Prisma's built-in
  engine) works with the pooled URL. Keep the catalog-cache extension unchanged.
- `package.json`: remove `@prisma/adapter-neon` and `@neondatabase/serverless`.
- `prisma/schema.prisma`: add `directUrl = env("DIRECT_URL")`.
- `pg_trgm` extension: enable it in Supabase before restoring (search uses it).
- `tests/stubs/db.ts`, CLAUDE.md, AGENTS.md, README.md: Neon references.
- Everything else (pages, API, iOS/Android apps, CLI scripts in `scripts/`) only
  sees `DATABASE_URL` and needs no change. The apps talk to the website, not the DB.

## Steps (one sitting, Neon kept as the fallback)

1. Create the Supabase project (us-east-1), turn off the Data API, enable `pg_trgm`.
2. Short write freeze (nobody submitting work over break, so this is easy).
3. `pg_dump` Neon → `pg_restore` into Supabase. Compare row counts table by table.
4. Code changes above on a branch; run it locally against Supabase. Check: home,
   a course, a lecture, search, a quiz attempt, admin login, the iOS app's API.
5. Set `DATABASE_URL` + `DIRECT_URL` in Vercel (Production + Preview) and in local
   `.env`; deploy.
6. Smoke-test production in a browser (the Firewall challenges `curl`).
7. Leave Neon untouched for two weeks. Rolling back is changing the env vars back.
8. Add the nightly backup Action. Then retire Neon.

## Unknowns to check on the day

Supabase's current free-plan terms (pausing, limits) at supabase.com/pricing —
the above is from December 2026 and may have moved.
