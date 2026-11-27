package com.kyra2214.multbox.core.session

data class BoxSessionSnapshot(
    val boxId: String,
    val lastUrl: String,
    val pageTitle: String,
    val scrollX: Int,
    val scrollY: Int,
    val updatedAtEpochMillis: Long
)
