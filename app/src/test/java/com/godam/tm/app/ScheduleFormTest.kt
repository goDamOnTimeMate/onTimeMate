package com.godam.tm.app

import com.godam.tm.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ScheduleFormTest {
    private val monday = LocalDate.of(2026, 11, 30)
    private val prefs = UserPreferences()

    @Test fun onceOnlyFormHasNoRepeatAndAnHourLongSlot() {
        val schedule = ScheduleForm.blank(monday, prefs).copy(title = "  중간고사 ", arrivalMinute = 13 * 60).toSchedule("x")
        assertEquals("중간고사", schedule.title)
        assertEquals(0, schedule.repeatMask)
        assertEquals(14 * 60, schedule.endMinute)
        assertNull(schedule.departure)
    }

    @Test fun weeklyWithoutChosenDaysRepeatsOnTheScheduleWeekday() {
        val form = ScheduleForm.blank(monday, prefs).copy(title = "전공", weekly = true)
        assertEquals(1, form.repeatMask)
        assertTrue(form.toSchedule().occursOn(monday.plusWeeks(1)))
    }

    @Test fun titleOnlyEditRetainsTheExistingEndTime() {
        val saved = Schedule("s", "강의", monday, 540, 630, "")
        val edited = ScheduleForm.from(saved, emptyList(), prefs).copy(title = "수정").toSchedule()
        assertEquals(saved.copy(title = "수정"), edited)
    }

    @Test fun changingArrivalKeepsDurationWithinTheSameDay() {
        val saved = Schedule("s", "강의", monday, 540, 630, "")
        val form = ScheduleForm.from(saved, emptyList(), prefs)
        assertEquals(690, form.copy(arrivalMinute = 600).toSchedule().endMinute)
        assertEquals(1439, form.copy(arrivalMinute = 1410).toSchedule().endMinute)
    }

    @Test fun lastMinuteOfDayStillSaves() {
        val schedule = ScheduleForm.blank(monday, prefs).copy(title = "밤", arrivalMinute = 1439).toSchedule()
        assertTrue(schedule.endMinute > schedule.startMinute)
    }

    @Test fun travelAndPreparationBecomeADeparturePlan() {
        val form = ScheduleForm.blank(monday, prefs).copy(title = "팀플", place = RoutePlace("도서관"),
            mode = TravelMode.WALK, travelMinutes = "15", prepMinutes = "10")
        val plan = requireNotNull(form.toSchedule().departure)
        assertEquals(900, plan.estimate.seconds)
        assertEquals(10, plan.preparationMinutes)
        assertEquals(TravelMode.WALK, plan.route.mode)
        assertEquals("도서관", plan.route.destination.text)
    }

    @Test fun unchangedTravelKeepsTheFetchedEstimate() {
        val fetched = Instant.parse("2026-11-29T00:00:00Z")
        val route = RouteInput(RoutePlace("집"), RoutePlace("강의동"), TravelMode.TRANSIT)
        val saved = Schedule("s", "강의", monday, 540, 600, "강의동",
            departure = DeparturePlan(route, 20, TravelEstimate(1790, fetched)))
        val again = ScheduleForm.from(saved, emptyList(), prefs).copy(prepMinutes = "25").toSchedule()
        assertEquals(fetched, again.departure?.estimate?.fetchedAt)
        assertEquals(25, again.departure?.preparationMinutes)
        val changed = ScheduleForm.from(saved, emptyList(), prefs).copy(travelMinutes = "40").toSchedule()
        assertNull(changed.departure?.estimate?.fetchedAt)
    }

    @Test fun badNumbersAreReportedBeforeSaving() {
        val form = ScheduleForm.blank(monday, prefs).copy(title = "a")
        assertNotNull(form.copy(travelMinutes = "0").error())
        assertNotNull(form.copy(prepMinutes = "abc").error())
        assertNull(form.copy(travelMinutes = "").error())
    }

    @Test fun blankOriginComesBackBlankWhenEditing() {
        val saved = ScheduleForm.blank(monday, prefs).copy(title = "강의", travelMinutes = "20").toSchedule()
        assertEquals("현재 위치", saved.departure?.route?.origin?.text)
        val form = ScheduleForm.from(saved, emptyList(), prefs)
        assertEquals("", form.origin.text)
        // 그대로 다시 저장해도 같은 경로로 본다.
        assertEquals(saved.departure, form.toSchedule().departure)
    }

    @Test fun presetNeedsAPlaceAndNeverKeepsTravelTime() {
        val blank = ScheduleForm.blank(monday, prefs).copy(title = "강의")
        assertNull(blank.toFavorite(false))
        val form = blank.copy(place = RoutePlace("강의동"), prepMinutes = "15")
        val preset = requireNotNull(form.toFavorite(false))
        assertNull(preset.schedule)
        assertEquals("", preset.route.origin.text)
        assertEquals("현재 위치 → 강의동", preset.name)
        assertEquals(preset, form.copy(travelMinutes = "40").toFavorite(false))
        assertNull(form.copy(prepMinutes = "").toFavorite(false))
    }

    @Test fun routePresetKeepsTheScheduleAndClearsTheOldTravelTime() {
        val preset = requireNotNull(ScheduleForm.blank(monday, prefs).copy(title = "강의", place = RoutePlace("강의동"),
            origin = RoutePlace("집"), mode = TravelMode.CAR, prepMinutes = "15").toFavorite(false))
        val saved = Schedule("s", "알바", monday, 600, 690, "카페",
            departure = DeparturePlan(RouteInput(RoutePlace("학교"), RoutePlace("카페"), TravelMode.WALK), 5, TravelEstimate(600)))
        val form = ScheduleForm.from(saved, listOf("앞치마"), prefs).applying(preset)
        assertEquals("알바", form.title)
        assertEquals("강의동", form.place.text)
        assertEquals("집", form.origin.text)
        assertEquals(TravelMode.CAR, form.mode)
        assertEquals("15", form.prepMinutes)
        assertEquals("", form.travelMinutes)
        assertEquals(listOf("앞치마"), form.items)
        val result = form.toSchedule()
        assertNull(result.departure)
        assertEquals(600 to 690, result.startMinute to result.endMinute)
    }

    @Test fun schedulePresetRestoresTimeLengthAndRepeatOnTheChosenDate() {
        val source = ScheduleForm.from(Schedule("s", "전공", monday, 540, 630, "강의동", 5), emptyList(), prefs)
        val preset = requireNotNull(source.toFavorite(true))
        val day = monday.plusWeeks(2)
        val result = ScheduleForm.blank(day, prefs).applying(preset).toSchedule()
        assertEquals("전공", result.title)
        assertEquals(day, result.date)
        assertEquals(5, result.repeatMask)
        assertEquals(540 to 630, result.startMinute to result.endMinute)
        // 편집 중인 일정의 원래 길이보다 자주 쓰는 항목의 길이를 따른다.
        val other = ScheduleForm.from(Schedule("o", "회의", monday, 600, 615), emptyList(), prefs)
        assertEquals(630, other.applying(preset).toSchedule().endMinute)
    }
}
