package com.godam.tm.domain

/** Local drafts only. No submission contract until the team selects a receiver. */
interface SuggestionDraftStore {
    suspend fun load(): String
    suspend fun save(content: String): String
}

fun suggestionError(content: String): String? =
    if (content.length > 2_000) "건의 내용은 2,000자 이내로 입력해 주세요." else null
