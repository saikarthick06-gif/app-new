export const FREE_SECONDS = 30;
export const LENGTHS = [30, 60, 90, 180];
const BEATS = [
  "HOOK — Open with a surprising visual and one short line that makes viewers curious.",
  "SETUP — Introduce the main character, their goal and the problem.",
  "RISING ACTION — Show two escalating obstacles; keep each shot visually clear.",
  "TURNING POINT — Reveal an unexpected choice or discovery.",
  "PAYOFF — Resolve the central problem with an emotional or funny moment.",
  "CTA — End with a simple question inviting viewers to comment.",
];

export function buildStory({ idea, secs, genre, lang, character }) {
  const n = Math.max(4, Math.ceil(secs / 12));
  const story = `TITLE: ${idea.split(/[.!?]/)[0].slice(0, 60)}\nGENRE: ${genre} | LENGTH: ${secs} seconds | LANGUAGE: ${lang}\n\nSTORY PREMISE\n${idea}\n\nNARRATION DRAFT\n${BEATS.map((b, i) => `${i + 1}. ${b}`).join("\n")}\n\nCHARACTER GUIDE\n${character}\n\nSTYLE: Original family-friendly block-toy-inspired 3D animation, expressive characters, cinematic lighting, readable staging, vertical 9:16 composition. Do not use existing branded characters, logos or copied scenes.`;
  const scenes = Array.from({ length: n }, (_, i) => ({
    title: `Scene ${i + 1}`,
    time: `${Math.round((i * secs) / n)}–${Math.round(((i + 1) * secs) / n)}s`,
    desc: `${BEATS[i % BEATS.length]} Visual action based on: ${idea}`,
    prompt: `${character} Scene ${i + 1}: ${idea}. ${BEATS[i % BEATS.length]} Original block-style 3D animation, cinematic camera, detailed environment, vertical 9:16, consistent character design.`,
  }));
  return { story, scenes };
}
