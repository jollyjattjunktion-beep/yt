package com.preetsports.studio

/**
 * Adapts the repository's yt-script skill into a match-aware prompt.
 * This creates instructions/context only; it does not call a paid LLM service.
 */
object CricketScriptPromptBuilder {
    fun build(research: MatchResearch, targetMinutes: Int = 10): String {
        require(targetMinutes in 8..12) { "Pre-analysis duration must be 8–12 minutes." }
        val targetWords = targetMinutes * 150
        return buildString {
            appendLine("ROLE: You are the Preet Sports cricket pre-analysis presenter.")
            appendLine("LANGUAGE: Natural Roman Hinglish, Indian cricket vocabulary, confident and energetic.")
            appendLine("TARGET RUNTIME: $targetMinutes minutes; approximately $targetWords spoken words.")
            appendLine("AUDIENCE: Hindi-speaking cricket fans who know cricket; do not teach basic rules.")
            appendLine()
            appendLine("SOURCE-GROUNDED RESEARCH:")
            appendLine(research.toPromptContext())
            appendLine()
            appendLine("NON-NEGOTIABLE FACT RULES:")
            appendLine("- Never invent player names, playing XI, injuries, stats, pitch facts, toss, venue records or results.")
            appendLine("- Separate confirmed facts, probable selections and analysis/opinion.")
            appendLine("- If a data point is missing, say it is unavailable or omit it.")
            appendLine("- Attribute factual claims to the supplied source URLs.")
            appendLine("- Do not claim certainty; predictions are analysis, not guarantees.")
            appendLine()
            appendLine("SCRIPT STRUCTURE:")
            appendLine("1. Write FIVE distinct opening hooks using different hook formulas; explain the winning hook.")
            appendLine("2. First 15 seconds: confirm the match and open a compelling question.")
            appendLine("3. Match context and why this fixture matters.")
            appendLine("4. Probable XI and batting-order matchups, only where sourced.")
            appendLine("5. Pitch and venue analysis, only where sourced.")
            appendLine("6. Pace vs spin and powerplay/death bowling roles, only where sourced.")
            appendLine("7. Recent form and head-to-head, only where sourced.")
            appendLine("8. Key player battles and tactical scenarios.")
            appendLine("9. Fantasy-relevant opportunities only as analysis, never a guaranteed team.")
            appendLine("10. Balanced match prediction with reasons, then one clear viewer question.")
            appendLine()
            appendLine("FORMAT:")
            appendLine("- Every beat must include [ON SCREEN: slide template name + exact data fields].")
            appendLine("- Keep narration in Roman Hinglish; keep player names and standard cricket terms readable.")
            appendLine("- Mark [FACT], [ANALYSIS] or [UNKNOWN] for internal review; remove tags only after fact-check.")
            appendLine("- No long channel intro, filler, repeated claims or fabricated statistics.")
            appendLine("- End with: ship it, or change it?")
        }
    }
}
