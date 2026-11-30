package com.chiezy.filemanager.data.repository

import com.chiezy.filemanager.data.model.ClipboardMode
import com.chiezy.filemanager.data.model.ClipboardState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

object ClipboardRepository {

    private val _clipboardState = MutableStateFlow<ClipboardState?>(null)
    val clipboardState: StateFlow<ClipboardState?> = _clipboardState.asStateFlow()

    fun copy(files: List<File>) {
        _clipboardState.value = ClipboardState(ClipboardMode.COPY, files)
    }

    fun move(files: List<File>) {
        _clipboardState.value = ClipboardState(ClipboardMode.MOVE, files)
    }

    fun clear() {
        _clipboardState.value = null
    }

    val current: ClipboardState?
        get() = _clipboardState.value
}
