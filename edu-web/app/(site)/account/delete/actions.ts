"use server";

import { getServerSession } from "next-auth";
import { authOptions } from "@/lib/auth";
import { deleteAccount } from "@/lib/account";

export type DeleteState = { error?: string; deleted?: boolean };

// The website's account deletion: the signed-in student types DELETE, as in the
// apps. No password — the same rule the apps follow (App Review 5.1.1(v)), and the
// web session already proves who is asking.
export async function deleteMyAccount(_prev: DeleteState, formData: FormData): Promise<DeleteState> {
  const session = await getServerSession(authOptions);
  if (!session?.user?.id) return { error: "Your session has ended. Sign in again to delete your account." };

  if (String(formData.get("confirm") ?? "").trim().toUpperCase() !== "DELETE") {
    return { error: "Type DELETE to confirm." };
  }

  // Already gone (deleted from the app, say) is still the outcome asked for.
  await deleteAccount(session.user.id);
  return { deleted: true };
}
