"use client";

import { useActionState, useEffect, useState } from "react";
import { signOut } from "next-auth/react";
import { deleteMyAccount, type DeleteState } from "./actions";

export default function DeleteAccountForm() {
  const [state, action, pending] = useActionState<DeleteState, FormData>(deleteMyAccount, {});
  const [confirm, setConfirm] = useState("");
  const ready = confirm.trim().toUpperCase() === "DELETE";

  // The account is gone; end this browser's session too (it's a JWT, so it would
  // otherwise outlive the account) and land on the confirmation.
  // A hard navigation (not NextAuth's redirect, which goes via NEXTAUTH_URL) so the
  // confirmation always renders on this origin, fresh, with no session.
  useEffect(() => {
    if (!state.deleted) return;
    signOut({ redirect: false }).finally(() => {
      window.location.href = "/account/delete?done=1";
    });
  }, [state.deleted]);

  return (
    <form action={action} className="space-y-4">
      <div>
        <label htmlFor="confirm" className="block font-ui text-sm text-parchment-dim mb-1">
          Type DELETE to confirm
        </label>
        <input
          id="confirm"
          name="confirm"
          value={confirm}
          onChange={(e) => setConfirm(e.target.value)}
          autoComplete="off"
          autoCapitalize="characters"
          spellCheck={false}
          placeholder="DELETE"
          className="w-full bg-field border border-crimson-600 rounded-lg px-4 py-2 text-parchment placeholder-parchment-dim/50 focus:outline-none focus:border-gold-400"
        />
      </div>

      {state.error && <p className="font-ui text-sm text-red-400">{state.error}</p>}

      <button
        type="submit"
        disabled={!ready || pending || state.deleted}
        className="w-full font-ui font-semibold rounded-lg px-4 py-3 bg-red-600 hover:bg-red-500 text-white disabled:bg-crimson-800 disabled:text-parchment-dim/70 transition-colors"
      >
        {pending || state.deleted ? "Deleting…" : "Delete my account"}
      </button>
    </form>
  );
}
