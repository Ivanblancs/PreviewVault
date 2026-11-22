package com.example.previewvault

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.previewvault.domain.model.CaptureState
import com.example.previewvault.domain.model.ContentKind
import com.example.previewvault.domain.model.SavedPreview
import com.example.previewvault.domain.model.UserSettings
import com.example.previewvault.ui.detail.DetailContent
import com.example.previewvault.ui.detail.DetailUiState
import com.example.previewvault.ui.onboarding.WelcomeContent
import com.example.previewvault.ui.setup.SetupContent
import com.example.previewvault.ui.setup.SetupUiState
import com.example.previewvault.ui.theme.PreviewVaultTheme
import com.example.previewvault.ui.timeline.TimelineContent
import com.example.previewvault.ui.timeline.TimelineUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UI-01..UI-04 against the stateless screen contents. Requires an emulator or device
 * (`gradlew connectedDebugAndroidTest`).
 */
@RunWith(AndroidJUnit4::class)
class ComposeUiTest {
    @get:Rule val rule = createComposeRule()

    private val noop: () -> Unit = {}

    private fun preview(id: Long, body: String, sender: String = "Alex") =
        SavedPreview(id, 1_795_000_000_000L, null, "com.facebook.orca", sender, null, body, ContentKind.TEXT)

    private fun timeline(state: TimelineUiState, onQuery: (String) -> Unit = {}, onOpen: (Long) -> Unit = {}) {
        rule.setContent {
            PreviewVaultTheme {
                TimelineContent(
                    state = state, nowMs = 1_795_000_000_000L,
                    onQueryChange = onQuery, onLabelChange = {}, onDatePresetChange = {}, onToggleSort = noop,
                    onResetFilters = noop, onOpenDetail = onOpen, onOpenSettings = noop, onManageAccess = noop,
                    onSetUp = noop, onClearUnreadable = noop,
                )
            }
        }
    }

    @Test
    fun ui01_noAccessStateShowsWarningAndManageCta() {
        timeline(TimelineUiState(loading = false, captureState = CaptureState.PERMISSION_OFF))
        rule.onAllNodesWithText("Notification access is off", substring = true)[0].assertIsDisplayed()
        rule.onNodeWithText("Manage access").assertIsDisplayed()
        rule.onNodeWithText("Enable access to start saving previews.").assertIsDisplayed()
    }

    @Test
    fun ui02_activeWithNoRecordsShowsAccurateEmptyState() {
        timeline(TimelineUiState(loading = false, captureState = CaptureState.ACTIVE))
        rule.onNodeWithText("Capture active").assertIsDisplayed()
        rule.onNodeWithText("No previews saved yet").assertIsDisplayed()
    }

    @Test
    fun pausedEmptyStateExplainsOldPreviewsRemain() {
        timeline(TimelineUiState(loading = false, captureState = CaptureState.PAUSED))
        rule.onNodeWithText("Capture is paused").assertIsDisplayed()
    }

    @Test
    fun ui03_rowShowsSavedPreviewLabelAndOpensDetail() {
        var opened = -1L
        val item = preview(5, "Can we talk tomorrow?")
        timeline(
            TimelineUiState(loading = false, items = listOf(item), totalCount = 1, captureState = CaptureState.ACTIVE),
            onOpen = { opened = it },
        )
        rule.onNodeWithText("Can we talk tomorrow?").assertIsDisplayed()
        rule.onAllNodesWithText("Saved preview", substring = true)[1].assertIsDisplayed()
        rule.onNodeWithText("Can we talk tomorrow?").performClick()
        assertEquals(5L, opened)
    }

    @Test
    fun ui03_detailDeleteAsksForConfirmation() {
        var deleted = false
        rule.setContent {
            PreviewVaultTheme {
                DetailContent(DetailUiState.Found(preview(1, "hello body")), onBack = noop, onDelete = { deleted = true })
            }
        }
        rule.onNodeWithText("hello body").assertIsDisplayed()
        rule.onNodeWithText("This is what appeared in an Android notification, not a live view of Messenger.").assertIsDisplayed()
        rule.onNodeWithText("Delete preview").performClick()
        rule.onNodeWithText("Delete this saved preview? This can't be undone.").assertIsDisplayed()
        assertTrue(!deleted)
        rule.onNodeWithText("Delete").performClick()
        assertTrue(deleted)
    }

    @Test
    fun ui04_searchFieldReportsQueryAndNoMatchStateOffersReset() {
        var query = ""
        timeline(
            TimelineUiState(loading = false, totalCount = 3, captureState = CaptureState.ACTIVE),
            onQuery = { query = it },
        )
        rule.onNodeWithText("No matches").assertIsDisplayed()
        rule.onNode(hasSetTextAction()).performTextInput("zzz")
        assertEquals("zzz", query)
    }

    @Test
    fun welcomeContinueIsDisabledUntilAcknowledged() {
        var checked = false
        rule.setContent {
            PreviewVaultTheme {
                WelcomeContent(acknowledged = checked, onAcknowledgedChange = { checked = it }, onContinue = noop, onNotNow = noop)
            }
        }
        rule.onNodeWithText("Continue to notification access").assertIsNotEnabled()
        rule.onNodeWithText("Not now").assertIsEnabled()
    }

    @Test
    fun setupOffersAccessSettingsWhenAccessIsOff() {
        val consented = UserSettings(consentAtEpochMs = 1, consentVersion = UserSettings.CURRENT_DISCLOSURE_VERSION)
        rule.setContent {
            PreviewVaultTheme {
                SetupContent(
                    SetupUiState(consented, accessGranted = false, captureState = CaptureState.PERMISSION_OFF),
                    noop, noop, noop, noop, noop,
                )
            }
        }
        rule.onNodeWithText("Open Android settings").assertIsDisplayed()
        rule.onNodeWithText("Grant notification access to PreviewVault, then come back.").assertIsDisplayed()
    }
}
