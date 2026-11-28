package com.godam.tm.domain

/** 기기에 저장하는 초안만 다룬다. 받는 곳이 정해지면 전송을 붙인다. */
interface SuggestionDraftStore {
    suspend fun load(): String
    suspend fun save(content: String): String
}

fun suggestionError(content: String): String? =
    if (content.length > 2_000) "건의 내용은 2,000자 이내로 입력해 주세요." else null
