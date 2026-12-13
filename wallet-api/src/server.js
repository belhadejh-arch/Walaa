import "dotenv/config";
import { initializeApp, cert, getApps } from "firebase-admin/app";
import cors from "cors";
import express from "express";
import { google } from "googleapis";
import helmet from "helmet";
import { getConfig, appleSigningReady, appleCertificateValid, applePushReady, googleCredentialsReady, googleReady } from "./config.js";
import { createAuthMiddleware, requireSuperAdmin } from "./auth.js";
import { pool, query, logIntegrationError, transaction } from "./db.js";
import {
  createApplePass,
  currentCardBySerial,
  newAppleAuthToken,
  notifyAppleDevices,
} from "./apple-wallet.js";
import { createSaveLink, ensureGoogleClass, updateGoogleObject } from "./google-wallet.js";
import { createHash, randomBytes, randomUUID, timingSafeEqual } from "node:crypto";
import { resolve } from "node:path";

const config = getConfig();
if (config.firebaseServiceAccount && getApps().length === 0) {
  initializeApp({ credential: cert(config.firebaseServiceAccount) });
}

const app = express();
export { app };
app.disable("x-powered-by");
app.use(helmet({ crossOriginResourcePolicy: { policy: "cross-origin" } }));
app.use(cors({
  origin: process.env.CORS_ALLOWED_ORIGIN
    ? process.env.CORS_ALLOWED_ORIGIN.split(",").map((value) => value.trim())
    : false,
  methods: ["GET", "POST", "PUT", "DELETE", "OPTIONS"],
  allowedHeaders: ["Authorization", "Content-Type", "Last-Updated"],
}));
app.use(express.json({ limit: "32kb" }));

const requireAuth = createAuthMiddleware();
const idPattern = /^[a-zA-Z0-9_-]{1,80}$/;

function sendError(res, error) {
  const status = Number(error.statusCode) || 500;
  return res.status(status).json({
    error: status >= 500 ? "The request could not be completed." : error.message,
    code: error.code || "WALLET_REQUEST_FAILED",
  });
}

function requireId(value, label = "ID") {
  if (typeof value !== "string" || !idPattern.test(value)) {
    const error = new Error(`${label} is invalid.`);
    error.statusCode = 400;
    throw error;
  }
}

async function getSettings() {
  const { rows } = await query("SELECT * FROM wallet_settings WHERE singleton = TRUE");
  const row = rows[0] || {};
  return {
    google_issuer_id: row.google_issuer_id || config.defaultIssuerId,
    apple_pass_type_id: row.apple_pass_type_id || config.apple.passTypeId,
    apple_team_id: row.apple_team_id || config.apple.teamId,
    public_base_url: row.public_base_url || config.publicBaseUrl,
    updated_at: row.updated_at || null,
  };
}

const CARD_SELECT = `
  SELECT c.id, c.customer_uid, c.current_points, c.current_stamps, c.total_visits,
         c.qr_token, c.apple_serial, c.apple_auth_token, c.google_object_id,
         c.created_at, c.updated_at,
         u.display_name AS customer_name, p.id AS program_id, p.name AS program_name,
         p.description AS program_description, p.reward_description, p.required_goal,
          p.card_type, p.google_review_status, m.id AS merchant_id, m.name AS merchant_name, m.logo_url,
         m.phone AS merchant_phone, m.email AS merchant_email,
         m.address AS merchant_address, m.brand_color
    FROM loyalty_cards c
    JOIN app_users u ON u.firebase_uid = c.customer_uid
    JOIN loyalty_programs p ON p.id = c.program_id
    JOIN merchants m ON m.id = p.merchant_id`;

async function loadCard(cardId, user) {
  const { rows } = await query(`${CARD_SELECT} WHERE c.id = $1`, [cardId]);
  const card = rows[0];
  if (!card || (user.role !== "super_admin" && card.customer_uid !== user.firebase_uid)) {
    const error = new Error("Card not found.");
    error.statusCode = 404;
    throw error;
  }
  return card;
}

async function providerState(settings) {
  const state = {
    google: {
      configured: googleReady(config, settings.google_issuer_id),
      issuerId: settings.google_issuer_id || "",
      authenticationConfigured: googleCredentialsReady(config),
      issuerConfigured: Boolean(settings.google_issuer_id),
      lastErrors: [],
    },
    apple: {
      configured: appleSigningReady(config, settings) &&
        applePushReady(config, settings.apple_team_id || config.apple.teamId) &&
        Boolean(settings.public_base_url),
      signingConfigured: appleSigningReady(config, settings),
      passTypeId: settings.apple_pass_type_id || "",
      certificateConfigured: Boolean(config.apple.signerCertPem && config.apple.signerKeyPem && config.apple.wwdrCertPem),
      certificateValid: appleCertificateValid(config),
      certificateExpiresAt: config.apple.certificateExpiration,
      apnsConfigured: applePushReady(config, settings.apple_team_id || config.apple.teamId),
      apnsEnvironment: config.apple.production ? "production" : "sandbox",
      lastErrors: [],
    },
  };
  const { rows } = await query(
    "SELECT provider, operation, message, created_at FROM wallet_integration_errors ORDER BY created_at DESC LIMIT 20",
  );
  for (const row of rows) {
    const target = state[row.provider];
    if (target) target.lastErrors.push(row);
  }
  state.settings = {
    publicBaseUrl: settings.public_base_url || "",
    appleTeamId: settings.apple_team_id || "",
  };
  const { rows: reviewRows } = await query(
    `SELECT count(*)::int AS total,
            count(*) FILTER (WHERE google_review_status = 'APPROVED')::int AS approved,
            count(*) FILTER (WHERE google_review_status = 'UNDER_REVIEW')::int AS under_review
       FROM loyalty_programs WHERE status = 'active'`,
  );
  state.google.publishing = reviewRows[0];
  return state;
}

function publicCard(card, availability) {
  return {
    id: card.id,
    customerName: card.customer_name,
    merchantId: card.merchant_id,
    merchantName: card.merchant_name,
    merchantLogoUrl: card.logo_url,
    merchantPhone: card.merchant_phone,
    merchantEmail: card.merchant_email,
    merchantAddress: card.merchant_address,
    brandColor: card.brand_color,
    programId: card.program_id,
    programName: card.program_name,
    programDescription: card.program_description,
    cardType: card.card_type,
    currentPoints: card.current_points,
    currentStamps: card.current_stamps,
    maxGoal: card.required_goal,
    totalVisits: card.total_visits,
    rewardDescription: card.reward_description,
    qrCodeToken: card.qr_token,
    googleAvailable: availability.googleAvailable && card.google_review_status === "APPROVED",
    appleAvailable: availability.appleAvailable,
    googleReviewStatus: card.google_review_status || "NOT_CREATED",
    updatedAt: card.updated_at,
  };
}

async function cardAvailability() {
  const settings = await getSettings();
  return {
    googleAvailable: googleReady(config, settings.google_issuer_id),
    appleAvailable: appleSigningReady(config, settings) &&
      applePushReady(config, settings.apple_team_id || config.apple.teamId) &&
      Boolean(settings.public_base_url),
  };
}

app.get("/health", async (_req, res) => {
  try {
    await query("SELECT 1");
    res.json({ ok: true, service: "smart-loyalty-wallet-api", database: "ready" });
  } catch {
    res.status(503).json({ ok: false, service: "smart-loyalty-wallet-api", database: "unavailable" });
  }
});

app.get("/api/wallet/capabilities", requireAuth, async (_req, res, next) => {
  try {
    const settings = await getSettings();
    res.json({
      googleAvailable: googleReady(config, settings.google_issuer_id),
      appleAvailable: appleSigningReady(config, settings) &&
        applePushReady(config, settings.apple_team_id || config.apple.teamId) &&
        Boolean(settings.public_base_url),
    });
  } catch (error) {
    next(error);
  }
});

app.get("/api/auth/me", requireAuth, (req, res) => res.json(req.user));

app.get("/api/programs", requireAuth, async (_req, res, next) => {
  try {
    const { rows } = await query(
      `SELECT p.id, p.name, p.description, p.card_type, p.reward_description,
              p.required_goal, m.id AS merchant_id, m.name AS merchant_name,
              m.logo_url, m.phone, m.email, m.address, m.brand_color
         FROM loyalty_programs p JOIN merchants m ON m.id = p.merchant_id
        WHERE p.status = 'active' ORDER BY m.name, p.name`,
    );
    res.json(rows);
  } catch (error) {
    next(error);
  }
});

app.get("/api/cards", requireAuth, async (req, res, next) => {
  try {
    const { rows } = await query(
      `${CARD_SELECT} WHERE c.customer_uid = $1 ORDER BY c.updated_at DESC`,
      [req.user.firebase_uid],
    );
    const availability = await cardAvailability();
    res.json(rows.map((card) => publicCard(card, availability)));
  } catch (error) {
    next(error);
  }
});

app.get("/api/cards/:cardId/transactions", requireAuth, async (req, res, next) => {
  try {
    requireId(req.params.cardId, "Card ID");
    await loadCard(req.params.cardId, req.user);
    const { rows } = await query(
      `SELECT t.id, t.type, t.value, t.reason, t.created_at, u.display_name AS actor
         FROM loyalty_transactions t JOIN app_users u ON u.firebase_uid = t.actor_uid
        WHERE t.card_id = $1 ORDER BY t.created_at DESC LIMIT 100`,
      [req.params.cardId],
    );
    res.json(rows);
  } catch (error) {
    next(error);
  }
});

app.post("/api/programs/:programId/enroll", requireAuth, async (req, res, next) => {
  try {
    requireId(req.params.programId, "Program ID");
    const program = await query(
      `SELECT id FROM loyalty_programs WHERE id = $1 AND status = 'active'`,
      [req.params.programId],
    );
    if (!program.rowCount) return res.status(404).json({ error: "This loyalty program is unavailable." });

    const result = await transaction(async (client) => {
      const inserted = await client.query(
        `INSERT INTO loyalty_cards
          (customer_uid, program_id, qr_token, apple_serial, apple_auth_token)
         VALUES ($1, $2, $3, $4, $5)
         ON CONFLICT (customer_uid, program_id) DO NOTHING
         RETURNING id, customer_uid, program_id`,
        [
          req.user.firebase_uid,
          req.params.programId,
          randomBytes(24).toString("base64url"),
          randomUUID(),
          newAppleAuthToken(),
        ],
      );
      if (inserted.rows[0]) return { card: inserted.rows[0], created: true };
      const existing = await client.query(
        "SELECT id, customer_uid, program_id FROM loyalty_cards WHERE customer_uid = $1 AND program_id = $2",
        [req.user.firebase_uid, req.params.programId],
      );
      if (!existing.rows[0]) throw new Error("Enrollment could not be confirmed.");
      return { card: existing.rows[0], created: false };
    });
    const { rows } = await query(`${CARD_SELECT} WHERE c.id = $1`, [result.card.id]);
    const availability = await cardAvailability();
    res.status(result.created ? 201 : 200).json(publicCard(rows[0], availability));
  } catch (error) {
    next(error);
  }
});

app.post("/api/cards/:cardId/google-save-link", requireAuth, async (req, res, next) => {
  try {
    requireId(req.params.cardId, "Card ID");
    const card = await loadCard(req.params.cardId, req.user);
    const settings = await getSettings();
    const result = await createSaveLink(card, settings);
    res.json({ saveUrl: result.saveUrl, objectId: result.objectId, status: "ready_to_add" });
  } catch (error) {
    if (error.walletOperation) await logIntegrationError("google", error.walletOperation, error);
    next(error);
  }
});

app.post("/api/cards/:cardId/apple-share-link", requireAuth, async (req, res, next) => {
  try {
    requireId(req.params.cardId, "Card ID");
    const card = await loadCard(req.params.cardId, req.user);
    const settings = await getSettings();
    if (!appleSigningReady(config, settings) || !settings.public_base_url) {
      return res.status(503).json({ error: "Apple Wallet is not configured. The card has not been added." });
    }
    const token = randomBytes(32).toString("base64url");
    const tokenHash = createHash("sha256").update(token).digest("hex");
    await query(
      `INSERT INTO wallet_share_tokens (token_hash, card_id, expires_at)
       VALUES ($1, $2, now() + interval '10 minutes')`,
      [tokenHash, card.id],
    );
    await query("DELETE FROM wallet_share_tokens WHERE expires_at <= now()");
    res.json({ url: `${settings.public_base_url.replace(/\/$/, "")}/wallet/add/apple/${token}` });
  } catch (error) {
    next(error);
  }
});

app.get("/wallet/add/apple/:token", async (req, res, next) => {
  try {
    const tokenHash = createHash("sha256").update(req.params.token).digest("hex");
    const { rows } = await query(
      `SELECT c.id, c.apple_serial, c.current_points, u.display_name AS customer_name,
              p.name AS program_name, p.reward_description, m.name AS merchant_name
         FROM wallet_share_tokens s JOIN loyalty_cards c ON c.id = s.card_id
         JOIN app_users u ON u.firebase_uid = c.customer_uid
         JOIN loyalty_programs p ON p.id = c.program_id
         JOIN merchants m ON m.id = p.merchant_id
        WHERE s.token_hash = $1 AND s.expires_at > now()`,
      [tokenHash],
    );
    const card = rows[0];
    if (!card) return res.status(404).send("This Apple Wallet link expired. Create a new link in the app.");
    const title = escapeHtml(card.merchant_name);
    const appleReady = appleSigningReady(config, await getSettings());
    const button = appleReady
      ? `<a class="button" href="/wallet/add/apple/${encodeURIComponent(req.params.token)}.pkpass">Add to Apple Wallet</a>`
      : `<p class="notice">Apple Wallet is not enabled. This card has not been added.</p>`;
    res.setHeader("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'self'; frame-ancestors 'none'");
    res.type("html").send(`<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>${title} loyalty card</title><style>body{font:16px system-ui,sans-serif;background:#f2f7f5;color:#16312d;margin:0;padding:24px}.card{max-width:440px;margin:10vh auto;background:white;border-radius:24px;padding:28px;box-shadow:0 12px 40px #16312d18}.brand{background:#176b5b;color:white;border-radius:18px;padding:24px}.muted{color:#62736f}.button{display:block;text-align:center;text-decoration:none;background:#111;color:white;padding:14px;border-radius:10px;margin-top:22px;font-weight:700}.notice{background:#fff0cf;padding:14px;border-radius:10px}</style><main class="card"><div class="brand"><p>${title}</p><h1>${Number(card.current_points)} points</h1></div><h2>${escapeHtml(card.customer_name)}</h2><p>${escapeHtml(card.program_name)}</p><p class="muted">Next reward: ${escapeHtml(card.reward_description)}</p>${button}<p class="muted">If the button is unavailable, the card has not been added.</p></main></html>`);
  } catch (error) {
    next(error);
  }
});

async function sendApplePass(token, res, next) {
  try {
    const tokenHash = createHash("sha256").update(token).digest("hex");
    const { rows } = await query(
      `SELECT c.id, c.apple_serial, c.current_points, c.current_stamps, c.total_visits,
              c.qr_token, c.apple_auth_token, c.google_object_id, u.display_name AS customer_name,
              p.id AS program_id, p.name AS program_name, p.description AS program_description,
              p.reward_description, p.required_goal, p.card_type,
              m.id AS merchant_id, m.name AS merchant_name, m.logo_url,
              m.phone AS merchant_phone, m.email AS merchant_email,
              m.address AS merchant_address, m.brand_color
         FROM wallet_share_tokens s JOIN loyalty_cards c ON c.id = s.card_id
         JOIN app_users u ON u.firebase_uid = c.customer_uid
         JOIN loyalty_programs p ON p.id = c.program_id
         JOIN merchants m ON m.id = p.merchant_id
        WHERE s.token_hash = $1 AND s.expires_at > now()`,
      [tokenHash],
    );
    if (!rows[0]) return res.status(404).send("This Apple Wallet link expired.");
    const pass = await createApplePass(rows[0], await getSettings());
    res.set({
      "Content-Type": "application/vnd.apple.pkpass",
      "Content-Disposition": `attachment; filename="${rows[0].apple_serial}.pkpass"`,
      "Cache-Control": "no-store",
    });
    res.send(pass);
  } catch (error) {
    if (error.walletOperation) await logIntegrationError("apple", error.walletOperation, error);
    next(error);
  }
}

app.get("/wallet/add/apple/:token.pkpass", (req, res, next) => sendApplePass(req.params.token, res, next));

app.get("/api/admin/wallet/status", requireAuth, requireSuperAdmin, async (_req, res, next) => {
  try {
    res.json(await providerState(await getSettings()));
  } catch (error) {
    next(error);
  }
});

app.post("/api/admin/wallet/google/test", requireAuth, requireSuperAdmin, async (_req, res, next) => {
  try {
    const settings = await getSettings();
    if (!googleReady(config, settings.google_issuer_id)) {
      return res.status(503).json({ error: "Add Google Wallet credentials and an Issuer ID before testing." });
    }
    const auth = new (google.auth.GoogleAuth)({
      credentials: config.googleServiceAccount,
      scopes: ["https://www.googleapis.com/auth/wallet_object.issuer"],
    });
    const wallet = google.walletobjects({ version: "v1", auth });
    const issuer = await wallet.issuer.get({ resourceId: settings.google_issuer_id });
    res.json({ connected: true, issuerName: issuer.data.name || "" });
  } catch (error) {
    await logIntegrationError("google", "test_issuer_connection", error);
    next(error);
  }
});

app.put("/api/admin/wallet/settings", requireAuth, requireSuperAdmin, async (req, res, next) => {
  try {
    const googleIssuerId = String(req.body.googleIssuerId || "").trim();
    const applePassTypeId = String(req.body.applePassTypeId || "").trim();
    const appleTeamId = String(req.body.appleTeamId || "").trim();
    const publicBaseUrl = String(req.body.publicBaseUrl || "").trim();
    if (googleIssuerId && !/^\d{6,30}$/.test(googleIssuerId)) {
      return res.status(400).json({ error: "Google Issuer ID must contain 6–30 digits." });
    }
    if (applePassTypeId && !/^pass\.[A-Za-z0-9.-]{3,200}$/.test(applePassTypeId)) {
      return res.status(400).json({ error: "Pass Type ID must start with pass. and use valid identifier characters." });
    }
    if (appleTeamId && !/^[A-Z0-9]{10}$/.test(appleTeamId)) {
      return res.status(400).json({ error: "Apple Team ID must be 10 uppercase letters or digits." });
    }
    if (publicBaseUrl) {
      let url;
      try { url = new URL(publicBaseUrl); } catch { return res.status(400).json({ error: "Public URL is invalid." }); }
      if (url.protocol !== "https:") return res.status(400).json({ error: "Public URL must use HTTPS." });
    }
    await query(
      `UPDATE wallet_settings
          SET google_issuer_id = $1, apple_pass_type_id = $2, apple_team_id = $3,
              public_base_url = $4, updated_at = now()
        WHERE singleton = TRUE`,
      [googleIssuerId, applePassTypeId, appleTeamId, publicBaseUrl],
    );
    res.json(await providerState(await getSettings()));
  } catch (error) {
    next(error);
  }
});

app.post("/api/admin/merchants", requireAuth, requireSuperAdmin, async (req, res, next) => {
  try {
    const id = String(req.body.id || randomUUID()).trim();
    const name = String(req.body.name || "").trim().slice(0, 120);
    if (!idPattern.test(id) || !name) return res.status(400).json({ error: "A valid merchant ID and name are required." });
    const logoUrl = String(req.body.logoUrl || "").trim().slice(0, 2048);
    if (!logoUrl) return res.status(400).json({ error: "Add the merchant's real HTTPS logo URL before creating a Wallet program." });
    if (logoUrl) {
      let parsed;
      try { parsed = new URL(logoUrl); } catch { return res.status(400).json({ error: "Merchant logo URL is invalid." }); }
      if (parsed.protocol !== "https:") return res.status(400).json({ error: "Merchant logo URL must use HTTPS." });
    }
    const { rows } = await query(
      `INSERT INTO merchants (id, name, logo_url, phone, email, address, brand_color)
       VALUES ($1, $2, $3, $4, $5, $6, $7)
       ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name, logo_url = EXCLUDED.logo_url,
         phone = EXCLUDED.phone, email = EXCLUDED.email, address = EXCLUDED.address,
         brand_color = EXCLUDED.brand_color
       RETURNING *`,
      [
        id,
        name,
        logoUrl,
        String(req.body.phone || "").trim().slice(0, 80),
        String(req.body.email || "").trim().slice(0, 254),
        String(req.body.address || "").trim().slice(0, 300),
        /^#[0-9A-Fa-f]{6}$/.test(req.body.brandColor || "") ? req.body.brandColor : "#176B5B",
      ],
    );
    res.status(201).json(rows[0]);
  } catch (error) {
    next(error);
  }
});

app.get("/api/admin/merchants", requireAuth, requireSuperAdmin, async (_req, res, next) => {
  try {
    const { rows } = await query(
      "SELECT id, name, logo_url, phone, email, address, brand_color FROM merchants ORDER BY name",
    );
    res.json(rows);
  } catch (error) {
    next(error);
  }
});

app.post("/api/admin/programs", requireAuth, requireSuperAdmin, async (req, res, next) => {
  try {
    const id = String(req.body.id || randomUUID()).trim();
    const merchantId = String(req.body.merchantId || "").trim();
    const name = String(req.body.name || "").trim().slice(0, 120);
    const goal = Number(req.body.requiredGoal);
    if (!idPattern.test(id) || !idPattern.test(merchantId) || !name || !Number.isInteger(goal) || goal < 1 || goal > 1_000_000) {
      return res.status(400).json({ error: "Program ID, merchant, name, and a valid goal are required." });
    }
    const { rows } = await query(
      `INSERT INTO loyalty_programs (id, merchant_id, name, description, card_type, reward_description, required_goal)
       VALUES ($1, $2, $3, $4, $5, $6, $7) RETURNING *`,
      [
        id,
        merchantId,
        name,
        String(req.body.description || "").trim().slice(0, 500),
        ["POINTS", "STAMP", "REWARDS", "DISCOUNT", "MEMBERSHIP"].includes(req.body.cardType) ? req.body.cardType : "POINTS",
        String(req.body.rewardDescription || "").trim().slice(0, 300),
        goal,
      ],
    );
    const settings = await getSettings();
    if (googleReady(config, settings.google_issuer_id)) {
      const { rows: programRows } = await query(
        `SELECT p.id, p.name AS program_name, p.reward_description, m.name AS merchant_name,
                m.logo_url, m.phone AS merchant_phone, m.email AS merchant_email,
                m.brand_color
           FROM loyalty_programs p JOIN merchants m ON m.id = p.merchant_id
          WHERE p.id = $1`,
        [id],
      );
      try {
        const { classId, reviewStatus } = await ensureGoogleClass(programRows[0], settings);
        await query(
          "UPDATE loyalty_programs SET google_class_id = $1, google_review_status = $2 WHERE id = $3",
          [classId, reviewStatus, id],
        );
      } catch (error) {
        await logIntegrationError("google", "create_loyalty_class", error);
      }
    }
    res.status(201).json(rows[0]);
  } catch (error) {
    next(error);
  }
});

app.post("/api/admin/wallet/google/sync-classes", requireAuth, requireSuperAdmin, async (_req, res, next) => {
  try {
    const settings = await getSettings();
    if (!googleReady(config, settings.google_issuer_id)) {
      return res.status(503).json({ error: "Google Wallet is not configured; no classes were created." });
    }
    const { rows } = await query(
      `SELECT p.id, p.name AS program_name, p.reward_description, m.name AS merchant_name,
              m.logo_url, m.phone AS merchant_phone, m.email AS merchant_email,
              m.brand_color
         FROM loyalty_programs p JOIN merchants m ON m.id = p.merchant_id
        WHERE p.status = 'active' ORDER BY p.id`,
    );
    const results = [];
    for (const program of rows) {
      try {
        const { classId, reviewStatus } = await ensureGoogleClass(program, settings);
        await query(
          "UPDATE loyalty_programs SET google_class_id = $1, google_review_status = $2 WHERE id = $3",
          [classId, reviewStatus, program.id],
        );
        results.push({ programId: program.id, status: "created_or_updated" });
      } catch (error) {
        await logIntegrationError("google", "sync_loyalty_class", error);
        results.push({ programId: program.id, status: "failed" });
      }
    }
    res.json({ total: rows.length, results });
  } catch (error) {
    next(error);
  }
});

app.get("/api/admin/cards", requireAuth, requireSuperAdmin, async (_req, res, next) => {
  try {
    const { rows } = await query(`${CARD_SELECT} ORDER BY c.updated_at DESC LIMIT 200`);
    const availability = await cardAvailability();
    res.json(rows.map((card) => publicCard(card, availability)));
  } catch (error) {
    next(error);
  }
});

app.post("/api/admin/cards/:cardId/adjust", requireAuth, requireSuperAdmin, async (req, res, next) => {
  try {
    requireId(req.params.cardId, "Card ID");
    const type = req.body.type;
    const value = Number(req.body.value);
    const reason = String(req.body.reason || "").trim().slice(0, 300);
    if (!["ADD_POINTS", "RECORD_VISIT"].includes(type) || !Number.isInteger(value) || value < 1 || value > 100_000) {
      return res.status(400).json({ error: "Choose a valid points or visit adjustment." });
    }
    const updated = await transaction(async (client) => {
      const { rows } = await client.query(
        `UPDATE loyalty_cards c
          SET current_points = CASE WHEN $2 = 'ADD_POINTS' THEN c.current_points + $3 ELSE c.current_points END,
              current_stamps = CASE WHEN $2 = 'RECORD_VISIT' THEN LEAST(c.current_stamps + $3, p.required_goal) ELSE c.current_stamps END,
              total_visits = CASE WHEN $2 = 'RECORD_VISIT' THEN c.total_visits + $3 ELSE c.total_visits END,
              updated_at = now()
          FROM loyalty_programs p
         WHERE c.program_id = p.id AND c.id = $1
         RETURNING c.*`,
        [req.params.cardId, type, value],
      );
      if (!rows[0]) {
        const error = new Error("Card not found.");
        error.statusCode = 404;
        throw error;
      }
      await client.query(
        `INSERT INTO loyalty_transactions (card_id, type, value, reason, actor_uid)
         VALUES ($1, $2, $3, $4, $5)`,
        [req.params.cardId, type, value, reason, req.user.firebase_uid],
      );
      return rows[0];
    });
    const card = await loadCard(updated.id, req.user);
    try {
      await updateGoogleObject(card);
    } catch (error) {
      await logIntegrationError("google", "update_loyalty_object", error);
    }
    try {
      await notifyAppleDevices(card, await getSettings());
    } catch (error) {
      await logIntegrationError("apple", "send_apns_update", error);
    }
    res.json(publicCard(card, await cardAvailability()));
  } catch (error) {
    next(error);
  }
});

app.post("/api/admin/cards/:cardId/refresh-qr", requireAuth, requireSuperAdmin, async (req, res, next) => {
  try {
    requireId(req.params.cardId, "Card ID");
    await query(
      "UPDATE loyalty_cards SET qr_token = $1, updated_at = now() WHERE id = $2",
      [randomBytes(24).toString("base64url"), req.params.cardId],
    );
    const card = await loadCard(req.params.cardId, req.user);
    try { await updateGoogleObject(card); } catch (error) { await logIntegrationError("google", "refresh_qr", error); }
    try { await notifyAppleDevices(card, await getSettings()); } catch (error) { await logIntegrationError("apple", "refresh_qr", error); }
    res.json(publicCard(card, await cardAvailability()));
  } catch (error) {
    next(error);
  }
});

async function authenticateApplePass(req, res, next) {
  try {
    const passTypeId = req.params.passTypeIdentifier;
    const settings = await getSettings();
    if (passTypeId !== settings.apple_pass_type_id) return res.sendStatus(404);
    const card = await currentCardBySerial(req.params.serialNumber);
    if (!card) return res.sendStatus(404);
    const auth = (req.get("authorization") || "").replace(/^ApplePass\s+/i, "");
    const actual = Buffer.from(auth);
    const expected = Buffer.from(card.apple_auth_token);
    if (actual.length !== expected.length || !timingSafeEqual(actual, expected)) return res.sendStatus(401);
    req.appleCard = card;
    next();
  } catch (error) {
    next(error);
  }
}

app.post("/v1/devices/:deviceLibraryIdentifier/registrations/:passTypeIdentifier/:serialNumber", authenticateApplePass, async (req, res, next) => {
  try {
    const pushToken = String(req.body.pushToken || "");
    if (!/^[a-fA-F0-9]{32,512}$/.test(pushToken)) return res.status(400).json({ error: "Invalid APNs device token." });
    const { rows } = await query(
      `INSERT INTO apple_device_registrations
        (device_library_identifier, pass_type_identifier, serial_number, push_token)
       VALUES ($1, $2, $3, $4)
       ON CONFLICT (device_library_identifier, pass_type_identifier, serial_number)
       DO UPDATE SET push_token = EXCLUDED.push_token, updated_at = now()
       RETURNING (xmax = 0) AS inserted`,
      [req.params.deviceLibraryIdentifier, req.params.passTypeIdentifier, req.params.serialNumber, pushToken],
    );
    res.sendStatus(rows[0]?.inserted ? 201 : 200);
  } catch (error) {
    next(error);
  }
});

app.delete("/v1/devices/:deviceLibraryIdentifier/registrations/:passTypeIdentifier/:serialNumber", authenticateApplePass, async (req, res, next) => {
  try {
    const { rowCount } = await query(
      `DELETE FROM apple_device_registrations
        WHERE device_library_identifier = $1 AND pass_type_identifier = $2 AND serial_number = $3`,
      [req.params.deviceLibraryIdentifier, req.params.passTypeIdentifier, req.params.serialNumber],
    );
    res.sendStatus(rowCount ? 200 : 404);
  } catch (error) {
    next(error);
  }
});

app.get("/v1/devices/:deviceLibraryIdentifier/registrations/:passTypeIdentifier", async (req, res, next) => {
  try {
    const passTypeId = req.params.passTypeIdentifier;
    const settings = await getSettings();
    if (passTypeId !== settings.apple_pass_type_id) return res.sendStatus(404);
    const { rows } = await query(
      `SELECT c.apple_serial, c.updated_at FROM apple_device_registrations d
       JOIN loyalty_cards c ON c.apple_serial = d.serial_number
       WHERE d.device_library_identifier = $1 AND d.pass_type_identifier = $2
         AND ($3 = '' OR c.updated_at > $3::timestamptz)
       ORDER BY c.updated_at DESC`,
      [req.params.deviceLibraryIdentifier, passTypeId, String(req.query.passesUpdatedSince || "")],
    );
    if (!rows.length) return res.sendStatus(204);
    res.json({
      serialNumbers: rows.map((row) => row.apple_serial),
      lastUpdated: rows[0].updated_at.toISOString(),
    });
  } catch (error) {
    next(error);
  }
});

app.get("/v1/passes/:passTypeIdentifier/:serialNumber", authenticateApplePass, async (req, res, next) => {
  try {
    const pass = await createApplePass(req.appleCard, await getSettings());
    res.set({
      "Content-Type": "application/vnd.apple.pkpass",
      "Last-Modified": req.appleCard.updated_at.toUTCString(),
      "Cache-Control": "no-store",
    }).send(pass);
  } catch (error) {
    await logIntegrationError("apple", "serve_updated_pass", error);
    next(error);
  }
});

app.post("/v1/log", (req, res) => {
  const logs = Array.isArray(req.body?.logs) ? req.body.logs : [];
  for (const line of logs.slice(0, 50)) console.warn("[apple-pass]", String(line).slice(0, 400));
  res.sendStatus(200);
});

app.use((error, _req, res, _next) => {
  if (error.statusCode) return sendError(res, error);
  console.error("Wallet API request failed:", error.message);
  return sendError(res, error);
});

const isDirectRun = process.argv[1] &&
  resolve(process.argv[1]) === resolve("src/server.js");

if (isDirectRun) {
  const server = app.listen(config.port, "0.0.0.0", () => {
    console.log(`Smart Loyalty Wallet API listening on port ${config.port}`);
  });

  async function shutdown() {
    server.close(async () => {
      await pool.end();
      process.exit(0);
    });
  }

  process.on("SIGTERM", shutdown);
  process.on("SIGINT", shutdown);
}

function escapeHtml(value) {
  return String(value || "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");
}
