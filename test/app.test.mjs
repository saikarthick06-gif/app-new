import test from "node:test";
import assert from "node:assert/strict";
import generate from "../netlify/functions/generate.mjs";
import verify from "../netlify/functions/verify-payment.mjs";
import { PRICE_PAISE, hmac, makePass, passExpiry } from "../lib/pay.mjs";

Object.assign(process.env, { RAZORPAY_KEY_ID: "id", RAZORPAY_KEY_SECRET: "secret", PASS_SECRET: "pass-secret" });
const post = (body) => new Request("http://x", { method: "POST", body: JSON.stringify(body) });
const now = () => Math.floor(Date.now() / 1000);

test("free users get 30 seconds only", async () => {
  assert.equal((await generate(post({ idea: "A dragon", secs: 30 }))).status, 200);
  assert.equal((await generate(post({ idea: "A dragon", secs: 60 }))).status, 402);
});

test("only a valid, unexpired pass unlocks Pro", async () => {
  const good = makePass(now() + 60);
  assert.equal((await generate(post({ idea: "A dragon", secs: 180, pass: good }))).status, 200);
  assert.equal(passExpiry(makePass(now() - 60)), 0);
  assert.equal(passExpiry(good.replace(/^\d+/, "9999999999")), 0);
});

test("payment verification", async () => {
  const created_at = now();
  globalThis.fetch = async () => Response.json({ status: "paid", amount: PRICE_PAISE, created_at, notes: { product: "story-studio-pro" } });
  const pay = { razorpay_order_id: "order_1", razorpay_payment_id: "pay_1" };
  assert.equal((await verify(post({ ...pay, razorpay_signature: "fake" }))).status, 400);
  const res = await verify(post({ ...pay, razorpay_signature: hmac("order_1|pay_1", "secret") }));
  assert.equal(res.status, 200);
  assert.equal((await res.json()).expires, created_at + 30 * 86400);
});
