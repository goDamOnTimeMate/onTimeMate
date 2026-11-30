package com.godam.tm

import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.godam.tm.data.ScheduleDatabase
import com.godam.tm.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Invoked in phases by scripts/calendar100.py. Only the dedicated APK owns these fixtures. */
class Calendar100Test {
    private val app = ApplicationProvider.getApplicationContext<TmApplication>()
    private val runner = InstrumentationRegistry.getInstrumentation()
    private val day = LocalDate.parse(InstrumentationRegistry.getArguments().getString("date"))
    private val expected = (0 until 100).map { i ->
        val minute = if (i == 0) 1 else 480 + i * 4
        val date = if (i == 0) day else day.withDayOfMonth(1).plusDays((i % day.lengthOfMonth()).toLong())
        val plan = if (i % 5 == 1) DeparturePlan(RouteInput(RoutePlace("집"), RoutePlace("학교"), TravelMode.TRANSIT),
            i, TravelEstimate(600L + i)) else null
        Schedule(id = "cal100-$i", title = "검증 일정 $i", date = date, startMinute = minute, endMinute = minute + 5,
            location = "강의실 '$i'", repeatMask = if (i % 4 == 3) 21 else 0, departure = plan, alertEnabled = i % 2 == 0)
    }
    private val probe = expected.first()
    private val store get() = app.localSchedules.schedules
    private fun verify(rows: List<Schedule>) = assertEquals(expected.sortedBy { it.id }, rows.sortedBy { it.id })
    private fun report(name: String, value: String) = runner.sendStatus(2, Bundle().apply { putString(name, value) })
    private fun launch(): ActivityScenario<MainActivity> =
        ActivityScenario.launch(requireNotNull(app.packageManager.getLaunchIntentForPackage(app.packageName)))

    @Test fun seed() {
        check(app.packageName == "com.godam.tm.calendarBenchmark")
        runBlocking { app.preferences.save(app.preferences.now().copy(permissionsShown = true, alertsEnabled = false)) }
        ScheduleDatabase(app).use { db ->
            db.transaction {
                val oldRows = db.loadAll()
                check(oldRows.all { row -> expected.any { it.id == row.id } }) { "Unexpected rows in benchmark database" }
                oldRows.forEach { db.delete(it.id) }
                expected.forEach { db.save(it, true) }
            }
            verify(db.loadAll())
        }
    }

    @Test fun calendar() {
        repeat(30) {
            launch().use { scenario ->
                val screen = Screen(scenario)
                screen.await("홈")
                val ms = screen.measure("캘린더", "${day.year}년 ${day.monthValue}월")
                screen.await(probe.title)
                report("calendar_ms", ms.toString())
            }
        }
        launch().use { scenario ->
            val screen = Screen(scenario)
            screen.click("캘린더")
            val other = if (day.dayOfMonth == 1) day.plusDays(1) else day.minusDays(1)
            repeat(30) { i ->
                val target = if (i % 2 == 0) other else day
                val count = expected.count { it.occursOn(target) }
                val cell = "${target.monthValue}월 ${target.dayOfMonth}일" + (if (target == day) ", 오늘" else "") + ", 일정 ${count}개"
                val ms = screen.measure(cell, cell, requireSelected = true)
                report("day_select_ms", ms.toString())
            }
        }
    }

    @Test fun save() {
        launch().use { scenario ->
            val screen = Screen(scenario)
            screen.click("캘린더")
            var title = probe.title
            repeat(30) { i ->
                screen.scrollDown()
                screen.await(title)
                screen.click(title)
                screen.click("수정")
                title = if (i == 29) probe.title else "검증 수정 $i"
                screen.setTitle(title)
                screen.awaitTitle(title)
                screen.scrollDown()
                val ms = screen.measure("저장", title)
                screen.await("일정 상세")
                screen.click("뒤로")
                screen.await("${day.year}년 ${day.monthValue}월")
                screen.await(title)
                report("save_ms", ms.toString())
            }
            verify(runBlocking { store.load() })
        }
    }

    @Test fun offlineCrud() = runBlocking {
        repeat(20) { i ->
            val added = probe.copy(id = "cal100-crud-$i", title = "추가 $i")
            store.save(added, true)
            assertEquals(added, store.load().single { it.id == added.id })
            val edited = added.copy(location = "변경 $i")
            store.save(edited, false)
            assertEquals(edited, store.load().single { it.id == added.id })
            verify(store.delete(added.id))
        }
        report("crud", "20")
    }

    @Test fun reopened() {
        launch().use { scenario ->
            val screen = Screen(scenario)
            screen.click("캘린더")
            screen.await(probe.title)
            verify(app.localSchedules.scheduleRows.value)
            report("retained_pid", Process.myPid().toString())
        }
    }
}

/** Drive the normal Compose handlers on the real display clock. No Compose test clock or production probes. */
private class Screen(private val scenario: ActivityScenario<MainActivity>) {
    private fun View.composeRoot(): RootForTest? {
        if (this is RootForTest) return this
        if (this is ViewGroup) for (i in 0 until childCount) getChildAt(i).composeRoot()?.let { return it }
        return null
    }

    private fun SemanticsNode.find(predicate: (SemanticsNode) -> Boolean): SemanticsNode? {
        if (predicate(this)) return this
        for (child in children) child.find(predicate)?.let { return it }
        return null
    }

    private fun SemanticsNode.matches(label: String) =
        config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true ||
            config.getOrNull(SemanticsProperties.ContentDescription)?.contains(label) == true

    private fun withNode(label: String, predicate: (SemanticsNode) -> Boolean, use: (View, SemanticsNode) -> Unit) {
        val deadline = SystemClock.elapsedRealtime() + 10000
        while (SystemClock.elapsedRealtime() < deadline) {
            var found = false
            scenario.onActivity {
                val view = it.window.decorView
                view.composeRoot()?.semanticsOwner?.rootSemanticsNode?.find(predicate)?.let { node ->
                    use(view, node)
                    found = true
                }
            }
            if (found) return
            SystemClock.sleep(16)
        }
        error("Timed out locating $label")
    }

    fun await(text: String) = withNode(text, { it.matches(text) }) { _, _ -> }
    fun awaitTitle(text: String) = withNode(text, {
        it.config.getOrNull(SemanticsProperties.EditableText)?.text == text
    }) { _, _ -> }
    fun click(text: String) = withNode(text, { it.matches(text) && it.config.contains(SemanticsActions.OnClick) && !it.config.contains(SemanticsProperties.Disabled) }) { _, node ->
        check(node.config[SemanticsActions.OnClick].action!!.invoke())
    }
    fun scrollDown() = withNode("scroll", { it.config.contains(SemanticsActions.ScrollBy) }) { _, node ->
        node.config[SemanticsActions.ScrollBy].action!!.invoke(0f, 10000f)
    }
    fun setTitle(title: String) = withNode("일정 이름", { it.matches("일정 이름") && it.config.contains(SemanticsActions.SetText) }) { _, node ->
        check(node.config[SemanticsActions.SetText].action!!.invoke(AnnotatedString(title)))
    }

    fun measure(button: String, result: String, requireSelected: Boolean = false): Double {
        val committed = CountDownLatch(1)
        var elapsed = 0L
        withNode(button, { it.matches(button) && it.boundsInWindow.height > 0f }) { view, node ->
            check(view.isHardwareAccelerated)
            val root = requireNotNull(view.composeRoot())
            val click = requireNotNull(node.config[SemanticsActions.OnClick].action)
            val start = SystemClock.elapsedRealtimeNanos()
            val observer = view.viewTreeObserver
            observer.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    val match = root.semanticsOwner.rootSemanticsNode.find { it.matches(result) }
                    if (match != null && match.boundsInWindow.height > 0f &&
                        (!requireSelected || match.config.getOrNull(SemanticsProperties.Selected) == true)) {
                        observer.removeOnPreDrawListener(this)
                        observer.registerFrameCommitCallback {
                            elapsed = SystemClock.elapsedRealtimeNanos() - start
                            committed.countDown()
                        }
                    }
                    return true
                }
            })
            check(click())
        }
        if (!committed.await(10, TimeUnit.SECONDS)) {
            scenario.onActivity {
                val root = it.window.decorView.composeRoot()?.semanticsOwner?.rootSemanticsNode
                error("No committed frame for $button -> $result. Target bounds: ${root?.find { n -> n.matches(result) }?.boundsInWindow}")
            }
        }
        return elapsed / 1_000_000.0
    }
}
