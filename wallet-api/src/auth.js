import { getAuth } from "firebase-admin/auth";
import { getConfig } from "./config.js";
import { query } from "./db.js";

export function createAuthMiddleware() {
  const config = getConfig();
  return async function requireFirebaseUser(req, res, next) {
    const header = req.get("authorization") || "";
    const token = header.startsWith("Bearer ") ? header.slice(7) : "";
    if (!token) return res.status(401).json({ error: "Sign in to continue." });
    if (!config.firebaseServiceAccount) {
      return res.status(503).json({ error: "Authentication is not configured on the server." });
    }

    try {
      const decoded = await getAuth().verifyIdToken(token, true);
      const email = (decoded.email || "").trim().toLowerCase();
      if (!decoded.email_verified || !email) {
        return res.status(403).json({ error: "Verify your email before using Wallet features." });
      }
      const role = config.superAdminEmails.has(email) ? "super_admin" : "customer";
      const displayName = String(decoded.name || "").slice(0, 160);
      const { rows } = await query(
        `INSERT INTO app_users (firebase_uid, email, display_name, role)
         VALUES ($1, $2, $3, $4)
         ON CONFLICT (firebase_uid) DO UPDATE
           SET email = EXCLUDED.email, display_name = EXCLUDED.display_name,
               role = EXCLUDED.role,
               updated_at = now()
         RETURNING firebase_uid, email, display_name, role`,
        [decoded.uid, email, displayName, role],
      );
      req.user = rows[0];
      next();
    } catch (error) {
      if (error.code === "auth/id-token-expired" || error.code === "auth/invalid-id-token") {
        return res.status(401).json({ error: "Your session expired. Sign in again." });
      }
      next(error);
    }
  };
}

export function requireSuperAdmin(req, res, next) {
  if (req.user?.role !== "super_admin") {
    return res.status(403).json({ error: "Super Admin access is required." });
  }
  next();
}
