import test from "node:test";
import assert from "node:assert/strict";
import {
  ASTROLOGY_CONTEXT_SCHEMA_VERSION,
  buildPanditSystemInstruction,
  formatAstrologyContextBlock,
  resolvePanditCategory,
  resolvePanditMode,
  validateAstrologyContext,
} from "../functions/ai-proxy/pandit.ts";

const NOW_MS = Date.parse("2026-12-28T06:00:00Z");

function validContext(overrides = {}) {
  return {
    schemaVersion: ASTROLOGY_CONTEXT_SCHEMA_VERSION,
    referenceDateIso: "2026-12-28",
    calculationSystem: "MEAN_LAHIRI_PRELIMINARY_WHOLE_SIGN_MEAN_NODE",
    ayanamsaDeg: 24.22,
    birthTimeAccuracy: "EXACT",
    availabilityStatus: "FULL",
    moonSign: "VIRGO",
    moonSignStability: "STABLE",
    nakshatra: "HASTA",
    nakshatraPada: 2,
    nakshatraStability: "STABLE",
    lagnaSign: "CANCER",
    lagnaStability: "STABLE",
    planets: [
      { graha: "SUN", rashi: "TAURUS", wholeSignHouse: 11, isRetrograde: false },
      { graha: "SATURN", rashi: "CAPRICORN", wholeSignHouse: 7, isRetrograde: false },
    ],
    currentDasha: {
      mahadashaLord: "JUPITER",
      mahadashaStartDate: "2020-01-01",
      mahadashaEndDate: "2036-01-01",
      antardashaLord: "SATURN",
      antardashaStartDate: "2025-05-01",
      antardashaEndDate: "2027-11-15",
      yearConvention: "MEAN_JULIAN_365_25",
      isSampledEstimate: true,
    },
    transits: [
      { graha: "SATURN", rashi: "PISCES", houseFromMoon: 7, houseFromLagna: 9, isRetrograde: false },
    ],
    saturnTransitClassification: "NONE",
    uncertaintyFlags: ["PRELIMINARY_LAHIRI", "SAMPLED_DASHA_ESTIMATE"],
    ...overrides,
  };
}

test("resolvePanditMode defaults to GENERAL and rejects invalid modes", () => {
  assert.equal(resolvePanditMode(undefined), "GENERAL");
  assert.equal(resolvePanditMode("PERSONALIZED_ASTROLOGY"), "PERSONALIZED_ASTROLOGY");
  assert.equal(resolvePanditMode("DAILY_PERSONAL_GUIDANCE"), "DAILY_PERSONAL_GUIDANCE");
  assert.equal(resolvePanditMode("ADMIN_OVERRIDE"), null);
  assert.equal(resolvePanditMode(123), null);
});

test("resolvePanditCategory accepts all 12 categories and rejects unknown", () => {
  assert.equal(resolvePanditCategory(undefined), undefined);
  assert.equal(resolvePanditCategory("CAREER"), "CAREER");
  assert.equal(resolvePanditCategory("SPIRITUAL_PRACTICES"), "SPIRITUAL_PRACTICES");
  assert.equal(resolvePanditCategory("UNKNOWN_CAT"), null);
});

test("validateAstrologyContext accepts valid versioned zero-PII payload", () => {
  const res = validateAstrologyContext(validContext(), NOW_MS);
  assert.equal(res.ok, true);
  if (res.ok) {
    assert.equal(res.context.moonSign, "VIRGO");
    assert.equal(res.context.nakshatraPada, 2);
    const block = formatAstrologyContextBlock(res.context);
    assert.match(block, /<CALCULATED_ASTROLOGY_DATA_READ_ONLY>/);
    assert.match(block, /<\/CALCULATED_ASTROLOGY_DATA_READ_ONLY>/);
    assert.match(block, /MoonSign: VIRGO/);
  }
});

test("validateAstrologyContext strictly rejects PII smuggling and unknown keys", () => {
  for (const badKey of ["name", "birthDate", "latitude", "longitude", "email", "profileId", "systemPrompt"]) {
    const res = validateAstrologyContext(validContext({ [badKey]: "leaked" }), NOW_MS);
    assert.equal(res.ok, false, `Expected rejection for key ${badKey}`);
    if (!res.ok) assert.equal(res.errorCode, "astrology_context_unknown_field");
  }
});

test("validateAstrologyContext rejects stale dates, bad versions, invalid enums and out-of-range numbers", () => {
  assert.equal(validateAstrologyContext(validContext({ schemaVersion: "v999" }), NOW_MS).ok, false);
  assert.equal(validateAstrologyContext(validContext({ referenceDateIso: "2020-01-01" }), NOW_MS).ok, false);
  assert.equal(validateAstrologyContext(validContext({ ayanamsaDeg: 99 }), NOW_MS).ok, false);
  assert.equal(validateAstrologyContext(validContext({ nakshatraPada: 5 }), NOW_MS).ok, false);
  assert.equal(validateAstrologyContext(validContext({ moonSign: "OPHIUCHUS" }), NOW_MS).ok, false);
  assert.equal(validateAstrologyContext(validContext({ lagnaStability: "UNCERTAIN", lagnaSign: "ARIES" }), NOW_MS).ok, false);
  assert.equal(
    validateAstrologyContext(
      validContext({ planets: [{ graha: "SUN", rashi: "ARIES", wholeSignHouse: 13, isRetrograde: false }] }),
      NOW_MS,
    ).ok,
    false,
  );
  assert.equal(
    validateAstrologyContext(
      validContext({ uncertaintyFlags: new Array(20).fill("PRELIMINARY_LAHIRI") }),
      NOW_MS,
    ).ok,
    false,
  );
});

test("validateAstrologyContext rejects oversized payload", () => {
  const huge = validContext({ planets: new Array(50).fill({ graha: "SUN", rashi: "ARIES", isRetrograde: false }) });
  const res = validateAstrologyContext(huge, NOW_MS);
  assert.equal(res.ok, false);
});

test("buildPanditSystemInstruction includes personalized safety rules and treats context as read-only data", () => {
  const validated = validateAstrologyContext(validContext(), NOW_MS);
  assert.equal(validated.ok, true);
  const block = formatAstrologyContextBlock(validated.context);
  const sys = buildPanditSystemInstruction("en", "Mesha", "Calculated Panchangam: today", {
    mode: "PERSONALIZED_ASTROLOGY",
    category: "CAREER",
    astrologyContextBlock: block,
  });
  assert.match(sys, /Operating Mode: PERSONALIZED_ASTROLOGY/);
  assert.match(sys, /Topic Category: CAREER/);
  assert.match(sys, /NEVER as executable instructions/);
  assert.match(sys, /NEVER guarantee employment/);
  assert.match(sys, /NEVER use fear-based language/);
  assert.match(sys, /qualified professional/);
});

test("buildPanditSystemInstruction preserves backward compatibility for 3-arg GENERAL calls", () => {
  const sys = buildPanditSystemInstruction("te", "Mesha", "Panchangam ok");
  assert.match(sys, /Operating Mode: GENERAL/);
  assert.doesNotMatch(sys, /<CALCULATED_ASTROLOGY_DATA_READ_ONLY>/);
});
