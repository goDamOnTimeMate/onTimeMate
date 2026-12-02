package com.godam.tm

import com.godam.tm.app.*
import com.godam.tm.domain.MascotKind
import com.godam.tm.domain.UserPreferences

/** 권한 안내·메이트 선택·사용법 안내를 모두 마친 설정. 첫 실행 화면이 다른 검사를 가리지 않게 한다. */
internal fun UserPreferences.introDone() = copy(
    permissionsShown = true,
    mascot = mascot ?: MascotKind.CIRCLE,
    seenFeatureGuides = setOf(CALENDAR_GUIDE_ID, REGISTER_GUIDE_ID, HOME_ADD_GUIDE_ID, TODO_GUIDE_ID, TODO_CHECK_GUIDE_ID),
)
