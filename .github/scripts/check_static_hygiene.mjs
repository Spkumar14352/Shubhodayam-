#!/usr/bin/env node
/**
 * Static manifest permission and credential hygiene scanner for Shubhodayam CI.
 *
 * Design rules:
 *  - Scans ALL source files in app/src/main/ and supabase/functions/ (no file exclusions).
 *  - Distinguishes harmless validation/role-name references (e.g. `contains("service_role")`,
 *    `"service_role" -> ...`, doc comments) from actual hardcoded credentials and privileged JWTs.
 *  - NEVER prints matched line contents or secret values to stdout/stderr.
 */

import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

export const ALLOWED_FOREGROUND_LOCATION_PERMISSIONS = [
  "ACCESS_COARSE_LOCATION",
  "ACCESS_FINE_LOCATION",
];

const DISALLOWED_PERMISSIONS = [
  "ACCESS_BACKGROUND_LOCATION",
  "ACCESS_MEDIA_LOCATION",
  "READ_EXTERNAL_STORAGE",
  "WRITE_EXTERNAL_STORAGE",
  "READ_MEDIA_IMAGES",
  "READ_MEDIA_VIDEO",
  "MANAGE_EXTERNAL_STORAGE",
  "REQUEST_INSTALL_PACKAGES",
  "READ_SMS",
  "READ_CONTACTS",
  "READ_CALL_LOG",
];

const PRIVILEGED_JWT_ROLES = new Set(["service_role", "admin", "supabase_admin"]);

const JWT_TOKEN_REGEX = /\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\b/g;

const TEXT_EXTENSIONS = new Set([
  ".kt",
  ".kts",
  ".java",
  ".xml",
  ".json",
  ".properties",
  ".ts",
  ".tsx",
  ".js",
  ".mjs",
  ".cjs",
  ".sql",
  ".toml",
  ".txt",
]);

const SKIP_DIRS = new Set(["build", ".gradle", "node_modules", ".git"]);

const COMMON_SECRET_RULES = [
  {
    id: "SUPABASE_SECRET_KEY",
    description: "Hardcoded Supabase secret key (`sb_secret_*`) detected",
    regex: /\bsb_secret_[A-Za-z0-9_-]{12,}\b/,
  },
  {
    id: "GOOGLE_API_KEY",
    description: "Hardcoded Google API key pattern detected",
    regex: /\bAIzaSy[0-9A-Za-z_-]{20,}\b/,
  },
  {
    id: "OPENAI_SECRET_KEY",
    description: "Hardcoded OpenAI-style secret key pattern detected",
    regex: /\bsk-(?:proj-)?[0-9A-Za-z_-]{20,}\b/,
  },
  {
    id: "STRIPE_SECRET_KEY",
    description: "Hardcoded Stripe-style secret key pattern detected",
    regex: /\bsk_(?:live|test)_[0-9A-Za-z]{16,}\b/,
  },
  {
    id: "GITHUB_TOKEN",
    description: "Hardcoded GitHub personal/app token pattern detected",
    regex: /\bgh[pousr]_[0-9A-Za-z]{20,}\b/,
  },
  {
    id: "AWS_ACCESS_KEY_ID",
    description: "Hardcoded AWS access key ID pattern detected",
    regex: /\bAKIA[0-9A-Z]{16}\b/,
  },
  {
    id: "PRIVATE_KEY_BLOCK",
    description: "Embedded PEM private key block detected",
    regex: /-----BEGIN (?:[A-Z0-9 ]+ )?PRIVATE KEY-----/,
  },
];

const CLIENT_ONLY_SECRET_RULES = [
  {
    id: "SUPABASE_SERVICE_ROLE_ENV_IN_CLIENT",
    description: "Server-only SUPABASE_SERVICE_ROLE reference found in Android client source",
    regex: /\bSUPABASE_SERVICE_ROLE(?:_KEY)?\b/,
  },
  {
    id: "HARDCODED_SERVICE_ROLE_CREDENTIAL",
    description: "Suspicious hardcoded service-role credential assignment found in Android client source",
    regex: /\b(?:service_role_key|serviceRoleKey|SERVICE_ROLE_KEY)\s*[:=]\s*["'][^"']{12,}["']/,
  },
  {
    id: "PRIVILEGED_JWT_PAYLOAD_CLAIM",
    description: "Hardcoded JSON payload claiming privileged Supabase role found in Android client source",
    regex: /"\s*role\s*"\s*:\s*"\s*(?:service_role|admin|supabase_admin)\s*"/i,
  },
];

/**
 * Decodes the middle segment of a JWT and returns its lowercase `role` claim if present.
 */
export function extractJwtRole(token) {
  const parts = token.split(".");
  if (parts.length !== 3) return null;
  try {
    const base64 = parts[1].replace(/-/g, "+").replace(/_/g, "/");
    const padded = base64 + "=".repeat((4 - (base64.length % 4)) % 4);
    const json = Buffer.from(padded, "base64").toString("utf8");
    const parsed = JSON.parse(json);
    if (parsed && typeof parsed.role === "string") {
      return parsed.role.trim().toLowerCase();
    }
  } catch {
    return null;
  }
  return null;
}

/**
 * Scans a single file's text content and returns structured findings WITHOUT raw matched secrets.
 */
export function scanTextContent(filePath, content, { isClientSource = true } = {}) {
  const findings = [];
  const lines = content.split(/\r?\n/);

  for (let i = 0; i < lines.length; i += 1) {
    const line = lines[i];
    const lineNumber = i + 1;

    // 1. Decode any JWT-shaped token and flag privileged roles.
    JWT_TOKEN_REGEX.lastIndex = 0;
    let jwtMatch;
    while ((jwtMatch = JWT_TOKEN_REGEX.exec(line)) !== null) {
      const role = extractJwtRole(jwtMatch[0]);
      if (role && PRIVILEGED_JWT_ROLES.has(role)) {
        findings.push({
          file: filePath,
          line: lineNumber,
          ruleId: "PRIVILEGED_JWT",
          description: `Embedded JWT with privileged role=${role} detected`,
        });
      }
    }

    // 2. Common credential patterns across both Android client and Edge Functions.
    for (const rule of COMMON_SECRET_RULES) {
      if (rule.regex.test(line)) {
        findings.push({
          file: filePath,
          line: lineNumber,
          ruleId: rule.id,
          description: rule.description,
        });
      }
    }

    // 3. Client-only rules (Edge Functions may legitimately reference Deno.env SUPABASE_SERVICE_ROLE_KEY).
    if (isClientSource) {
      for (const rule of CLIENT_ONLY_SECRET_RULES) {
        if (rule.regex.test(line)) {
          findings.push({
            file: filePath,
            line: lineNumber,
            ruleId: rule.id,
            description: rule.description,
          });
        }
      }
    }
  }

  return findings;
}

export function scanManifestPermissions(manifestPath, content) {
  const findings = [];
  const lines = content.split(/\r?\n/);
  const regex = new RegExp(`\\b(${DISALLOWED_PERMISSIONS.join("|")})\\b`);

  for (let i = 0; i < lines.length; i += 1) {
    const match = regex.exec(lines[i]);
    if (match) {
      findings.push({
        file: manifestPath,
        line: i + 1,
        ruleId: "DISALLOWED_PERMISSION",
        description: `Disallowed broad or sensitive permission ${match[1]} declared in manifest`,
      });
    }
  }

  return findings;
}

function collectFiles(rootDir) {
  if (!fs.existsSync(rootDir)) return [];
  const results = [];

  function walk(dir) {
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const fullPath = path.join(dir, entry.name);
      if (entry.isDirectory()) {
        if (SKIP_DIRS.has(entry.name)) continue;
        walk(fullPath);
      } else if (entry.isFile()) {
        const ext = path.extname(entry.name).toLowerCase();
        if (TEXT_EXTENSIONS.has(ext)) {
          results.push(fullPath);
        }
      }
    }
  }

  walk(rootDir);
  return results.sort();
}

export function scanRepository(repoRoot = process.cwd()) {
  const findings = [];

  const manifestPath = path.join(repoRoot, "app/src/main/AndroidManifest.xml");
  if (fs.existsSync(manifestPath)) {
    const manifestContent = fs.readFileSync(manifestPath, "utf8");
    findings.push(
      ...scanManifestPermissions(
        path.relative(repoRoot, manifestPath).replace(/\\/g, "/"),
        manifestContent
      )
    );
  }

  const clientDir = path.join(repoRoot, "app/src/main");
  for (const file of collectFiles(clientDir)) {
    const content = fs.readFileSync(file, "utf8");
    findings.push(
      ...scanTextContent(
        path.relative(repoRoot, file).replace(/\\/g, "/"),
        content,
        { isClientSource: true }
      )
    );
  }

  const functionsDir = path.join(repoRoot, "supabase/functions");
  for (const file of collectFiles(functionsDir)) {
    const content = fs.readFileSync(file, "utf8");
    findings.push(
      ...scanTextContent(
        path.relative(repoRoot, file).replace(/\\/g, "/"),
        content,
        { isClientSource: false }
      )
    );
  }

  return findings;
}

const isDirectExecution =
  process.argv[1] &&
  path.resolve(process.argv[1]) === path.resolve(fileURLToPath(import.meta.url));

if (isDirectExecution) {
  const repoRoot = process.argv[2] ? path.resolve(process.argv[2]) : process.cwd();
  const findings = scanRepository(repoRoot);

  if (findings.length > 0) {
    for (const f of findings) {
      // Never print matched line contents or secret values.
      console.error(`::error file=${f.file},line=${f.line}::[${f.ruleId}] ${f.description}`);
    }
    console.error(`Static hygiene scan FAILED with ${findings.length} finding(s).`);
    process.exit(1);
  }

  console.log("Static manifest and secret hygiene checks passed (0 findings).");
}
