package com.github.kr328.clash.presentation.screens

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.github.kr328.clash.presentation.FeatureViewModel
import com.github.kr328.clash.presentation.HomeState
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.service.settings.UiPreferences
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DashboardRegressionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun batchUpdateShowsOneSpinnerAndKeepsRowsInPlace() {
        val model = FeatureViewModel(ApplicationProvider.getApplicationContext<Application>(), SavedStateHandle())
        val first = Profile(UUID.randomUUID(), "First", Profile.Type.Url, "", false,
            0, 0, 0, 100, 0, 0, true, false)
        val second = first.copy(uuid = UUID.randomUUID(), name = "Second")
        model.profiles.value = listOf(first, second)
        model.busy.value = true
        model.updatingProfileId.value = first.uuid
        compose.setContent {
            MaterialTheme { ProfilesScreen({}, {}, UiPreferences(), "", {}, model) }
        }
        val progress = SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate
        )
        compose.onAllNodes(progress).assertCountEquals(1)
        val before = compose.onNodeWithText("Second").fetchSemanticsNode().boundsInRoot.top
        compose.runOnIdle { model.updatingProfileId.value = second.uuid }
        compose.onAllNodes(progress).assertCountEquals(1)
        assertEquals(before, compose.onNodeWithText("Second").fetchSemanticsNode().boundsInRoot.top, 1f)
        compose.runOnIdle {
            model.updatingProfileId.value = null
            model.busy.value = false
        }
        compose.onAllNodes(progress).assertCountEquals(0)
    }

    @Test fun connectionAnimationFillsCardAndReversesWithoutStartingVpn() {
        val connected = mutableStateOf(false)
        compose.setContent {
            MaterialTheme {
                HomeScreen(HomeState(connected = connected.value, loading = false),
                    UiPreferences(), null, {}, {}, {}, {}, {}, {})
            }
        }
        val power = compose.onNode(hasContentDescription("Connect") or hasContentDescription("连接"))
        val bounds = power.fetchSemanticsNode().boundsInRoot
        fun sample() = compose.onRoot().captureToImage().toPixelMap()[
            bounds.center.x.toInt(), (bounds.bottom + bounds.height * 0.15f).toInt()
        ]
        val initial = sample()
        compose.runOnIdle { connected.value = true }
        compose.waitForIdle()
        org.junit.Assert.assertNotEquals(initial, sample())
        compose.runOnIdle { connected.value = false }
        compose.waitForIdle()
        assertEquals(initial, sample())
    }
}
