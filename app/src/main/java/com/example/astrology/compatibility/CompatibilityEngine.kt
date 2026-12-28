package com.example.astrology.compatibility

import com.example.astrology.birthprofile.BirthChartReadinessValidator
import com.example.astrology.birthprofile.BirthProfile
import com.example.astrology.engine.AstronomyEngineProvider
import com.example.astrology.engine.EphemerisProvider
import java.time.Instant
import java.time.LocalDate
import java.time.Period

/**
 * Offline-first Marriage Compatibility engine combining:
 * - Adult-only (≥ 18 years) and self-comparison safeguards.
 * - [CompatibilityUncertaintyEvaluator] for Exact / Approximate / Unknown birth times.
 * - [AshtakootaCalculator] (36-point North Indian convention, neutral directional orderings default).
 * - Optional [RegionalMatchingCalculator] (separate South Indian / Telugu Dasa Porutham reference).
 * - Optional [KujaDoshaCalculator] (separate Lagna/Moon/Venus educational classification).
 *
 * ZERO network calls, ZERO AI calls, ZERO disk persistence of comparison outputs.
 */
class CompatibilityEngine(
    private val ephemerisProvider: EphemerisProvider = AstronomyEngineProvider,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
) {
    private val readinessValidator = BirthChartReadinessValidator(
        ephemerisProvider = ephemerisProvider,
        todayProvider = todayProvider,
    )
    private val uncertaintyEvaluator = CompatibilityUncertaintyEvaluator(
        ephemerisProvider = ephemerisProvider,
        readinessValidator = readinessValidator,
    )

    fun compare(
        personA: BirthProfile,
        personB: BirthProfile,
        roleMode: CompatibilityRoleMode = CompatibilityRoleMode.SHOW_BOTH_ORDERINGS,
        includeRegionalMatching: Boolean = true,
        includeKujaDosha: Boolean = true,
        referenceInstantUtc: Instant = Instant.now(),
    ): CompatibilityResult {
        // 1. Prevent self-comparison.
        if (personA.id == personB.id) {
            return CompatibilityResult.Blocked(
                reasonCode = "SELF_COMPARISON",
                messageEn = "Please select two different birth profiles to compare.",
                messageTe = "పోల్చడానికి దయచేసి రెండు వేర్వేరు జన్మ ప్రొఫైల్‌లను ఎంచుకోండి.",
            )
        }

        // 2. Adult-only safeguard (must be >= 18 years old as of reference date).
        val today = todayProvider()
        val ageA = Period.between(personA.birthDate, today).years
        val ageB = Period.between(personB.birthDate, today).years
        if (ageA < CompatibilityComputationResult.MINIMUM_ADULT_AGE_YEARS ||
            ageB < CompatibilityComputationResult.MINIMUM_ADULT_AGE_YEARS
        ) {
            return CompatibilityResult.Blocked(
                reasonCode = "ADULT_ONLY",
                messageEn = "Marriage compatibility comparison is available only for adults aged 18 years and older.",
                messageTe = "వివాహ పొంతన పోలిక 18 సంవత్సరాలు మరియు అంతకంటే ఎక్కువ వయస్సు గల పెద్దలకు మాత్రమే అందుబాటులో ఉంది.",
            )
        }

        // 3. Evaluate both profiles with full Phase 5B.2-C/D/E readiness & uncertainty rules.
        val evalA = uncertaintyEvaluator.evaluatePerson(personA)
        val evalB = uncertaintyEvaluator.evaluatePerson(personB)

        if (evalA is CompatibilityUncertaintyEvaluator.EvaluatedPerson.Blocked ||
            evalB is CompatibilityUncertaintyEvaluator.EvaluatedPerson.Blocked
        ) {
            val bA = (evalA as? CompatibilityUncertaintyEvaluator.EvaluatedPerson.Blocked)?.readiness
            val bB = (evalB as? CompatibilityUncertaintyEvaluator.EvaluatedPerson.Blocked)?.readiness
            val firstMsgEn = buildString {
                if (bA != null) append("${personA.displayName}: ${bA.message(com.example.data.model.Language.ENGLISH)}")
                if (bA != null && bB != null) append("\n")
                if (bB != null) append("${personB.displayName}: ${bB.message(com.example.data.model.Language.ENGLISH)}")
            }
            val firstMsgTe = buildString {
                if (bA != null) append("${personA.displayName}: ${bA.message(com.example.data.model.Language.TELUGU)}")
                if (bA != null && bB != null) append("\n")
                if (bB != null) append("${personB.displayName}: ${bB.message(com.example.data.model.Language.TELUGU)}")
            }
            return CompatibilityResult.Blocked(
                reasonCode = "READINESS_BLOCKED",
                messageEn = firstMsgEn,
                messageTe = firstMsgTe,
                readinessA = bA,
                readinessB = bB,
            )
        }

        val summaryA = (evalA as CompatibilityUncertaintyEvaluator.EvaluatedPerson.Ready).summary
        val summaryB = (evalB as CompatibilityUncertaintyEvaluator.EvaluatedPerson.Ready).summary

        // 4. Compute Ashtakoota + optional Regional + optional Kuja Dosha.
        val ashtakoota = AshtakootaCalculator.evaluate(summaryA, summaryB, roleMode)
        val regional = if (includeRegionalMatching) {
            RegionalMatchingCalculator.evaluate(summaryA, summaryB, roleMode)
        } else null
        val kuja = if (includeKujaDosha) {
            KujaDoshaCalculator.evaluate(summaryA, summaryB)
        } else null

        return CompatibilityResult.Computed(
            CompatibilityComputationResult(
                computedAtUtc = referenceInstantUtc,
                roleMode = roleMode,
                personA = summaryA,
                personB = summaryB,
                ashtakoota = ashtakoota,
                regionalMatching = regional,
                kujaDosha = kuja,
            ),
        )
    }
}
