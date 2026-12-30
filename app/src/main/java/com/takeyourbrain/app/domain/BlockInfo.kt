package com.takeyourbrain.app.domain

/**
 * Что показать на экране блокировки: какое приложение и почему.
 * [onlyLimit] — нарушен только дневной лимит: значит, время из банка откроет приложение.
 */
data class BlockInfo(
    val packageName: String,
    val decision: BlockDecision,
    val onlyLimit: Boolean = false,
)
