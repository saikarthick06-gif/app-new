import { PRICE_PAISE, env, json, razorpay } from "../../lib/pay.mjs";

export default async (req) => {
  if (req.method !== "POST") return json({ error: "Use POST" }, 405);
  try {
    const order = await razorpay("orders", { amount: PRICE_PAISE, currency: "INR", notes: { product: "story-studio-pro" } });
    return json({ key: env("RAZORPAY_KEY_ID"), orderId: order.id, amount: order.amount, currency: order.currency });
  } catch (e) {
    console.error(e.message);
    return json({ error: "Payments are unavailable right now." }, 500);
  }
};
export const config = { path: "/api/create-order" };
