package com.godam.tm.domain

fun checklistNameError(value: String, label: String): String? = when {
    value.isBlank() -> "${label} 이름을 입력해 주세요."
    value.trim().length > 100 -> "${label} 이름은 100자 이내로 입력해 주세요."
    else -> null
}

fun matchesCompletionFilter(completed: Boolean, filter: Int): Boolean = when (filter) {
    1 -> !completed
    2 -> completed
    else -> true
}
