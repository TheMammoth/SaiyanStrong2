// ZUDON: delete the caller's account and everything in the cloud that belongs to it.
//
// Not deployed yet. Steps, check query and test: docs/deploy_delete_account.md
//
// Deploy with "Verify JWT" ON (the default). The user id comes only from the token, never from the request.
// Order: subscription, files, notes about the subscription, user. The profile, coach links, invite codes, pushed
// templates and the summary counter go with the user (on delete cascade). Stopped halfway: call it again.
//
// Answers: 200 deleted, 410 the account is gone already, 409 a subscription is running, 401 not signed in, 500 try again.
// The app only looks at the number. Never put an id, an e-mail address or a file name in an answer or in the log.
//
// Requires: SUPABASE_URL, SUPABASE_ANON_KEY, SUPABASE_SERVICE_ROLE_KEY (auto-injected by the platform)

import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const SUPABASE_ANON_KEY = Deno.env.get("SUPABASE_ANON_KEY")!;
const SUPABASE_SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;

const BUCKET = "backups";
const PAGE = 100;

const withoutSession = { auth: { persistSession: false, autoRefreshToken: false } };
const admin = createClient(SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY, withoutSession);

function reply(status: number, result: string): Response {
  return new Response(JSON.stringify({ result }), { status, headers: { "Content-Type": "application/json" } });
}

/** Only the name of the step: messages of Supabase can have ids in them. */
function failed(step: string): Response {
  console.error(`delete-account stopped at: ${step}`);
  return reply(500, "failed");
}

/**
 * True only when there is surely nothing left to pay. paddle-webhook writes the end of the billing period, which Paddle
 * sets to null for a canceled (or paused) subscription. Not active but with an end date = past due: Paddle still tries
 * to take the money.
 */
function hasNoSubscription(profile: { coach_entitlement_active: unknown; coach_entitlement_expires_at: unknown }): boolean {
  return profile.coach_entitlement_active === false && profile.coach_entitlement_expires_at === null;
}

/** Deletes everything in a folder, also in folders inside it. Through the Storage API: SQL would leave the files behind. */
async function deleteFolder(folder: string): Promise<boolean> {
  const bucket = admin.storage.from(BUCKET);
  // Always the first page again, because what was on it is gone.
  while (true) {
    const { data: entries, error } = await bucket.list(folder, { limit: PAGE });
    if (error || !entries) return false;
    if (entries.length === 0) return true;

    // A folder has no id.
    for (const entry of entries.filter((e) => e.id === null)) {
      if (!(await deleteFolder(`${folder}/${entry.name}`))) return false;
    }
    const files = entries.filter((e) => e.id !== null).map((e) => `${folder}/${e.name}`);
    if (files.length > 0) {
      const { data: removed, error: removeError } = await bucket.remove(files);
      // Fewer than asked = something can't be deleted. Stop, or this would go on for ever.
      if (removeError || removed?.length !== files.length) return false;
    } else if (entries.length < PAGE) {
      // Only folders, and they are empty now.
      return true;
    }
  }
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return reply(405, "method_not_allowed");

  const userClient = createClient(SUPABASE_URL, SUPABASE_ANON_KEY, {
    ...withoutSession,
    global: { headers: { Authorization: req.headers.get("Authorization") ?? "" } },
  });
  const { data: userData, error: userError } = await userClient.auth.getUser();
  // The token is still good for a while after the account is deleted.
  if (userError?.code === "user_not_found") return reply(410, "already_deleted");
  const userId = userData?.user?.id;
  if (userError || !userId) return reply(401, "unauthorized");

  try {
    const { data: profile, error: profileError } = await admin
      .from("profiles")
      .select("coach_entitlement_active, coach_entitlement_expires_at")
      .eq("id", userId)
      .maybeSingle();
    if (profileError || !profile) return failed("reading the subscription");
    if (!hasNoSubscription(profile)) return reply(409, "subscription_running");

    // Before the user: Supabase refuses to delete a user that owns files.
    if (!(await deleteFolder(userId))) return failed("deleting the files");

    // Has the Paddle subscription id in its details, and would only lose its user id (on delete set null).
    const { error: flagsError } = await admin.from("entitlement_reconcile_flags").delete().eq("user_id", userId);
    if (flagsError) return failed("deleting the subscription notes");

    const { error: deleteError } = await admin.auth.admin.deleteUser(userId);
    if (deleteError && deleteError.code !== "user_not_found") return failed("deleting the user");
    return reply(200, "deleted");
  } catch {
    return failed("something unexpected");
  }
});
