package com.valence.app.data.ai

enum class GeminiModelOption(
    val modelId: String,
    val label: String,
    val shortLabel: String,
    val subtitle: String,
    val thinkingLevel: String
) {
    FLASH_LITE_3_5(
        modelId = "gemini-3.5-flash-lite",
        label = "Gemini 3.5 Flash-Lite",
        shortLabel = "3.5 Flash-Lite",
        subtitle = "Fastest · Free tier & lowest cost",
        thinkingLevel = "minimal"
    ),
    HELIUM(
        modelId = "gemini-helium",
        label = "Gemini Helium",
        shortLabel = "Helium",
        subtitle = "Balanced · Smarter synthesis (Recommended for paid)",
        thinkingLevel = "low"
    ),
    NEON_4(
        modelId = "gemini-4-neon",
        label = "Gemini 4 Neon",
        shortLabel = "4 Neon",
        subtitle = "Frontier intelligence · Paid tier only",
        thinkingLevel = "low"
    ),
    CARBON_4(
        modelId = "gemini-4-carbon",
        label = "Gemini 4 Carbon",
        shortLabel = "4 Carbon",
        subtitle = "Deepest reasoning · Paid tier only",
        thinkingLevel = "low"
    );

    companion object {
        fun fromModelId(id: String?): GeminiModelOption? =
            entries.firstOrNull { it.modelId == id }

        fun badgeLabel(modelId: String): String =
            fromModelId(modelId)?.shortLabel ?: "Gemini"
    }
}
