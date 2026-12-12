import { db } from "@/lib/db";

/**
 * Permanently deletes an account and everything attached to it. The one delete
 * path, shared by the apps (DELETE /api/mobile/v1/me) and the website
 * (/account/delete).
 *
 * Every User relation in the schema is `onDelete: Cascade`, so one `user.delete`
 * takes the sessions, progress, quiz + drill attempts, reviews, comments, badges,
 * enrollments, submissions, and refresh tokens with it. IdempotencyKey carries a
 * bare `userId` with no relation, so it's cleared explicitly.
 *
 * Returns false if there was no such account.
 */
export async function deleteAccount(userId: string): Promise<boolean> {
  const user = await db.user.findUnique({ where: { id: userId }, select: { id: true } });
  if (!user) return false;
  await db.$transaction([
    db.idempotencyKey.deleteMany({ where: { userId } }),
    db.user.delete({ where: { id: userId } }),
  ]);
  return true;
}
