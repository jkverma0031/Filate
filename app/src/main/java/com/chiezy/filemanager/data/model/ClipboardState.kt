package com.chiezy.filemanager.data.model

import java.io.File

enum class ClipboardMode {
    COPY,
    MOVE
}

data class ClipboardState(
    val mode: ClipboardMode,
    val items: List<File>
)
