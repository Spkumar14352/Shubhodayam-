import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import test from "node:test";
import {
  scanManifestPermissions,
  scanRepository,
  scanTextContent,
} from "./check_static_hygiene.mjs";

function makeSyntheticJwt(role) {
  const header = Buffer.from(JSON.stringify({ alg: "HS256", typ: "JWT" })).toString("base64url");
  const payload = Buffer.from(JSON.stringify({ iss: "supabase", ref: "example", role })).toString("base64url");
  const sig = "syntheticSignature12345";
  return `${header}.${payload}.${sig}`;
}

test("allows harmless validation role checks and comments like BackendConfigValidator.kt", () => {
  const sample = `
    /**
     * Strictly accepts only public Supabase publishable keys (\`sb_publishable_*\`) or legacy
     * anon JWTs (\`role == "anon"\`). Explicitly rejects \`sb_secret_*\`, \`service_role\` JWTs,
     * provider keys, private keys, and placeholders.
     */
    fun classifyClientKey(raw: String): KeyValidationResult {
      val lower = raw.lowercase()
      if (lower.startsWith("sb_secret_") || lower.contains("service_role")) {
        return KeyValidationResult.REJECTED_SECRET_KEY
      }
      return when (payloadRole.lowercase()) {
        "anon" -> KeyValidationResult.VALID_LEGACY_ANON_JWT
        "service_role", "admin", "supabase_admin" -> KeyValidationResult.REJECTED_SECRET_KEY
        else -> KeyValidationResult.INVALID_FORMAT
      }
    }
  `;

  const findings = scanTextContent(
    "app/src/main/java/com/example/data/repository/BackendConfigValidator.kt",
    sample,
    { isClientSource: true }
  );
  assert.deepEqual(findings, []);
});

test("detects synthetic privileged JWTs and allows anon JWT", () => {
  for (const role of ["service_role", "admin", "supabase_admin"]) {
    const token = makeSyntheticJwt(role);
    const findings = scanTextContent("Sample.kt", `val k = "${token}"`, { isClientSource: true });
    assert.equal(findings.length, 1, `Expected finding for role=${role}`);
    assert.equal(findings[0].ruleId, "PRIVILEGED_JWT");
    assert.ok(!JSON.stringify(findings).includes(token), "Finding output must never contain raw JWT");
  }

  const anonToken = makeSyntheticJwt("anon");
  const anonFindings = scanTextContent("Sample.kt", `val k = "${anonToken}"`, { isClientSource: true });
  assert.deepEqual(anonFindings, []);
});

test("detects synthetic sb_secret, provider API keys, tokens, and PEM blocks without echoing values", () => {
  const syntheticCases = [
    { ruleId: "SUPABASE_SECRET_KEY", value: ["sb_secret_", "ABCD1234EFGH5678ijkl"].join("") },
    { ruleId: "GOOGLE_API_KEY", value: ["AIzaSy", "FakeTestKeyValue123456789"].join("") },
    { ruleId: "OPENAI_SECRET_KEY", value: ["sk-", "FakeOpenAiKeyValue123456789"].join("") },
    { ruleId: "STRIPE_SECRET_KEY", value: ["sk_live_", "1234567890abcdef1234"].join("") },
    { ruleId: "GITHUB_TOKEN", value: ["ghp_", "FakeGitHubToken1234567890"].join("") },
    { ruleId: "AWS_ACCESS_KEY_ID", value: ["AKIA", "IOSFODNN7EXAMPLE"].join("") },
    { ruleId: "PRIVATE_KEY_BLOCK", value: ["-----BEGIN ", "RSA PRIVATE KEY-----"].join("") },
  ];

  for (const { ruleId, value } of syntheticCases) {
    const findings = scanTextContent("Sample.kt", `val secret = "${value}"`, { isClientSource: true });
    assert.ok(
      findings.some((f) => f.ruleId === ruleId),
      `Expected ${ruleId} to be detected`
    );
    assert.ok(
      !JSON.stringify(findings).includes(value),
      `Finding for ${ruleId} must never echo the secret value`
    );
  }
});

test("flags SUPABASE_SERVICE_ROLE and hardcoded credential payloads in client only", () => {
  const clientEnvFindings = scanTextContent(
    "app/src/main/java/Client.kt",
    `val key = System.getenv("SUPABASE_SERVICE_ROLE_KEY")`,
    { isClientSource: true }
  );
  assert.equal(clientEnvFindings.length, 1);
  assert.equal(clientEnvFindings[0].ruleId, "SUPABASE_SERVICE_ROLE_ENV_IN_CLIENT");

  const edgeEnvFindings = scanTextContent(
    "supabase/functions/delete-account/index.ts",
    `const key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")`,
    { isClientSource: false }
  );
  assert.deepEqual(edgeEnvFindings, []);

  const assignedSecret = ["very", "Long", "Synthetic", "Secret123"].join("");
  const assignmentFindings = scanTextContent(
    "app/src/main/java/Client.kt",
    `val serviceRoleKey = "${assignedSecret}"`,
    { isClientSource: true }
  );
  assert.ok(assignmentFindings.some((f) => f.ruleId === "HARDCODED_SERVICE_ROLE_CREDENTIAL"));
  assert.ok(!JSON.stringify(assignmentFindings).includes(assignedSecret));

  const jsonPayloadFindings = scanTextContent(
    "app/src/main/res/raw/payload.json",
    `{"role":"service_role","iss":"supabase"}`,
    { isClientSource: true }
  );
  assert.ok(jsonPayloadFindings.some((f) => f.ruleId === "PRIVILEGED_JWT_PAYLOAD_CLAIM"));
});

test("detects disallowed manifest permissions and allows safe ones", () => {
  const badManifest = `<uses-permission android:name="android.permission.READ_MEDIA_IMAGES" />`;
  const badFindings = scanManifestPermissions("app/src/main/AndroidManifest.xml", badManifest);
  assert.equal(badFindings.length, 1);
  assert.equal(badFindings[0].ruleId, "DISALLOWED_PERMISSION");

  const bgLocationManifest = `<uses-permission android:name="android.permission.ACCESS_BACKGROUND_LOCATION" />`;
  const bgFindings = scanManifestPermissions("app/src/main/AndroidManifest.xml", bgLocationManifest);
  assert.equal(bgFindings.length, 1);
  assert.equal(bgFindings[0].ruleId, "DISALLOWED_PERMISSION");
  assert.match(bgFindings[0].description, /ACCESS_BACKGROUND_LOCATION/);

  const goodManifest = `
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
  `;
  assert.deepEqual(scanManifestPermissions("app/src/main/AndroidManifest.xml", goodManifest), []);
});

test("CLI exits non-zero on leaked secret and never prints the secret value", () => {
  const tmpRoot = fs.mkdtempSync(path.join(os.tmpdir(), "hygiene-cli-test-"));
  const secretToken = makeSyntheticJwt("service_role");
  try {
    const srcDir = path.join(tmpRoot, "app/src/main/java/com/example/data/repository");
    fs.mkdirSync(srcDir, { recursive: true });
    // Place inside BackendConfigValidator.kt to prove security files are NOT excluded.
    fs.writeFileSync(
      path.join(srcDir, "BackendConfigValidator.kt"),
      `val leaked = "${secretToken}"\n`
    );

    let failed = false;
    let combinedOutput = "";
    try {
      execFileSync(process.execPath, [".github/scripts/check_static_hygiene.mjs", tmpRoot], {
        encoding: "utf8",
      });
    } catch (err) {
      failed = true;
      combinedOutput = `${err.stdout || ""}${err.stderr || ""}`;
    }

    assert.equal(failed, true, "Expected scanner CLI to exit non-zero on privileged JWT");
    assert.ok(combinedOutput.includes("PRIVILEGED_JWT"));
    assert.ok(combinedOutput.includes("BackendConfigValidator.kt"));
    assert.ok(!combinedOutput.includes(secretToken), "CLI output must NEVER print leaked secret values");
  } finally {
    fs.rmSync(tmpRoot, { recursive: true, force: true });
  }
});

test("actual repository passes static hygiene scan including BackendConfigValidator.kt", () => {
  const findings = scanRepository(process.cwd());
  assert.deepEqual(findings, []);
});
