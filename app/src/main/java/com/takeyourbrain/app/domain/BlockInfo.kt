package com.takeyourbrain.app.domain

/** Что показать на экране блокировки: какое приложение и почему. */
data class BlockInfo(
    val packageName: String,
    val decision: BlockDecision,
)
