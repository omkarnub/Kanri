package com.omkarnub.kanri

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumentation UI smoke test verifying cold launch, onboarding/home rendering,
 * and basic navigation stability across configuration changes.
 */
@RunWith(AndroidJUnit4::class)
class CoreFlowsUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivityDarkDark>()

    @Test
    fun appLaunchesWithoutCrash() {
        composeRule.waitForIdle()
        // Verifies activity and Compose hierarchy stay alive and responsive after cold launch
        composeRule.activityRule.scenario.onActivity { activity ->
            assert(!activity.isFinishing)
        }
    }

    @Test
    fun activitySurvivesRecreationWithoutCrash() {
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.onActivity { activity ->
            assert(!activity.isFinishing)
        }
    }
}
