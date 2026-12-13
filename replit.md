# Smart Loyalty Wallet setup

The Android app uses Firebase email/password sign-in. Wallet provider credentials stay in the `wallet-api` server environment; they must never be added to the Android app, a tracked `.env` file, or the database.

## Run the Wallet API

The `Wallet API` workflow runs `cd wallet-api && npm start` on port 5000. Its health endpoint is `/health`. Run the server tests with:

```sh
cd wallet-api
npm test
```

The server uses the Replit PostgreSQL database through `DATABASE_URL`. The schema is in `wallet-api/migrations/001-wallet.sql`; it is not applied automatically at server startup. Replit Publish carries development database schema changes to production.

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
