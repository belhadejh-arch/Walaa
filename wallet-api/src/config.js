import forge from "node-forge";

function parseJsonSecret(name) {
  const value = process.env[name];
  if (!value) return null;
  try {
    return JSON.parse(value);
  } catch {
    throw new Error(`${name} must contain valid JSON.`);
  }
}

function appleCertificateExpiration() {
  const pem = process.env.APPLE_SIGNER_CERT_PEM;
  if (!pem) return null;
  try {
    return forge.pki.certificateFromPem(pem).validity.notAfter.toISOString();
  } catch {
    return "invalid";
  }
}

export function getConfig() {
  const firebaseServiceAccount = parseJsonSecret("FIREBASE_SERVICE_ACCOUNT_JSON");
  const googleServiceAccount = parseJsonSecret("GOOGLE_WALLET_SERVICE_ACCOUNT_JSON");
  return {
    port: Number(process.env.PORT || 5000),
    databaseUrl: process.env.DATABASE_URL || "",
    firebaseServiceAccount,
    googleServiceAccount,
    apple: {
      signerCertPem: process.env.APPLE_SIGNER_CERT_PEM || "",
      signerKeyPem: process.env.APPLE_SIGNER_KEY_PEM || "",
      signerKeyPassphrase: process.env.APPLE_SIGNER_KEY_PASSPHRASE || "",
      wwdrCertPem: process.env.APPLE_WWDR_CERT_PEM || "",
      apnsKey: process.env.APPLE_APNS_KEY_P8 || "",
      apnsKeyId: process.env.APPLE_APNS_KEY_ID || "",
      teamId: process.env.APPLE_TEAM_ID || "",
      passTypeId: process.env.APPLE_PASS_TYPE_ID || "",
      certificateExpiration: appleCertificateExpiration(),
      production: process.env.APPLE_APNS_ENVIRONMENT === "production",
    },
    defaultIssuerId: process.env.GOOGLE_WALLET_ISSUER_ID || "",
    publicBaseUrl: process.env.PUBLIC_BASE_URL || "",
    superAdminEmails: new Set(
      (process.env.SUPER_ADMIN_EMAILS || "")
        .split(",")
        .map((email) => email.trim().toLowerCase())
        .filter(Boolean),
    ),
  };
}

export function googleReady(config, issuerId = config.defaultIssuerId) {
  return Boolean(
    googleCredentialsReady(config) && issuerId,
  );
}

export function googleCredentialsReady(config) {
  return Boolean(
    config.googleServiceAccount?.client_email &&
      config.googleServiceAccount?.private_key,
  );
}

export function appleSigningReady(config, settings) {
  return Boolean(
    appleCertificateValid(config) &&
      config.apple.signerKeyPem &&
      config.apple.wwdrCertPem &&
      settings.apple_pass_type_id &&
      (settings.apple_team_id || config.apple.teamId),
  );
}

export function appleCertificateValid(config) {
  const expires = config.apple.certificateExpiration === "invalid"
    ? null
    : config.apple.certificateExpiration ? new Date(config.apple.certificateExpiration) : null;
  return Boolean(
    config.apple.signerCertPem &&
      expires &&
      !Number.isNaN(expires.getTime()) &&
      expires.getTime() > Date.now(),
  );
}

export function applePushReady(config, teamId = config.apple.teamId) {
  return Boolean(
    config.apple.apnsKey &&
      config.apple.apnsKeyId &&
      teamId,
  );
}
