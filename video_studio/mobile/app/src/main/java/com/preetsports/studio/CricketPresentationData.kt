package com.preetsports.studio

/** All values in these models must come from imported or user-confirmed cricket data. */
data class CricketPlayer(
    val name: String,
    val role: String,
    val battingStyle: String? = null,
    val bowlingStyle: String? = null,
    val battingPosition: Int? = null,
    val expectedOvers: Double? = null,
    val recentFormLabel: String? = null,
    val photoPath: String? = null
)

data class PaceSpinStats(
    val paceWickets: Int?,
    val spinWickets: Int?,
    val sampleMatches: Int?,
    val periodLabel: String?
)

data class CricketTeamPresentation(
    val shortName: String,
    val fullName: String,
    val primaryHex: String,
    val players: List<CricketPlayer>
)

data class CricketMatchPresentation(
    val competition: String,
    val matchTitle: String,
    val venue: String?,
    val matchDateTime: String?,
    val firstTeam: CricketTeamPresentation,
    val secondTeam: CricketTeamPresentation,
    val paceSpin: PaceSpinStats? = null,
    val sourceNotes: List<String> = emptyList()
)
