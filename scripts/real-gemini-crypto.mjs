import { createCipheriv, createDecipheriv, randomBytes, randomUUID } from "node:crypto";
import { fileURLToPath } from "node:url";

const KEY_BYTES = 32;
const NONCE_BYTES = 12;
const TAG_BYTES = 16;
const VALID_TIERS = new Set(["FREE", "PAID", "UNKNOWN"]);
const MODEL_PATTERN = /^[a-zA-Z0-9._-]+$/;

function decodeKek(kekBase64) {
  if (typeof kekBase64 !== "string" || !kekBase64.trim()) {
    throw new Error("CF_CREDENTIAL_KEK_V1 is required.");
  }
  const kek = Buffer.from(kekBase64.trim(), "base64");
  if (kek.length !== KEY_BYTES) {
    kek.fill(0);
    throw new Error("CF_CREDENTIAL_KEK_V1 must decode to 32 bytes.");
  }
  return kek;
}

function aad(userId, credentialId, purpose) {
  return Buffer.from(
    `contextflow:user-credential:${userId ?? "null"}:${credentialId}:${purpose}`,
    "utf8",
  );
}

function seal(plaintextBuf, keyBuf, aadBuf) {
  const nonce = randomBytes(NONCE_BYTES);
  const cipher = createCipheriv("aes-256-gcm", keyBuf, nonce, { authTagLength: TAG_BYTES });
  cipher.setAAD(aadBuf);
  const ciphertext = Buffer.concat([cipher.update(plaintextBuf), cipher.final()]);
  const authTag = cipher.getAuthTag();
  return Buffer.concat([nonce, ciphertext, authTag]);
}

function open(blobBuf, keyBuf, aadBuf) {
  if (!Buffer.isBuffer(blobBuf) || blobBuf.length < NONCE_BYTES + TAG_BYTES) {
    throw new Error("Invalid encrypted payload.");
  }
  const nonce = blobBuf.subarray(0, NONCE_BYTES);
  const tag = blobBuf.subarray(blobBuf.length - TAG_BYTES);
  const ciphertext = blobBuf.subarray(NONCE_BYTES, blobBuf.length - TAG_BYTES);
  const decipher = createDecipheriv("aes-256-gcm", keyBuf, nonce, { authTagLength: TAG_BYTES });
  decipher.setAAD(aadBuf);
  decipher.setAuthTag(tag);
  return Buffer.concat([decipher.update(ciphertext), decipher.final()]);
}

export function encryptCredential(kekBase64, userId, credentialId, apiKey, kekVersion = "v1") {
  if (typeof apiKey !== "string" || !apiKey.trim()) {
    throw new Error("API key must not be blank.");
  }
  const kek = decodeKek(kekBase64);
  const dek = randomBytes(KEY_BYTES);
  const plaintext = Buffer.from(apiKey.trim(), "utf8");
  try {
    const encryptedSecret = seal(plaintext, dek, aad(userId, credentialId, "secret"));
    const wrappedDek = seal(dek, kek, aad(userId, credentialId, "dek"));
    return {
      encryptedSecretHex: encryptedSecret.toString("hex"),
      wrappedDekHex: wrappedDek.toString("hex"),
      kekVersion,
    };
  } finally {
    plaintext.fill(0);
    dek.fill(0);
    kek.fill(0);
  }
}

export function decryptCredential(
  kekBase64,
  userId,
  credentialId,
  encryptedSecretHex,
  wrappedDekHex,
) {
  const kek = decodeKek(kekBase64);
  const wrappedDek = Buffer.from(wrappedDekHex, "hex");
  const encryptedSecret = Buffer.from(encryptedSecretHex, "hex");
  let dek;
  try {
    dek = open(wrappedDek, kek, aad(userId, credentialId, "dek"));
    if (dek.length !== KEY_BYTES) {
      throw new Error("Invalid data encryption key length.");
    }
    return open(encryptedSecret, dek, aad(userId, credentialId, "secret")).toString("utf8");
  } finally {
    if (dek) dek.fill(0);
    kek.fill(0);
  }
}

export function maskApiKey(apiKey) {
  const trimmed = typeof apiKey === "string" ? apiKey.trim() : "";
  if (trimmed.length <= 4) {
    return "****";
  }
  return `****${trimmed.slice(-4)}`;
}

function sqlLiteral(value) {
  return `'${String(value).replace(/'/g, "''")}'`;
}

function assertTier(tier, label) {
  const normalized = String(tier || "").trim().toUpperCase();
  if (!VALID_TIERS.has(normalized)) {
    throw new Error(`${label} tier must be FREE, PAID, or UNKNOWN.`);
  }
  return normalized;
}

function disclosureSql(userId, credId, versionExpr, scope, tier) {
  if (tier === "PAID") {
    return "";
  }
  return `
INSERT INTO contextflow.privacy_disclosure_acknowledgements (
    id, actor_user_id, credential_id, credential_version, disclosure_version, scope, effective_tier
)
SELECT
    ${sqlLiteral(randomUUID())},
    ${sqlLiteral(userId)},
    ${sqlLiteral(credId)},
    ${versionExpr},
    'v1',
    ${sqlLiteral(scope)},
    ${sqlLiteral(tier)}
ON CONFLICT (actor_user_id, credential_id, credential_version, disclosure_version, scope) DO NOTHING;`;
}

export function buildSeedSql({
  kekBase64,
  userId,
  userEmail = "demo@contextflow.local",
  userDisplayName = "Demo User",
  userKey,
  userTier = "FREE",
  platformKey,
  platformTier = "FREE",
  textModel = "",
  embeddingModel = "",
}) {
  const uTier = assertTier(userTier, "User");
  const pTier = assertTier(platformTier, "Platform");
  const platformCredId = randomUUID();
  const userCredId = randomUUID();
  const platformSealed = encryptCredential(kekBase64, null, platformCredId, platformKey);
  const userSealed = encryptCredential(kekBase64, userId, userCredId, userKey);

  const lines = [
    "BEGIN;",
    `INSERT INTO contextflow.users (id, email, display_name)
VALUES (${sqlLiteral(userId)}, ${sqlLiteral(userEmail)}, ${sqlLiteral(userDisplayName)})
ON CONFLICT (id) DO NOTHING;`,
    `UPDATE contextflow.ai_credentials
SET status = 'ROTATED', updated_at = now()
WHERE owner_scope = 'PLATFORM' AND status = 'ACTIVE';`,
    `INSERT INTO contextflow.ai_credentials (
    id, owner_scope, owner_user_id, credential_version, status, masked_label,
    encrypted_secret, wrapped_dek, kek_version, declared_tier, verified_at
)
SELECT
    ${sqlLiteral(platformCredId)},
    'PLATFORM',
    NULL,
    COALESCE((SELECT MAX(credential_version) FROM contextflow.ai_credentials WHERE owner_scope = 'PLATFORM'), 0) + 1,
    'ACTIVE',
    ${sqlLiteral(maskApiKey(platformKey))},
    '\\x${platformSealed.encryptedSecretHex}',
    '\\x${platformSealed.wrappedDekHex}',
    ${sqlLiteral(platformSealed.kekVersion)},
    ${sqlLiteral(pTier)},
    now();`,
    disclosureSql(
      userId,
      platformCredId,
      `(SELECT credential_version FROM contextflow.ai_credentials WHERE id = ${sqlLiteral(platformCredId)})`,
      "WORKSPACE_OPERATION",
      pTier,
    ),
    `UPDATE contextflow.ai_credentials
SET status = 'ROTATED', updated_at = now()
WHERE owner_scope = 'USER' AND owner_user_id = ${sqlLiteral(userId)} AND status = 'ACTIVE';`,
    `INSERT INTO contextflow.ai_credentials (
    id, owner_scope, owner_user_id, credential_version, status, masked_label,
    encrypted_secret, wrapped_dek, kek_version, declared_tier, verified_at
)
SELECT
    ${sqlLiteral(userCredId)},
    'USER',
    ${sqlLiteral(userId)},
    COALESCE((SELECT MAX(credential_version) FROM contextflow.ai_credentials WHERE owner_scope = 'USER' AND owner_user_id = ${sqlLiteral(userId)}), 0) + 1,
    'ACTIVE',
    ${sqlLiteral(maskApiKey(userKey))},
    '\\x${userSealed.encryptedSecretHex}',
    '\\x${userSealed.wrappedDekHex}',
    ${sqlLiteral(userSealed.kekVersion)},
    ${sqlLiteral(uTier)},
    now();`,
    disclosureSql(
      userId,
      userCredId,
      `(SELECT credential_version FROM contextflow.ai_credentials WHERE id = ${sqlLiteral(userCredId)})`,
      "CREDENTIAL_SETUP",
      uTier,
    ),
    disclosureSql(
      userId,
      userCredId,
      `(SELECT credential_version FROM contextflow.ai_credentials WHERE id = ${sqlLiteral(userCredId)})`,
      "WORKSPACE_OPERATION",
      uTier,
    ),
  ];

  const cleanTextModel = String(textModel || "").trim();
  if (cleanTextModel) {
    if (!MODEL_PATTERN.test(cleanTextModel)) {
      throw new Error("Invalid textModel identifier.");
    }
    lines.push(
      `UPDATE contextflow.task_model_registry SET primary_model = ${sqlLiteral(cleanTextModel)}, updated_at = now() WHERE api_interface = 'INTERACTIONS';`,
    );
  }

  const cleanEmbedModel = String(embeddingModel || "").trim();
  if (cleanEmbedModel) {
    if (!MODEL_PATTERN.test(cleanEmbedModel)) {
      throw new Error("Invalid embeddingModel identifier.");
    }
    lines.push(
      `UPDATE contextflow.task_model_registry SET primary_model = ${sqlLiteral(cleanEmbedModel)}, updated_at = now() WHERE api_interface = 'EMBEDDINGS';`,
    );
  }

  lines.push("COMMIT;");
  return lines.filter(Boolean).join("\n");
}

async function main() {
  if (!process.argv.includes("--sql-from-stdin")) {
    throw new Error("Usage: node scripts/real-gemini-crypto.mjs --sql-from-stdin");
  }
  const chunks = [];
  for await (const chunk of process.stdin) {
    chunks.push(chunk);
  }
  const input = JSON.parse(Buffer.concat(chunks).toString("utf8"));
  process.stdout.write(`${buildSeedSql(input)}\n`);
}

if (process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]) {
  main().catch((err) => {
    process.stderr.write(`${err.message}\n`);
    process.exit(1);
  });
}
