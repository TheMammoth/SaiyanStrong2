// SaiyanStrong — VBT Coach summary.
//
// Coach-tier only. Takes ONE rep's bar-path metrics (numbers only: no video, no user data), the
// lift name, the load in kg and the RPE the user logged, and asks Claude for a 4–6 sentence
// coaching read-out. The app caches the answer per rep in Room, so the same rep is never sent
// twice; this function enforces 30 summaries per user per UTC day (migration 0005).
//
// Deployed with "Verify JWT" ON: the app calls it with the signed-in user's session token, which
// is how the caller's id is known (for the Coach check and the quota). That id is never sent to
// the model.
//
// Requires:
//   ANTHROPIC_API_KEY — Supabase secret (`supabase secrets set ANTHROPIC_API_KEY=...`), never in the app
//   SUPABASE_URL, SUPABASE_ANON_KEY, SUPABASE_SERVICE_ROLE_KEY — auto-injected by the platform

import Anthropic from "npm:@anthropic-ai/sdk@1";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const SUPABASE_ANON_KEY = Deno.env.get("SUPABASE_ANON_KEY")!;
const SUPABASE_SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;

const MAX_SUMMARIES_PER_DAY = 30;
const MAX_BODY_BYTES = 4096;
const MODEL = "claude-opus-5-5";

const anthropic = new Anthropic(); // reads ANTHROPIC_API_KEY
const admin = createClient(SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY);

const SYSTEM_PROMPT = `You are an experienced strength coach reading velocity-based-training data from one rep, measured by \
tracking the barbell plate in a phone video. Write 4 to 6 short sentences of plain text, no headings, lists or markdown:
1. What the mean and peak concentric velocity say about the effort, compared with the RPE the lifter logged (if no RPE was logged, say what RPE the speed suggests instead).
2. Where the sticking point is: the bar height in cm and how much the bar slowed there. If there is no sticking point, say the bar kept accelerating.
3. What the bar path says: horizontal drift towards or away from the body, in cm.
4. One accessory exercise or lift variation that targets the weak point.
Use metric units only (kg, cm, m/s). Use the numbers given; do not invent measurements. Heights are above the bar's \
starting position. Video tracking has a few cm of error, so treat differences under 2 cm as noise.`;

// ── input validation ─────────────────────────────────────────────────────────────

type Json = Record<string, unknown>;

function num(o: Json, key: string, min: number, max: number): number {
  const v = o[key];
  if (typeof v !== "number" || !Number.isFinite(v) || v < min || v > max) {
    throw new Error(`invalid ${key}`);
  }
  return Math.round(v * 1000) / 1000;
}

function optNum(o: Json, key: string, min: number, max: number): number | null {
  return o[key] == null ? null : num(o, key, min, max);
}

function velocityAtHeight(o: Json, key: string): { velocityMs: number; heightCm: number } | null {
  const v = o[key];
  if (v == null) return null;
  if (typeof v !== "object") throw new Error(`invalid ${key}`);
  return { velocityMs: num(v as Json, "velocityMs", -10, 10), heightCm: num(v as Json, "heightCm", -50, 300) };
}

/** Rebuilds the request from known numeric fields only, so nothing else the client sends reaches the model. */
function parseRequest(body: Json) {
  const liftRaw = body.lift;
  if (typeof liftRaw !== "string") throw new Error("invalid lift");
  const lift = liftRaw.replace(/[^\p{L}\p{N} ()\-/]/gu, "").trim().slice(0, 60);
  if (!lift) throw new Error("invalid lift");
  if (typeof body.lifterFacesRight !== "boolean") throw new Error("invalid lifterFacesRight");
  const m = body.metrics;
  if (m == null || typeof m !== "object") throw new Error("invalid metrics");
  const metrics = m as Json;

  // Horizontal drift arrives as + = right of the video frame; turn it into towards/away from the
  // body here (the bar sits in front of the lifter, so moving the way they face is away from the body).
  const sign = body.lifterFacesRight ? 1 : -1;
  const driftMin = num(metrics, "driftMinCm", -100, 100) * sign;
  const driftMax = num(metrics, "driftMaxCm", -100, 100) * sign;

  return {
    lift,
    loadKg: num(body, "loadKg", 0, 1000),
    loggedRpe: optNum(body, "rpe", 1, 10),
    rep: {
      rangeOfMotionCm: num(metrics, "romCm", 0, 300),
      fullLockoutHeightCm: num(metrics, "fullLockoutCm", 0, 300),
      meanConcentricVelocityMs: num(metrics, "meanConcentricVelocityMs", 0, 10),
      concentricDurationMs: num(metrics, "concentricDurationMs", 0, 60000),
      peakVelocity: velocityAtHeight(metrics, "peakVelocity"),
      stickingPoint: velocityAtHeight(metrics, "stickingPoint"),
      secondPeakAfterStickingPoint: velocityAtHeight(metrics, "secondPeak"),
      maxDriftAwayFromBodyCm: Math.max(driftMin, driftMax, 0),
      maxDriftTowardsBodyCm: Math.max(-driftMin, -driftMax, 0),
      eccentricDurationMs: optNum(metrics, "eccentricDurationMs", 0, 60000),
      peakEccentricVelocityMs: optNum(metrics, "peakEccentricVelocityMs", 0, 10),
    },
  };
}

// ── handler ──────────────────────────────────────────────────────────────────────

function reply(status: number, body: Json): Response {
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return reply(405, { error: "method_not_allowed" });

  // Who is calling (verified by the platform's JWT gate; re-read here to get the id).
  const authHeader = req.headers.get("Authorization") ?? "";
  const userClient = createClient(SUPABASE_URL, SUPABASE_ANON_KEY, {
    global: { headers: { Authorization: authHeader } },
  });
  const { data: userData, error: userError } = await userClient.auth.getUser();
  const userId = userData?.user?.id;
  if (userError || !userId) return reply(401, { error: "unauthorized" });

  const { data: isCoach, error: coachError } = await admin.rpc("is_coach", { uid: userId });
  if (coachError) return reply(500, { error: "coach_check_failed" });
  if (isCoach !== true) return reply(403, { error: "coach_only" });

  const raw = await req.text();
  if (raw.length > MAX_BODY_BYTES) return reply(413, { error: "too_large" });
  let input;
  try {
    input = parseRequest(JSON.parse(raw));
  } catch (e) {
    return reply(400, { error: "bad_request", detail: (e as Error).message });
  }

  const { data: allowed, error: quotaError } = await admin.rpc("consume_vbt_summary_quota", {
    uid: userId,
    max_per_day: MAX_SUMMARIES_PER_DAY,
  });
  if (quotaError) return reply(500, { error: "quota_check_failed" });
  if (allowed !== true) return reply(429, { error: "daily_limit" });

  try {
    const response = await anthropic.beta.messages.create({
      model: MODEL,
      max_tokens: 4096,
      betas: ["server-side-fallback-2026-07-01"],
      fallbacks: "default",
      output_config: { effort: "low" },
      system: SYSTEM_PROMPT,
      messages: [{ role: "user", content: JSON.stringify(input) }],
    });
    const text = response.content
      .flatMap((block) => (block.type === "text" ? [block.text] : []))
      .join("")
      .trim();
    if (response.stop_reason !== "end_turn" || !text) {
      throw new Error(`no usable answer (stop_reason=${response.stop_reason})`);
    }
    return reply(200, { summary: text });
  } catch (e) {
    console.error("vbt-summary model call failed:", e);
    await admin.rpc("refund_vbt_summary_quota", { uid: userId });
    if (e instanceof Anthropic.RateLimitError) return reply(503, { error: "model_busy" });
    return reply(502, { error: "model_failed" });
  }
});
