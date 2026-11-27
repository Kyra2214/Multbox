package com.kyra2214.multbox.core.box.usecase

class SelectBoxUseCase(
    private val selectedBoxStore: SelectedBoxStore
) {
    suspend operator fun invoke(id: String): Boolean =
        selectedBoxStore.select(id)
}
