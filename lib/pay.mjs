import { createHmac, timingSafeEqual } from "node:crypto";

export const PRICE_PAISE = 19900; // ₹199. Change the price here.
export const PASS_DAYS = 30;

export const hmac = (data, secret) => createHmac("sha256", secret).update(data).digest("hex");

export function safeEqual(a, b) {
  const x = Buffer.from(String(a));
  const y = Buffer.from(String(b));
  return x.length === y.length && timingSafeEqual(x, y);
}

export function env(name) {
  const value = process.env[name];
  if (!value) throw new Error(`Missing environment variable ${name}`);
  return value;
}

export function makePass(expires) {
  return `${expires}.${hmac(`pro.${expires}`, env("PASS_SECRET"))}`;
}

export function passExpiry(pass) {
  const [expires, sig] = String(pass || "").split(".");
  if (!sig || !safeEqual(sig, hmac(`pro.${expires}`, env("PASS_SECRET")))) return 0;
  return Number(expires) > Date.now() / 1000 ? Number(expires) : 0;
}

export async function razorpay(path, body) {
  const auth = Buffer.from(`${env("RAZORPAY_KEY_ID")}:${env("RAZORPAY_KEY_SECRET")}`).toString("base64");
  const res = await fetch(`https://api.razorpay.com/v1/${path}`, {
    method: body ? "POST" : "GET",
    headers: { Authorization: `Basic ${auth}`, "Content-Type": "application/json" },
    body: body && JSON.stringify(body),
  });
  if (!res.ok) throw new Error(`Razorpay returned ${res.status}`);
  return res.json();
}

export const json = (data, status = 200) => Response.json(data, { status });
