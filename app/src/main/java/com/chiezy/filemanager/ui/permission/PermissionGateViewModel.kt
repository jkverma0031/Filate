package com.chiezy.filemanager.ui.permission

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.chiezy.filemanager.util.PermissionUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PermissionGateViewModel(application: Application) : AndroidViewModel(application) {

    private val _hasPermission = MutableStateFlow(PermissionUtils.hasStoragePermission(application))
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    fun checkPermission() {
        _hasPermission.value = PermissionUtils.hasStoragePermission(getApplication())
    }
}
