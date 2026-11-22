package com.example.previewvault.ui

import com.example.previewvault.data.repo.SaveResult
import com.example.previewvault.domain.model.CaptureState
import com.example.previewvault.domain.model.RetentionPolicy
import com.example.previewvault.domain.model.UserSettings
import com.example.previewvault.domain.search.DatePreset
import com.example.previewvault.testutil.FixedClock
import com.example.previewvault.testutil.InMemorySettingsStore
import com.example.previewvault.testutil.InMemoryStore
import com.example.previewvault.testutil.TestKeys
import com.example.previewvault.testutil.candidate
import com.example.previewvault.testutil.consentedSettings
import com.example.previewvault.testutil.newRepository
import com.example.previewvault.ui.detail.DetailUiState
import com.example.previewvault.ui.detail.DetailViewModel
import com.example.previewvault.ui.onboarding.OnboardingViewModel
import com.example.previewvault.ui.settings.SettingsViewModel
import com.example.previewvault.ui.setup.SetupViewModel
import com.example.previewvault.ui.timeline.TimelineUiState
import com.example.previewvault.ui.timeline.TimelineViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTests {
    private val clock = FixedClock(1_795_000_000_000L)
    private val store = InMemoryStore()
    private val repo = newRepository(store, clock)
    private val always: suspend () -> Boolean = { true }
    private val day = 24L * 60 * 60 * 1000

    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun resetMain() = Dispatchers.resetMain()

    private suspend fun seed(vararg texts: String) {
        texts.forEachIndexed { i, t ->
            repo.save(candidate(text = t, key = "k$i", capturedAt = clock.now - (texts.size - i) * 1_000L), always)
        }
    }

    /** Starts collecting so the WhileSubscribed pipeline runs, then waits for the first loaded state. */
    private suspend fun TestScope.started(vm: TimelineViewModel): TimelineViewModel {
        backgroundScope.launch { vm.state.collect {} }
        vm.state.first { !it.loading }
        return vm
    }

    private suspend fun TimelineViewModel.await(predicate: (TimelineUiState) -> Boolean): TimelineUiState =
        state.first(predicate)

    private fun timelineVm(capture: CaptureState = CaptureState.ACTIVE, repository: com.example.previewvault.data.repo.MessageRepository = repo) =
        TimelineViewModel(repository, MutableStateFlow(capture), clock, ZoneId.of("UTC"), Dispatchers.Unconfined)

    // ---- Timeline ----

    @Test
    fun `timeline exposes newest first and total count`() = runTest {
        seed("one", "two", "three")
        val vm = started(timelineVm())
        val s = vm.await { it.totalCount == 3 }
        assertEquals(listOf("three", "two", "one"), s.items.map { it.body })
        assertEquals(CaptureState.ACTIVE, s.captureState)
    }

    @Test
    fun `search then clear restores the full list (UI-04 logic)`() = runTest {
        seed("apple pie", "banana split", "apple tart")
        val vm = started(timelineVm())
        vm.await { it.totalCount == 3 }

        vm.setQuery("APPLE")
        val matched = vm.await { it.filter.query == "APPLE" }
        assertEquals(2, matched.items.size)
        assertTrue(matched.isFiltering)

        vm.setQuery("zzz")
        val none = vm.await { it.filter.query == "zzz" }
        assertTrue(none.items.isEmpty())
        assertEquals("no-match state needs a non-zero total", 3, none.totalCount)

        vm.setQuery("")
        val all = vm.await { it.filter.query.isEmpty() }
        assertEquals(3, all.items.size)
        assertFalse(all.isFiltering)
    }

    @Test
    fun `label date and sort controls combine and reset`() = runTest {
        repo.save(candidate(text = "recent", sender = "Alex", key = "a", capturedAt = clock.now - 1_000), always)
        repo.save(candidate(text = "old", sender = "Alex", key = "b", capturedAt = clock.now - 40 * day), always)
        repo.save(candidate(text = "other", sender = "Sam", key = "c", capturedAt = clock.now - 2_000), always)
        val vm = started(timelineVm())
        vm.await { it.totalCount == 3 }

        vm.setLabel("Alex")
        assertEquals(listOf("recent", "old"), vm.await { it.filter.label == "Alex" }.items.map { it.body })
        vm.setDatePreset(DatePreset.LAST_30_DAYS)
        assertEquals(listOf("recent"), vm.await { it.datePreset == DatePreset.LAST_30_DAYS }.items.map { it.body })
        vm.resetFilters()
        assertEquals(3, vm.await { it.datePreset == DatePreset.ANY && it.filter.label == null }.items.size)
        vm.toggleSortOrder()
        val oldestFirst = vm.await { !it.filter.newestFirst }
        assertEquals("old", oldestFirst.items.first().body)
        assertEquals(listOf("Alex", "Sam"), oldestFirst.labels)
    }

    @Test
    fun `a new capture appears without reloading`() = runTest {
        val vm = started(timelineVm())
        assertEquals(0, vm.state.value.totalCount)
        repo.save(candidate(text = "arrives later"), always)
        val s = vm.await { it.totalCount == 1 }
        assertEquals(listOf("arrives later"), s.items.map { it.body })
    }

    @Test
    fun `unreadable history is reported and can be cleared with key reset`() = runTest {
        newRepository(store, clock).save(candidate(), always)
        var keysReset = 0
        val broken = newRepository(store, clock, cipher = TestKeys.cipher(TestKeys.otherAes), resetKeys = { keysReset++ })
        val vm = started(timelineVm(repository = broken))
        val s = vm.await { it.unreadableCount == 1 }
        assertTrue(s.items.isEmpty())

        vm.clearUnreadableHistory()
        vm.await { it.unreadableCount == 0 }
        assertEquals(0, store.rows.value.size)
        assertEquals(1, keysReset)
    }

    @Test
    fun `capture state changes flow through to the timeline state`() = runTest {
        val capture = MutableStateFlow(CaptureState.PERMISSION_OFF)
        val vm = started(TimelineViewModel(repo, capture, clock, ZoneId.of("UTC"), Dispatchers.Unconfined))
        vm.await { it.captureState == CaptureState.PERMISSION_OFF }
        capture.value = CaptureState.ACTIVE
        vm.await { it.captureState == CaptureState.ACTIVE }
    }

    // ---- Detail ----

    @Test
    fun `detail finds a saved preview and deletes it (UI-03 logic)`() = runTest {
        val id = (repo.save(candidate(text = "details"), always) as SaveResult.Saved).id
        val vm = DetailViewModel(id, repo)
        backgroundScope.launch { vm.state.collect {} }
        val found = vm.state.first { it is DetailUiState.Found } as DetailUiState.Found
        assertEquals("details", found.preview.body)

        var done = false
        vm.delete { done = true }
        assertTrue(done)
        assertEquals(0, store.rows.value.size)
        vm.state.first { it == DetailUiState.NotFound }
    }

    @Test
    fun `detail for a missing id is NotFound`() = runTest {
        val vm = DetailViewModel(999, repo)
        backgroundScope.launch { vm.state.collect {} }
        vm.state.first { it == DetailUiState.NotFound }
    }

    // ---- Settings ----

    private fun settingsVm(settings: InMemorySettingsStore, granted: Boolean = true) = SettingsViewModel(
        settings, repo, MutableStateFlow(granted), MutableStateFlow(CaptureState.ACTIVE),
    )

    @Test
    fun `UT-18 shortening retention immediately applies cleanup`() = runTest {
        val settings = InMemorySettingsStore(consentedSettings(retention = RetentionPolicy.DAYS_30))
        repo.save(candidate(text = "20 days old", key = "a", capturedAt = clock.now - 20 * day), always)
        repo.save(candidate(text = "2 days old", key = "b", capturedAt = clock.now - 2 * day), always)
        val vm = settingsVm(settings)

        vm.setRetention(RetentionPolicy.DAYS_7)
        assertEquals(RetentionPolicy.DAYS_7, settings.current().retention)
        assertEquals(1, store.rows.value.size)
    }

    @Test
    fun `save switch is only available with consent and os access`() = runTest {
        val noConsent = settingsVm(InMemorySettingsStore(UserSettings()))
        backgroundScope.launch { noConsent.state.collect {} }
        assertFalse(noConsent.state.first { it.accessGranted }.canEnableCapture)

        val noAccess = settingsVm(InMemorySettingsStore(consentedSettings(false)), granted = false)
        backgroundScope.launch { noAccess.state.collect {} }
        assertFalse(noAccess.state.first { it.settings.hasConsent }.canEnableCapture)

        val ok = settingsVm(InMemorySettingsStore(consentedSettings(false)))
        backgroundScope.launch { ok.state.collect {} }
        assertTrue(ok.state.first { it.settings.hasConsent && it.accessGranted }.canEnableCapture)
    }

    @Test
    fun `enabling capture without consent is ignored and pausing works`() = runTest {
        val settings = InMemorySettingsStore(UserSettings())
        val vm = settingsVm(settings)
        vm.setCaptureEnabled(true)
        assertFalse(settings.current().captureEnabled)

        settings.recordConsent(1)
        vm.setCaptureEnabled(true)
        assertTrue(settings.current().captureEnabled)
        vm.setCaptureEnabled(false)
        assertFalse(settings.current().captureEnabled)
    }

    @Test
    fun `withdrawing consent pauses capture but keeps saved history`() = runTest {
        val settings = InMemorySettingsStore(consentedSettings())
        repo.save(candidate(), always)
        settingsVm(settings).withdrawConsent()
        assertFalse(settings.current().hasConsent)
        assertFalse(settings.current().captureEnabled)
        assertEquals(1, store.rows.value.size)
    }

    @Test
    fun `clear all removes every row`() = runTest {
        seed("a", "b", "c")
        settingsVm(InMemorySettingsStore(consentedSettings())).clearAll()
        assertEquals(0, store.rows.value.size)
    }

    @Test
    fun `app lock setting persists`() = runTest {
        val settings = InMemorySettingsStore(consentedSettings())
        settingsVm(settings).setAppLockEnabled(true)
        assertTrue(settings.current().appLockEnabled)
    }

    // ---- Onboarding & setup ----

    @Test
    fun `accepting consent records it but leaves capture off`() = runTest {
        val settings = InMemorySettingsStore(UserSettings())
        var done = false
        OnboardingViewModel(settings, clock).acceptConsent { done = true }
        assertTrue(done)
        val s = settings.current()
        assertTrue(s.hasConsent)
        assertEquals(clock.now, s.consentAtEpochMs)
        assertFalse(s.captureEnabled)
    }

    @Test
    fun `not now completes onboarding without consent`() = runTest {
        val settings = InMemorySettingsStore(UserSettings())
        var done = false
        OnboardingViewModel(settings, clock).skip { done = true }
        assertTrue(done)
        assertTrue(settings.current().onboardingCompleted)
        assertFalse(settings.current().hasConsent)
    }

    @Test
    fun `setup start saving turns capture on only after consent`() = runTest {
        val settings = InMemorySettingsStore(UserSettings())
        val vm = SetupViewModel(settings, MutableStateFlow(true), MutableStateFlow(CaptureState.PAUSED))
        vm.startSaving()
        assertFalse(settings.current().captureEnabled)
        settings.recordConsent(1)
        vm.startSaving()
        assertTrue(settings.current().captureEnabled)
    }

    @Test
    fun `main view model locks and unlocks`() = runTest {
        val vm = MainViewModel(InMemorySettingsStore(UserSettings()))
        assertFalse(vm.unlocked.value)
        vm.onUnlocked()
        assertTrue(vm.unlocked.value)
        vm.lock()
        assertFalse(vm.unlocked.value)
    }
}
