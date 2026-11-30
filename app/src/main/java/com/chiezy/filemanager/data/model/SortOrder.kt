package com.chiezy.filemanager.data.model

enum class SortType(val displayName: String) {
    NAME("Name"),
    DATE("Date"),
    SIZE("Size"),
    TYPE("Type")
}

data class SortOrder(
    val type: SortType = SortType.NAME,
    val ascending: Boolean = true
)
