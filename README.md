# AI Story Studio

Storyboard planner with a free plan and a paid 30-day Pro pass (₹199, Razorpay).

| Plan | Includes |
|---|---|
| Free | 30-second storyboards and scene prompts |
| Pro | 60/90/180-second storyboards, copy and download the production brief |

## Go live (Netlify)
1. Create a Razorpay account. Start with **Test Mode** keys.
2. In Netlify, import this repository (settings are read from `netlify.toml`).
3. Add environment variables `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `PASS_SECRET` (see `.env.example`), then redeploy.
4. Make a test payment. Then finish Razorpay KYC and switch to live keys.

Never commit real keys.

## Manual payments (no API keys)
If checkout is unavailable, the site shows https://razorpay.me/@saikarthicks. That link cannot unlock Pro by itself:
check in your Razorpay dashboard that the payment is ₹199, captured and not already used, then run
`PASS_SECRET="..." node scripts/make-pass.mjs` and send the code to the buyer.
`PASS_SECRET` must be set on Netlify for the code to work.

## Develop
`npm test` runs the tests. `npx netlify dev` runs the site locally.

## Limits
- Storyboards come from a fixed template; no AI model is called yet. The language choice only labels the brief.
- There are no user accounts. A pass code can be shared, and refunds do not cancel it before it expires.
- The export buttons are locked in the browser only; longer storyboards are locked on the server.
- Before launch, add contact, terms, privacy and refund pages.
