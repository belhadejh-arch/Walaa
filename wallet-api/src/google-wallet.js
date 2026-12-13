import { google } from "googleapis";
import { createHash } from "node:crypto";
import { importPKCS8, SignJWT } from "jose";
import { getConfig, googleCredentialsReady, googleReady } from "./config.js";
import { query } from "./db.js";

const SCOPE = "https://www.googleapis.com/auth/wallet_object.issuer";

function safeId(value) {
  return String(value).replace(/[^a-zA-Z0-9_.-]/g, "_").slice(0, 80);
}

function safeBrandColor(value) {
  const color = String(value || "");
  return /^#[0-9a-f]{6}$/i.test(color) ? color : "#176B5B";
}

export function googleClassId(issuerId, programId) {
  const digest = createHash("sha256").update(String(programId)).digest("hex").slice(0, 24);
  return `${issuerId}.p_${digest}`;
}

export function googleObjectId(issuerId, cardId) {
  return `${issuerId}.${safeId(`sl_${cardId.replaceAll("-", "")}`)}`;
}

function createClient(config) {
  const auth = new google.auth.GoogleAuth({
    credentials: config.googleServiceAccount,
    scopes: [SCOPE],
  });
  return google.walletobjects({ version: "v1", auth });
}

function classResource(card, classId) {
  return {
    id: classId,
    issuerName: card.merchant_name,
    programName: card.program_name || card.name,
    programLogo: card.logo_url ? { sourceUri: { uri: card.logo_url } } : undefined,
    accountNameLabel: "Member",
    accountIdLabel: "Membership ID",
    hexBackgroundColor: safeBrandColor(card.brand_color),
    textModulesData: [
      { id: "reward", header: "Next reward", body: card.reward_description || "Ask the merchant for details." },
      { id: "contact", header: "Contact", body: [card.merchant_phone, card.merchant_email].filter(Boolean).join(" · ") || "Contact the merchant." },
    ],
  };
}

export async function ensureGoogleClass(program, settings) {
  const config = getConfig();
  if (!googleReady(config, settings.google_issuer_id)) {
    const error = new Error("Google Wallet is not configured. Add the issuer ID and server service-account credentials.");
    error.statusCode = 503;
    throw error;
  }

  const issuerId = settings.google_issuer_id;
  const programId = program.program_id || program.id;
  const classId = googleClassId(issuerId, programId);
  const wallet = createClient(config);
  const loyaltyClass = classResource(program, classId);
  let classResponse;
  try {
    classResponse = await wallet.loyaltyclass.get({ resourceId: classId });
    await wallet.loyaltyclass.patch({ resourceId: classId, requestBody: loyaltyClass });
  } catch (error) {
    if (error.code !== 404 && error.response?.status !== 404) throw error;
    try {
      classResponse = await wallet.loyaltyclass.insert({
        requestBody: { ...loyaltyClass, reviewStatus: "UNDER_REVIEW" },
      });
    } catch (insertError) {
      if (insertError.code !== 409 && insertError.response?.status !== 409) throw insertError;
      classResponse = await wallet.loyaltyclass.get({ resourceId: classId });
    }
  }
  return { classId, reviewStatus: classResponse?.data?.reviewStatus || "UNDER_REVIEW" };
}

export async function createSaveLink(card, settings) {
  const config = getConfig();
  if (!googleReady(config, settings.google_issuer_id)) {
    const error = new Error("Google Wallet is not configured. Add the issuer ID and server service-account credentials.");
    error.statusCode = 503;
    throw error;
  }
  const issuerId = settings.google_issuer_id;
  const { classId, reviewStatus } = await ensureGoogleClass(card, settings);
  if (reviewStatus !== "APPROVED") {
    const error = new Error("Google is reviewing this loyalty class. The card cannot be added until Google approves it.");
    error.statusCode = 409;
    error.code = "GOOGLE_CLASS_PENDING_REVIEW";
    throw error;
  }
  const objectId = googleObjectId(issuerId, card.id);
  const wallet = createClient(config);

  try {
    const object = {
      id: objectId,
      classId,
      state: "ACTIVE",
      accountId: card.id,
      accountName: card.customer_name,
      loyaltyPoints: {
        label: "Points",
        balance: { string: String(card.current_points) },
      },
      textModulesData: [
        { id: "visits", header: "Visits", body: String(card.total_visits) },
        { id: "stamps", header: "Stamps", body: `${card.current_stamps}/${card.required_goal}` },
        { id: "reward", header: "Next reward", body: card.reward_description || "Ask the merchant for details." },
      ],
      barcode: {
        type: "QR_CODE",
        value: card.qr_token,
        alternateText: card.id.slice(0, 8).toUpperCase(),
      },
    };

    try {
      await wallet.loyaltyobject.get({ resourceId: objectId });
      await wallet.loyaltyobject.patch({ resourceId: objectId, requestBody: object });
    } catch (error) {
      if (error.code !== 404 && error.response?.status !== 404) throw error;
      try {
        await wallet.loyaltyobject.insert({ requestBody: object });
      } catch (insertError) {
        if (insertError.code !== 409 && insertError.response?.status !== 409) throw insertError;
        await wallet.loyaltyobject.patch({ resourceId: objectId, requestBody: object });
      }
    }

    await query(
      "UPDATE loyalty_cards SET google_object_id = $1, updated_at = now() WHERE id = $2",
      [objectId, card.id],
    );

    const privateKey = await importPKCS8(config.googleServiceAccount.private_key, "RS256");
    const payload = {
      loyaltyObjects: [{ id: objectId }],
    };
    const jwt = await new SignJWT(payload)
      .setProtectedHeader({ alg: "RS256", typ: "JWT" })
      .setIssuer(config.googleServiceAccount.client_email)
      .setAudience("google")
      .setIssuedAt()
      .setExpirationTime("10m")
      .setClaim("origins", settings.public_base_url ? [new URL(settings.public_base_url).origin] : [])
      .setClaim("typ", "savetowallet")
      .sign(privateKey);
    return {
      objectId,
      saveUrl: `https://pay.google.com/gp/v/save/${jwt}`,
    };
  } catch (error) {
    error.walletOperation = "create_or_update_google_pass";
    throw error;
  }
}

export async function updateGoogleObject(card) {
  const config = getConfig();
  if (!googleCredentialsReady(config) || !card.google_object_id) return { skipped: true };
  const wallet = createClient(config);
  await wallet.loyaltyobject.patch({
    resourceId: card.google_object_id,
    requestBody: {
      loyaltyPoints: { label: "Points", balance: { string: String(card.current_points) } },
      barcode: { type: "QR_CODE", value: card.qr_token },
      textModulesData: [
        { id: "visits", header: "Visits", body: String(card.total_visits) },
        { id: "stamps", header: "Stamps", body: `${card.current_stamps}/${card.required_goal}` },
        { id: "reward", header: "Next reward", body: card.reward_description || "Ask the merchant for details." },
      ],
    },
  });
  return { updated: true };
}
