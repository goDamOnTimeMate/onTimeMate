package com.godam.tm.domain

/** 개발용 화면과 기존 저장 경로에서 쓰는 초안 저장 계약. */
interface SuggestionDraftStore {
    suspend fun load(): String
    suspend fun save(content: String): String
}

internal data class SavedSuggestion(val content: String = "", val requestId: String? = null)

internal fun interface SuggestionSender {
    suspend fun submit(requestId: String, content: String)
}

fun suggestionError(content: String): String? =
    if (content.length > 2_000) "건의 내용은 2,000자 이내로 입력해 주세요." else null
