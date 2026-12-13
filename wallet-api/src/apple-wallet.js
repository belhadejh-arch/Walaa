import { randomBytes } from "node:crypto";
import { lookup } from "node:dns/promises";
import { isIP } from "node:net";
import https from "node:https";
import { mkdtemp, rm, writeFile } from "node:fs/promises";
import { connect } from "node:http2";
import { tmpdir } from "node:os";
import path from "node:path";
import { PKPass } from "passkit-generator";
import { importPKCS8, SignJWT } from "jose";
import sharp from "sharp";
import { applePushReady, appleSigningReady, getConfig } from "./config.js";
import { logIntegrationError, query } from "./db.js";

function escapeXml(value) {
  return String(value || "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

function safeBrandColor(value) {
  const color = String(value || "");
  return /^#[0-9a-f]{6}$/i.test(color) ? color : "#176B5B";
}

function passColor(value) {
  const color = safeBrandColor(value).slice(1);
  const red = Number.parseInt(color.slice(0, 2), 16);
  const green = Number.parseInt(color.slice(2, 4), 16);
  const blue = Number.parseInt(color.slice(4, 6), 16);
  return `rgb(${red}, ${green}, ${blue})`;
}

function iconSvg(color, merchantName) {
  const initials = [...(merchantName || "SL").trim()].slice(0, 2).join("") || "SL";
  return `<svg xmlns="http://www.w3.org/2000/svg" width="160" height="160" viewBox="0 0 160 160"><rect width="160" height="160" rx="28" fill="${safeBrandColor(color)}"/><text x="80" y="98" text-anchor="middle" font-family="Arial,sans-serif" font-size="56" font-weight="700" fill="#fff">${escapeXml(initials)}</text></svg>`;
}

async function merchantLogo(card) {
  if (!card.logo_url) return null;
  let url;
  try {
    url = new URL(card.logo_url);
  } catch {
    return null;
  }
  if (url.protocol !== "https:" || !url.hostname || url.hostname === "localhost" || url.hostname.endsWith(".local")) {
    return null;
  }
  try {
    if (isIP(url.hostname)) return null;
    const addresses = await lookup(url.hostname, { all: true });
    if (!addresses.length || addresses.some(({ address }) => !isPublicAddress(address))) return null;
    const bytes = await new Promise((resolve, reject) => {
      const request = https.get({
        hostname: url.hostname,
        servername: url.hostname,
        path: `${url.pathname}${url.search}`,
        timeout: 4000,
        lookup: (_hostname, _options, callback) => callback(null, addresses[0].address, addresses[0].family),
      }, (response) => {
        const contentType = response.headers["content-type"] || "";
        const declaredLength = Number(response.headers["content-length"] || 0);
        if (response.statusCode !== 200 || !/^image\/(png|jpeg|webp|avif)$/i.test(contentType) || declaredLength > 2_000_000) {
          response.destroy();
          reject(new Error("Merchant logo is not a small HTTPS image."));
          return;
        }
        const chunks = [];
        let total = 0;
        response.on("data", (chunk) => {
          total += chunk.length;
          if (total > 2_000_000) {
            response.destroy(new Error("Merchant logo exceeds the size limit."));
          } else {
            chunks.push(chunk);
          }
        });
        response.on("end", () => resolve(Buffer.concat(chunks)));
        response.on("error", reject);
      });
      request.on("timeout", () => request.destroy(new Error("Merchant logo request timed out.")));
      request.on("error", reject);
    });
    return await sharp(bytes, { limitInputPixels: 10_000_000 }).resize(320, 100, { fit: "inside" }).png().toBuffer();
  } catch {
    return null;
  }
}

export function isPublicAddress(address) {
  if (address.includes(".")) {
    const parts = address.split(".").map(Number);
    if (parts.length !== 4 || parts.some((part) => !Number.isInteger(part) || part < 0 || part > 255)) return false;
    const [a, b] = parts;
    if (a === 0 || a === 10 || a === 127 || a >= 224 || (a === 100 && b >= 64 && b <= 127)) return false;
    if (a === 169 && b === 254) return false;
    if (a === 172 && b >= 16 && b <= 31) return false;
    if (a === 192 && [0, 2, 168].includes(b)) return false;
    if (a === 198 && (b === 18 || b === 19 || b === 51)) return false;
    if (a === 203 && b === 0) return false;
    if (a === 255 && b === 255) return false;
    return true;
  }
  const normalized = address.toLowerCase();
  if (normalized.startsWith("::ffff:")) return isPublicAddress(normalized.slice(7));
  if (normalized === "::" || normalized === "::1" || normalized.startsWith("fc") || normalized.startsWith("fd") ||
      normalized.startsWith("fe8") || normalized.startsWith("fe9") || normalized.startsWith("fea") ||
      normalized.startsWith("feb") || normalized.startsWith("ff") || normalized.startsWith("2001:db8")) return false;
  const firstSegment = Number.parseInt(normalized.split(":")[0] || "0", 16);
  return firstSegment >= 0x2000 && firstSegment <= 0x3fff;
}

function passJson(card, settings, config) {
  const fields = [
    { key: "points", label: "POINTS", value: String(card.current_points) },
    { key: "visits", label: "VISITS", value: String(card.total_visits) },
  ];
  return {
    formatVersion: 1,
    passTypeIdentifier: settings.apple_pass_type_id,
    serialNumber: card.apple_serial,
    teamIdentifier: settings.apple_team_id || config.apple.teamId,
    organizationName: card.merchant_name,
    description: `${card.program_name} loyalty card`,
    logoText: card.merchant_name,
    foregroundColor: "rgb(255, 255, 255)",
    backgroundColor: passColor(card.brand_color),
    labelColor: "rgb(226, 244, 239)",
    storeCard: {
      primaryFields: [{ key: "member", label: "MEMBER", value: card.customer_name }],
      secondaryFields: fields,
      auxiliaryFields: [
        { key: "reward", label: "NEXT REWARD", value: card.reward_description || "Ask the merchant" },
      ],
      backFields: [
        { key: "merchant", label: "Merchant", value: card.merchant_name },
        { key: "contact", label: "Contact", value: [card.merchant_phone, card.merchant_email, card.merchant_address].filter(Boolean).join(" · ") },
        { key: "membership", label: "Membership ID", value: card.id },
      ],
    },
    barcodes: [{
      format: "PKBarcodeFormatQR",
      message: card.qr_token,
      messageEncoding: "iso-8859-1",
      altText: card.id.slice(0, 8).toUpperCase(),
    }],
    webServiceURL: `${(settings.public_base_url || config.publicBaseUrl).replace(/\/$/, "")}/v1`,
    authenticationToken: card.apple_auth_token,
    userInfo: { cardId: card.id },
  };
}

export async function createApplePass(card, settings) {
  const config = getConfig();
  if (!appleSigningReady(config, settings)) {
    const error = new Error("Apple Wallet is not configured. Add the Pass Type ID and signing credentials on the server.");
    error.statusCode = 503;
    throw error;
  }
  if (!settings.public_base_url && !config.publicBaseUrl) {
    const error = new Error("PUBLIC_BASE_URL is required for Apple Wallet pass updates.");
    error.statusCode = 503;
    throw error;
  }

  const folder = await mkdtemp(path.join(tmpdir(), "smart-loyalty-pass-"));
  try {
    const logo = await merchantLogo(card);
    if (!logo) throw new Error("The merchant's HTTPS logo could not be fetched safely. No Apple pass was issued.");
    const assets = {};
    const png = await sharp(Buffer.from(iconSvg(card.brand_color || "#176B5B", card.merchant_name)))
      .png()
      .toBuffer();
    assets["icon.png"] = png;
    assets["icon@2x.png"] = await sharp(png).resize(320, 320).png().toBuffer();
    assets["logo.png"] = logo;
    assets["logo@2x.png"] = await sharp(logo).resize(640, 200, { fit: "inside" }).png().toBuffer();
    await Promise.all(Object.entries(assets).map(([name, data]) => writeFile(path.join(folder, name), data)));
    await writeFile(path.join(folder, "pass.json"), JSON.stringify(passJson(card, settings, config)));
    const pass = await PKPass.from(
      {
        model: folder,
        certificates: {
          wwdr: Buffer.from(config.apple.wwdrCertPem),
          signerCert: Buffer.from(config.apple.signerCertPem),
          signerKey: Buffer.from(config.apple.signerKeyPem),
          signerKeyPassphrase: config.apple.signerKeyPassphrase,
        },
      },
      {},
    );
    return await pass.getAsBuffer();
  } catch (error) {
    error.walletOperation = "generate_apple_pkpass";
    throw error;
  } finally {
    await rm(folder, { recursive: true, force: true });
  }
}

async function sendApnsPush(pushToken, settings) {
  const config = getConfig();
  const teamId = settings.apple_team_id || config.apple.teamId;
  const key = await importPKCS8(config.apple.apnsKey, "ES256");
  const bearer = await new SignJWT({})
    .setProtectedHeader({ alg: "ES256", kid: config.apple.apnsKeyId, typ: "JWT" })
    .setIssuer(teamId)
    .setIssuedAt()
    .sign(key);
  const host = config.apple.production ? "https://api.push.apple.com" : "https://api.sandbox.push.apple.com";
  const session = connect(host);
  try {
    await new Promise((resolve, reject) => {
      const timeout = setTimeout(() => {
        session.destroy(new Error("APNs connection timed out."));
        reject(new Error("APNs connection timed out."));
      }, 5000);
      session.once("connect", () => {
        clearTimeout(timeout);
        resolve();
      });
      session.once("error", (error) => {
        clearTimeout(timeout);
        reject(error);
      });
    });
    await new Promise((resolve, reject) => {
      const request = session.request({
        ":method": "POST",
        ":path": `/3/device/${pushToken}`,
        authorization: `bearer ${bearer}`,
        "apns-topic": settings.apple_pass_type_id,
        "apns-push-type": "background",
        "apns-priority": "5",
        "content-type": "application/json",
      });
      const timeout = setTimeout(() => request.destroy(new Error("APNs request timed out.")), 8000);
      let responseBody = "";
      request.setEncoding("utf8");
      request.on("response", (headers) => {
        request.on("data", (chunk) => { responseBody += chunk; });
        request.on("end", () => {
          clearTimeout(timeout);
          const status = Number(headers[":status"]);
          if (status >= 200 && status < 300) return resolve();
          reject(new Error(`APNs returned ${status}: ${responseBody.slice(0, 300)}`));
        });
      });
      request.on("error", (error) => {
        clearTimeout(timeout);
        reject(error);
      });
      request.end("{}");
    });
  } finally {
    session.close();
  }
}

export async function notifyAppleDevices(card, settings) {
  const config = getConfig();
  if (!applePushReady(config, settings.apple_team_id || config.apple.teamId)) return { skipped: true };
  const { rows } = await query(
    "SELECT push_token FROM apple_device_registrations WHERE serial_number = $1",
    [card.apple_serial],
  );
  const failures = await Promise.all(rows.map(async ({ push_token: token }) => {
    try {
      await sendApnsPush(token, settings);
      return false;
    } catch (error) {
      await logIntegrationError("apple", "send_apns_update", error);
      return true;
    }
  }));
  return { sent: failures.length - failures.filter(Boolean).length, failed: failures.filter(Boolean).length };
}

export function newAppleAuthToken() {
  return randomBytes(32).toString("hex");
}

export async function currentCardBySerial(serial) {
  const { rows } = await query(
    `SELECT c.id, c.customer_uid, c.current_points, c.current_stamps, c.total_visits,
            c.qr_token, c.apple_serial, c.apple_auth_token, c.google_object_id,
            c.updated_at,
            u.display_name AS customer_name, p.id AS program_id, p.name AS program_name,
            p.reward_description, p.required_goal, p.card_type,
            m.id AS merchant_id, m.name AS merchant_name, m.logo_url, m.phone AS merchant_phone,
            m.email AS merchant_email, m.address AS merchant_address, m.brand_color
       FROM loyalty_cards c
       JOIN app_users u ON u.firebase_uid = c.customer_uid
       JOIN loyalty_programs p ON p.id = c.program_id
       JOIN merchants m ON m.id = p.merchant_id
      WHERE c.apple_serial = $1`,
    [serial],
  );
  return rows[0] || null;
}

export async function rotateAppleAuthToken(cardId) {
  const token = newAppleAuthToken();
  await query("UPDATE loyalty_cards SET apple_auth_token = $1 WHERE id = $2", [token, cardId]);
  return token;
}

