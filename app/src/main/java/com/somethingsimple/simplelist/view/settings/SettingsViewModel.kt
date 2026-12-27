package com.somethingsimple.simplelist.view.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.somethingsimple.simplelist.data.Appearance
import com.somethingsimple.simplelist.data.SettingsRepository
import com.somethingsimple.simplelist.data.ThemeMode
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {
    private val error = MutableStateFlow(false)
    val storageError = error.asStateFlow()

    val appearance = repository.appearance
        .retryWhen { cause, attempt ->
            if (cause !is IOException) return@retryWhen false
            if (attempt == 0L) {
                emit(Appearance())
                error.value = true
            }
            delay(2_000)
            true
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setTheme(mode: ThemeMode) = save { repository.setTheme(mode) }

    fun setDynamicColors(enabled: Boolean) = save { repository.setDynamicColors(enabled) }

    fun dismissError() {
        error.value = false
    }

    private fun save(write: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                write()
            } catch (_: IOException) {
                error.value = true
            }
        }
    }
}
