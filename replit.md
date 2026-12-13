# Smart Loyalty Wallet setup

The Android app uses Firebase email/password sign-in. Wallet provider credentials stay in the `wallet-api` server environment; they must never be added to the Android app, a tracked `.env` file, or the database.

## Run the Wallet API

The `Wallet API` workflow runs `cd wallet-api && npm start` on port 5000. Its health endpoint is `/health`. Run the server tests with:

```sh
cd wallet-api
npm test
```

The server uses the Replit PostgreSQL database through `DATABASE_URL`. The schema is in `wallet-api/migrations/001-wallet.sql`; it is not applied automatically at server startup. Replit Publish carries development database schema changes to production.

## Netlify API hosting

The repository currently contains a native Android client and a Wallet API, but no browser-based customer or merchant frontend. Netlify can host the API through a Function and the small API status page; it does not turn the Android app into a website. The Netlify Function is request-based and is not a persistent worker for future scheduled campaigns.

The root `netlify.toml` uses `wallet-api` as the build base. From the repository root:

```sh
npm --prefix wallet-api ci
npm --prefix wallet-api test
npm --prefix wallet-api run build
npx --yes netlify-cli dev --offline
npx --yes netlify-cli build --offline
```

After adding the required Netlify environment variables and connecting or creating the site:

```sh
npx --yes netlify-cli login
npx --yes netlify-cli init
npx --yes netlify-cli deploy --prod
```

Run the API directly for local development with:

```sh
npm --prefix wallet-api start
```

The API requires `DATABASE_URL` and an applied schema. In Netlify, configure server-only environment variables under the site settings: `DATABASE_URL`, `PUBLIC_BASE_URL`, `CORS_ALLOWED_ORIGIN`, `SUPER_ADMIN_EMAILS`, `FIREBASE_SERVICE_ACCOUNT_JSON`, `GOOGLE_WALLET_ISSUER_ID`, `GOOGLE_WALLET_SERVICE_ACCOUNT_JSON`, `APPLE_PASS_TYPE_ID`, `APPLE_TEAM_ID`, `APPLE_SIGNER_CERT_PEM`, `APPLE_SIGNER_KEY_PEM`, `APPLE_SIGNER_KEY_PASSPHRASE`, `APPLE_WWDR_CERT_PEM`, `APPLE_APNS_KEY_P8`, `APPLE_APNS_KEY_ID`, and `APPLE_APNS_ENVIRONMENT`. Set `PG_POOL_MAX=1` as a starting point for the serverless database pool and tune it to the database provider's connection limits. Never put server credentials in the Android app, static files, or source control.

The configured app requires a PostgreSQL database reachable from Netlify; the existing Replit database should not be assumed to be the production database. Netlify deployment itself has not been performed or verified in this workspace. Set a real Netlify site URL in `PUBLIC_BASE_URL`, allow only the actual frontend origin in `CORS_ALLOWED_ORIGIN`, and verify Wallet links, webhooks, and database connectivity after deployment.

Replit's npm package firewall is private to Replit. Keep `wallet-api/package-lock.json` resolved against the public npm registry for external builds; if dependency changes rewrite lockfile URLs, regenerate them with `npm install --package-lock-only --ignore-scripts --registry=https://registry.npmjs.org --replace-registry-host=always`.

## Firebase account setup

1. Enable Email/Password sign-in and email verification in the Firebase project.
2. Put the public Android Firebase values in the ignored root `.env` file: `FIREBASE_API_KEY`, `FIREBASE_APPLICATION_ID`, `FIREBASE_PROJECT_ID`, and `FIREBASE_MESSAGING_SENDER_ID`.
3. Set `WALLET_API_BASE_URL` in that same file to the HTTPS URL of this API, including a trailing slash, then rebuild the Android app.
4. Add the Firebase Admin service-account JSON to Replit Secrets as `FIREBASE_SERVICE_ACCOUNT_JSON`.
5. Set `SUPER_ADMIN_EMAILS` to the comma-separated, verified email address or addresses allowed to administer Wallet integrations.

All other verified accounts receive the customer role. The server checks Firebase ID tokens and derives admin access from the server-side email allowlist.

## Google Wallet setup

- Add `GOOGLE_WALLET_SERVICE_ACCOUNT_JSON` to Replit Secrets. The service account must be authorized for the Wallet issuer.
- Enter the Issuer ID and HTTPS public API URL in the authenticated Super Admin Wallet settings screen.
- The server creates one Google Loyalty Class per program and one stable object per customer/program card. Newly submitted classes remain unavailable for customer save links until Google reports `APPROVED`.
- Use the Super Admin test and class-sync actions to check the issuer connection and retry classes. Errors are recorded in the Wallet status screen.

## Apple Wallet setup

- Enter the Pass Type ID, Apple Team ID, and public HTTPS API URL in the Super Admin Wallet settings screen.
- Add the signing certificate PEM, signing private-key PEM, private-key passphrase, and WWDR certificate PEM to Replit Secrets as `APPLE_SIGNER_CERT_PEM`, `APPLE_SIGNER_KEY_PEM`, `APPLE_SIGNER_KEY_PASSPHRASE`, and `APPLE_WWDR_CERT_PEM`.
- Add the APNs `.p8` key as `APPLE_APNS_KEY_P8`, its key ID as `APPLE_APNS_KEY_ID`, and set `APPLE_APNS_ENVIRONMENT` to `sandbox` or `production`.
- Apple pass links expire after ten minutes. The Android app shares the link for opening on an iPhone; Android itself cannot install an Apple Wallet pass.
- PassKit's web service registers devices, serves updated passes, and receives APNs update requests. The signing certificate expiry and whether APNs credentials are present appear in Super Admin status.

## What is not enabled until credentials exist

The app does not claim a card was added when a provider is missing, a Google class is waiting for approval, or a provider request fails. Customer cards are persisted only after a verified customer joins a real program. Repeated enrollment uses a unique customer/program key, and Wallet object/serial identifiers remain stable for the same card.

Real provider issuance and push delivery require credentials and provider approval. The Android project currently has no Android SDK or device emulator in this workspace, so final Google Wallet, Apple Wallet, APNs, and device-install checks must be run on configured supported devices.
