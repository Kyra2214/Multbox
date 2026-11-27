package com.kyra2214.multbox.core.box.usecase

import com.kyra2214.multbox.core.box.repository.BoxRepository
import com.kyra2214.multbox.core.session.SessionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SelectedBoxStore(
    private val boxRepository: BoxRepository,
    private val sessionRepository: SessionRepository
) {
    private val _selectedBoxId = MutableStateFlow<String?>(null)
    val selectedBoxId: StateFlow<String?> = _selectedBoxId.asStateFlow()

    suspend fun restore() {
        val persistedId = sessionRepository.getSelectedBoxId()
        _selectedBoxId.value = persistedId?.takeIf { boxRepository.findById(it) != null }
        if (_selectedBoxId.value == null && persistedId != null) {
            sessionRepository.setSelectedBoxId(null)
        }
    }

    suspend fun select(id: String): Boolean {
        if (boxRepository.findById(id) == null) return false
        sessionRepository.setSelectedBoxId(id)
        _selectedBoxId.value = id
        return true
    }

    suspend fun clearIfSelected(id: String) {
        if (_selectedBoxId.value == id) {
            sessionRepository.setSelectedBoxId(null)
            _selectedBoxId.value = null
        }
    }
}
