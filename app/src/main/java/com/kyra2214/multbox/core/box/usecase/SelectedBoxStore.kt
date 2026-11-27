package com.kyra2214.multbox.core.box.usecase

import com.kyra2214.multbox.core.box.repository.BoxRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SelectedBoxStore {
    private val _selectedBoxId = MutableStateFlow<String?>(null)
    val selectedBoxId: StateFlow<String?> = _selectedBoxId.asStateFlow()

    internal fun setSelected(id: String?) {
        _selectedBoxId.value = id
    }

    fun clearIfSelected(id: String) {
        if (_selectedBoxId.value == id) _selectedBoxId.value = null
    }
}

class SelectBoxUseCase(
    private val repository: BoxRepository,
    private val selectedBoxStore: SelectedBoxStore
) {
    suspend operator fun invoke(id: String): Boolean {
        if (repository.findById(id) == null) return false
        selectedBoxStore.setSelected(id)
        return true
    }
}
