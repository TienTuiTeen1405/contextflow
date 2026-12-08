import assert from "node:assert/strict";
import { randomBytes } from "node:crypto";
import { test } from "node:test";
import {
  buildSeedSql,
  decryptCredential,
  encryptCredential,
  maskApiKey,
} from "../real-gemini-crypto.mjs";

const DEMO_USER_ID = "d0000000-0000-4000-8000-000000000001";

test("encryptCredential and decryptCredential round-trip USER and PLATFORM scopes", () => {
  const kekBase64 = randomBytes(32).toString("base64");
  const userCredId = "11111111-1111-4111-8111-111111111111";
  const platformCredId = "22222222-2222-4222-8222-222222222222";

  const userSealed = encryptCredential(kekBase64, DEMO_USER_ID, userCredId, "AIzaSyUserTestKey123");
  assert.equal(userSealed.kekVersion, "v1");
  assert.equal(
    decryptCredential(
      kekBase64,
      DEMO_USER_ID,
      userCredId,
      userSealed.encryptedSecretHex,
      userSealed.wrappedDekHex,
    ),
    "AIzaSyUserTestKey123",
  );

  const platformSealed = encryptCredential(kekBase64, null, platformCredId, "AIzaSyPlatTestKey456");
  assert.equal(
    decryptCredential(
      kekBase64,
      null,
      platformCredId,
      platformSealed.encryptedSecretHex,
      platformSealed.wrappedDekHex,
    ),
    "AIzaSyPlatTestKey456",
  );

  assert.throws(() =>
    decryptCredential(
      kekBase64,
      "99999999-9999-4999-8999-999999999999",
      userCredId,
      userSealed.encryptedSecretHex,
      userSealed.wrappedDekHex,
    ),
  );
  assert.throws(() =>
    decryptCredential(
      kekBase64,
      DEMO_USER_ID,
      platformCredId,
      platformSealed.encryptedSecretHex,
      platformSealed.wrappedDekHex,
    ),
  );
});

test("maskApiKey hides prefix and retains only last 4 characters", () => {
  assert.equal(maskApiKey("AIzaSySecret1234"), "****1234");
  assert.equal(maskApiKey("abc"), "****");
});

test("buildSeedSql emits encrypted credentials, disclosure acks, and model overrides without leaking plaintext", () => {
  const kekBase64 = randomBytes(32).toString("base64");
  const userSecret = "AIzaSySuperSecretUserKey9876";
  const platformSecret = "AIzaSySuperSecretPlatKey5432";

  const sql = buildSeedSql({
    kekBase64,
    userId: DEMO_USER_ID,
    userEmail: "demo@contextflow.local",
    userDisplayName: "Demo User",
    userKey: userSecret,
    userTier: "FREE",
    platformKey: platformSecret,
    platformTier: "PAID",
    textModel: "gemini-2.5-flash",
    embeddingModel: "gemini-embedding-001",
  });

  assert.equal(sql.includes(userSecret), false);
  assert.equal(sql.includes(platformSecret), false);
  assert.match(sql, /BEGIN;/);
  assert.match(sql, /COMMIT;/);
  assert.match(sql, /INSERT INTO contextflow\.users/);
  assert.match(sql, /UPDATE contextflow\.ai_credentials[\s\S]*status = 'ROTATED'/);
  assert.match(sql, /'PLATFORM'/);
  assert.match(sql, /'USER'/);
  assert.match(sql, /'\\x[0-9a-f]+'/);
  assert.match(sql, /privacy_disclosure_acknowledgements/);
  assert.match(sql, /'CREDENTIAL_SETUP'/);
  assert.match(sql, /'WORKSPACE_OPERATION'/);
  assert.match(sql, /primary_model = 'gemini-2\.5-flash'/);
  assert.match(sql, /primary_model = 'gemini-embedding-001'/);
});
