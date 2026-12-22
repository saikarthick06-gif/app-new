import { FREE_SECONDS, LENGTHS, buildStory } from "../../lib/story.mjs";
import { json, passExpiry } from "../../lib/pay.mjs";

const text = (v, max) => String(v ?? "").trim().slice(0, max);

export default async (req) => {
  if (req.method !== "POST") return json({ error: "Use POST" }, 405);
  try {
    const body = await req.json();
    const idea = text(body.idea, 500);
    const secs = Number(body.secs);
    if (!idea || !LENGTHS.includes(secs)) return json({ error: "Enter a story idea and choose a length." }, 400);
    const pro = body.pass ? passExpiry(body.pass) > 0 : false;
    if (secs > FREE_SECONDS && !pro) return json({ error: "This length needs Pro." }, 402);
    const result = buildStory({ idea, secs, genre: text(body.genre, 60), lang: text(body.lang, 20), character: text(body.character, 800) });
    return json({ ...result, pro });
  } catch (e) {
    console.error(e.message);
    return json({ error: "Could not generate the storyboard." }, 500);
  }
};
export const config = { path: "/api/generate" };
