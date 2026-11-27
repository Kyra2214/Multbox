package com.kyra2214.multbox.core.box.model

enum class BoxLifecycleState {
    CREATED,
    ACTIVE,
    SUSPENDED,
    ARCHIVED,
    ERROR;

    fun canTransitionTo(next: BoxLifecycleState): Boolean {
        if (this == next) return true
        return when (this) {
            CREATED -> next in setOf(ACTIVE, SUSPENDED, ARCHIVED, ERROR)
            ACTIVE -> next in setOf(SUSPENDED, ARCHIVED, ERROR)
            SUSPENDED -> next in setOf(ACTIVE, ARCHIVED, ERROR)
            ARCHIVED -> next == CREATED
            ERROR -> next in setOf(CREATED, SUSPENDED, ARCHIVED)
        }
    }
}
