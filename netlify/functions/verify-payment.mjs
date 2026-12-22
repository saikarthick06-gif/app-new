import { PASS_DAYS, PRICE_PAISE, env, hmac, json, makePass, razorpay, safeEqual } from "../../lib/pay.mjs";

export default async (req) => {
  if (req.method !== "POST") return json({ error: "Use POST" }, 405);
  try {
    const { razorpay_order_id: orderId, razorpay_payment_id: paymentId, razorpay_signature: sig } = await req.json();
    if (!orderId || !paymentId || !safeEqual(sig, hmac(`${orderId}|${paymentId}`, env("RAZORPAY_KEY_SECRET")))) {
      return json({ error: "Payment could not be verified." }, 400);
    }
    const order = await razorpay(`orders/${encodeURIComponent(orderId)}`);
    if (order.status !== "paid" || order.amount !== PRICE_PAISE || order.notes?.product !== "story-studio-pro") {
      return json({ error: "Payment is not complete yet. Try again in a minute." }, 402);
    }
    // Expiry comes from the order date, so replaying a payment cannot extend the pass.
    const expires = order.created_at + PASS_DAYS * 86400;
    return json({ pass: makePass(expires), expires });
  } catch (e) {
    console.error(e.message);
    return json({ error: "Could not verify the payment." }, 500);
  }
};
export const config = { path: "/api/verify-payment" };
