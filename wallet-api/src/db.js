import pg from "pg";
import { getConfig } from "./config.js";

const { Pool } = pg;
const config = getConfig();

if (!config.databaseUrl) {
  throw new Error("DATABASE_URL is required. Configure the server database before starting Wallet API.");
}

export const pool = new Pool({
  connectionString: config.databaseUrl,
  ssl: process.env.PGSSLMODE === "disable" ? false : undefined,
  max: Math.max(1, Number.parseInt(process.env.PG_POOL_MAX || "10", 10) || 10),
  idleTimeoutMillis: 30_000,
  connectionTimeoutMillis: 10_000,
});

export async function query(text, values = []) {
  return pool.query(text, values);
}

export async function logIntegrationError(provider, operation, error) {
  const raw = String(error?.response?.data?.error?.message || error?.message || error || "Unknown provider error");
  const safe = raw
    .replace(/Bearer\s+[A-Za-z0-9._~-]+/gi, "Bearer [redacted]")
    .replace(/"private_key"\s*:\s*"[^"]+"/gi, '"private_key":"[redacted]"')
    .replace(/eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+/g, "[redacted-token]")
    .slice(0, 1000);
  try {
    await query(
      "INSERT INTO wallet_integration_errors (provider, operation, message) VALUES ($1, $2, $3)",
      [provider, operation, safe],
    );
  } catch (logError) {
    console.error("Could not store Wallet integration error:", logError.message);
  }
  console.error(`[wallet:${provider}:${operation}] ${safe}`);
}

export async function transaction(callback) {
  const client = await pool.connect();
  try {
    await client.query("BEGIN");
    const result = await callback(client);
    await client.query("COMMIT");
    return result;
  } catch (error) {
    await client.query("ROLLBACK");
    throw error;
  } finally {
    client.release();
  }
}
