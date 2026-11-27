package com.kyra2214.multbox.core.context

data class SavedContextDocument(
    val id: String,
    val boxId: String,
    val providerKey: String,
    val projectName: String,
    val title: String,
    val sourceUrl: String,
    val markdown: String,
    val version: Int,
    val createdAtEpochMillis: Long
)
