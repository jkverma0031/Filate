package com.chiezy.filemanager.tools.model

import java.util.Locale

object ToolRegistry {

    val allTools: List<AppTool> = AppTool.entries

    val freeTools: List<AppTool> = allTools.filter { it.isFreeByDefault }

    val paidTools: List<AppTool> = allTools.filter { !it.isFreeByDefault }

    private val universalFileToolSet = listOf(
        AppTool.BATCH_RENAMER,
        AppTool.SECURE_SHREDDER
    )

    fun toolsByCategory(category: ToolCategory): List<AppTool> {
        return allTools.filter { it.category == category }
    }

    fun findById(id: String?): AppTool? {
        val normalized = id?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return allTools.firstOrNull {
            it.id.equals(normalized, ignoreCase = true) ||
                it.name.equals(normalized, ignoreCase = true)
        }
    }

    fun findByProductId(productId: String?): AppTool? {
        val normalized = productId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return allTools.firstOrNull { it.playProductId == normalized }
    }

    fun toolsForExtensions(extensions: Set<String>): List<AppTool> {
        if (extensions.isEmpty()) return emptyList()
        val normalized = extensions
            .asSequence()
            .map { it.trim().lowercase(Locale.ROOT).removePrefix(".") }
            .filter { it.isNotEmpty() }
            .toSet()
        if (normalized.isEmpty()) return emptyList()

        return allTools.filter { tool ->
            tool.supportedExtensions.any { it in normalized }
        }
    }

    fun universalFileTools(): List<AppTool> = universalFileToolSet
}
