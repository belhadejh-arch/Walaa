import test from "node:test";
import assert from "node:assert/strict";
import { createSaveLink, googleClassId, googleObjectId } from "../src/google-wallet.js";
import { isPublicAddress } from "../src/apple-wallet.js";

test("Google Wallet object IDs are stable for a card", () => {
  const first = googleObjectId("1234567890123456789", "123e4567-e89b-12d3-a456-426614174000");
  const second = googleObjectId("1234567890123456789", "123e4567-e89b-12d3-a456-426614174000");
  assert.equal(first, second);
  assert.match(first, /^1234567890123456789\.sl_[a-zA-Z0-9_.-]+$/);
});

test("Google Wallet object IDs do not contain unsafe card characters", () => {
  const id = googleObjectId("1234567890123456789", "../card?token=secret");
  assert.equal(id.includes("/"), false);
  assert.equal(id.includes("?"), false);
});

test("Google class IDs remain stable and within provider ID limits", () => {
  const id = googleClassId("1234567890123456789", "program-name-with-arbitrary-user-input");
  assert.equal(id, googleClassId("1234567890123456789", "program-name-with-arbitrary-user-input"));
  assert.ok(id.length <= 64);
  assert.match(id, /^1234567890123456789\.p_[a-f0-9]{24}$/);
});

test("Google save links fail explicitly without real publisher credentials", async () => {
  delete process.env.GOOGLE_WALLET_SERVICE_ACCOUNT_JSON;
  process.env.GOOGLE_WALLET_ISSUER_ID = "";
  await assert.rejects(
    createSaveLink({ id: "card-1", program_id: "program-1" }, { google_issuer_id: "" }),
    (error) => error.statusCode === 503 && error.message.includes("not configured"),
  );
});

test("merchant logo fetch blocks private and reserved IP ranges", () => {
  for (const address of ["127.0.0.1", "10.0.0.2", "192.168.1.20", "169.254.10.3", "::1", "fd00::1"]) {
    assert.equal(isPublicAddress(address), false, `${address} must be blocked`);
  }
  assert.equal(isPublicAddress("8.8.8.8"), true);
});
