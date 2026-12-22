// Issue a 30-day pass after you see a payment in your Razorpay dashboard.
// Usage: PASS_SECRET="same value as on Netlify" node scripts/make-pass.mjs
import { PASS_DAYS, makePass } from "../lib/pay.mjs";

const expires = Math.floor(Date.now() / 1000) + PASS_DAYS * 86400;
console.log(makePass(expires));
