package com.godam.tm.domain

/** Templates keep user input, never a provider result or an old device location fix. */
object FavoriteTemplates {
    fun from(schedule: Schedule, withSchedule: Boolean): DepartureFavorite? {
        val plan = schedule.departure ?: return null
        val route = plan.route.copy(origin = plan.route.origin.forFavorite(), destination = plan.route.destination.forFavorite())
        val name = if (withSchedule) schedule.title else "${route.origin.text.ifBlank { "현재 위치" }} → ${route.destination.text}"
        val template = if (withSchedule) FavoriteSchedule(schedule.title, schedule.startMinute, schedule.endMinute, schedule.repeatMask) else null
        return DepartureFavorite("", name, route, plan.preparationMinutes, template)
    }

    fun contains(items: List<DepartureFavorite>, candidate: DepartureFavorite): Boolean =
        items.any { it.copy(id = "") == candidate.copy(id = "") }

    fun apply(draft: ScheduleDraft, favorite: DepartureFavorite): ScheduleDraft = draft.copy(
        title = favorite.schedule?.title ?: draft.title,
        startMinute = favorite.schedule?.startMinute ?: draft.startMinute,
        endMinute = favorite.schedule?.endMinute ?: draft.endMinute,
        repeatMask = favorite.schedule?.repeatMask ?: draft.repeatMask,
        location = favorite.route.destination.text,
        departure = null,
    )

    private fun RoutePlace.forFavorite(): RoutePlace = when {
        resolvedAt != null -> RoutePlace(text)
        text == "현재 위치" && point != null -> RoutePlace()
        else -> this
    }
}
