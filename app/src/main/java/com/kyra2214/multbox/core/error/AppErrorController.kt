package com.kyra2214.multbox.core.error

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class MultboxAppError(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val message: String
)

class AppErrorController {
    private val _currentError = MutableStateFlow<MultboxAppError?>(null)
    val currentError: StateFlow<MultboxAppError?> = _currentError.asStateFlow()

    fun report(title: String, message: String) {
        _currentError.value = MultboxAppError(
            title = title,
            message = message
        )
    }

    fun clear(errorId: String? = null) {
        val current = _currentError.value ?: return
        if (errorId == null || current.id == errorId) {
            _currentError.value = null
        }
    }
}
