package com.example.smartcard

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.NavHostFragment
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.smartcard.ui.common.WorkflowActionSheet
import com.example.smartcard.ui.common.WorkflowSamples
import com.example.smartcard.ui.requests.RequestPickerBottomSheet
import com.google.android.material.checkbox.MaterialCheckBox
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkflowLayoutsTest {
    @Test
    fun comparisonAcknowledgementIsScopedAndRevocationDoesNotSpendQuotaOrRestorePin() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            step(scenario) {
                it.acknowledgeComparison(request("request_one"), true)
                it.navigate("sign", request("request_one"))
            }
            step(scenario) { assertEquals(R.id.signFragment, destination(it)) }
            step(scenario) { it.navigate("sign", request("request_two")) }
            step(scenario) { assertEquals(R.id.comparisonFragment, destination(it)) }
            step(scenario) { it.navigate("sign", request("request_one").apply { putString("comparison_version", "new-version") }) }
            step(scenario) { assertEquals(R.id.comparisonFragment, destination(it)) }
            step(scenario) { it.navigate("sign", request("request_two").apply { putString("decision", "revoke") }) }
            step(scenario) {
                assertEquals(R.id.signFragment, destination(it))
                assertEquals(it.getString(R.string.flow_revoke_cost), it.findViewById<TextView>(R.id.sign_cost).text.toString())
                assertFalse(it.findViewById<View>(R.id.sign_pin).isEnabled)
                assertFalse(it.findViewById<View>(R.id.sign_connect).isEnabled)
            }
            LayoutCapture.capture(scenario, "sign-revoke")
            step(scenario) { it.navigate("sign", request("request_two").apply {
                putString("decision", "revoke"); putBoolean("card_connected", true)
            }) }
            step(scenario) {
                assertTrue(it.findViewById<View>(R.id.sign_pin).isEnabled)
                it.findViewById<TextView>(R.id.sign_revoke_reason).text = "Thu hồi phần duyệt"
                it.findViewById<TextView>(R.id.sign_pin).text = "123456"
            }
            scenario.recreate()
            step(scenario) {
                assertTrue(it.findViewById<TextView>(R.id.sign_pin).text.isEmpty())
                assertEquals("Thu hồi phần duyệt", it.findViewById<TextView>(R.id.sign_revoke_reason).text.toString())
            }
        }
    }

    @Test
    fun webWorkEntryValidatesCodeAndOpensTheRightDeployment() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            step(scenario) { it.navigate("more") }
            click(scenario, R.id.more_work_entry)
            step(scenario) {
                sheet(it).findViewById<View>(R.id.work_open).performClick()
                assertEquals(View.VISIBLE, sheet(it).findViewById<View>(R.id.work_error).visibility)
                sheet(it).findViewById<TextView>(R.id.work_code).text = "DP-2026-037"
                sheet(it).findViewById<View>(R.id.work_run).performClick()
            }
            LayoutCapture.capture(scenario, "work-entry")
            scenario.recreate()
            step(scenario) { sheet(it).findViewById<View>(R.id.work_open).performClick() }
            step(scenario) {
                assertEquals(R.id.deploymentDetailFragment, destination(it))
                assertEquals("DP-2026-037", it.findViewById<TextView>(R.id.job_id).text.toString())
                assertEquals(View.VISIBLE, it.findViewById<View>(R.id.job_reconcile).visibility)
                assertEquals(View.GONE, it.findViewById<View>(R.id.job_run).visibility)
            }
        }
    }

    @Test
    fun deploymentStatesAndRunnerSelectionKeepActionsConsistent() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            for ((key, job) in WorkflowSamples.jobs) {
                step(scenario) { it.navigate("deployment_detail", Bundle().apply { putString("deployment_id", key) }) }
                step(scenario) {
                    assertEquals(job.code, it.findViewById<TextView>(R.id.job_id).text.toString())
                    assertEquals(job.state == WorkflowSamples.JobState.PREPARED, it.findViewById<View>(R.id.job_run).visibility == View.VISIBLE)
                    assertEquals(job.state == WorkflowSamples.JobState.SUCCEEDED, it.findViewById<View>(R.id.job_rollback).visibility == View.VISIBLE)
                }
                LayoutCapture.capture(scenario, key)
            }
            step(scenario) { it.navigate("deployment_detail", Bundle().apply { putString("deployment_id", "job_success") }) }
            click(scenario, R.id.job_rollback)
            step(scenario) {
                assertEquals(it.getString(R.string.flow_rollback_option), it.findViewById<TextView>(R.id.rollback_target).text.toString())
            }
            step(scenario) { it.navigate("prepare", request("request_three")) }
            click(scenario, R.id.prepare_runner)
            step(scenario) {
                val picker = current(it).childFragmentManager.findFragmentByTag(RequestPickerBottomSheet.TAG)!!.requireView()
                picker.findViewById<RecyclerView>(R.id.picker_list).findViewWithTag<View>("runner_local").performClick()
            }
            step(scenario) {
                current(it).childFragmentManager.findFragmentByTag(RequestPickerBottomSheet.TAG)!!.requireView().findViewById<View>(R.id.picker_apply).performClick()
            }
            step(scenario) { it.findViewById<MaterialCheckBox>(R.id.prepare_ack).isChecked = true }
            scenario.recreate()
            step(scenario) {
                assertEquals(it.getString(R.string.flow_runner_local), it.findViewById<TextView>(R.id.prepare_runner).text.toString())
                assertTrue(it.findViewById<MaterialCheckBox>(R.id.prepare_ack).isChecked)
                it.findViewById<View>(R.id.prepare_run).performClick()
                assertEquals(View.VISIBLE, it.findViewById<View>(R.id.workflow_status).visibility)
            }
        }
    }

    @Test
    fun cardManagementAndGrantReviewDoNotExposeOwnerMutations() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            step(scenario) { it.navigate("admin_cards") }
            RecyclerViewTestSupport.clickItem(scenario, "registry_old")
            step(scenario) {
                assertEquals(R.id.cardDetailFragment, destination(it))
                assertEquals(View.GONE, it.findViewById<View>(R.id.registry_revoke).visibility)
                assertEquals(View.VISIBLE, it.findViewById<View>(R.id.registry_sync_revoke).visibility)
                assertNull(it.findViewById<View>(R.id.profile_save))
            }
            step(scenario) { it.navigate("quota_grants") }
            RecyclerViewTestSupport.clickItem(scenario, "grant_pending")
            step(scenario) {
                assertEquals(View.GONE, it.findViewById<View>(R.id.claim_connect).visibility)
                assertEquals(View.VISIBLE, it.findViewById<View>(R.id.claim_cancel_grant).visibility)
            }
            step(scenario) { it.navigate("quota_claim", Bundle().apply { putString("grant_id", "grant_accepted"); putBoolean("admin_mode", true) }) }
            step(scenario) {
                assertEquals(View.GONE, it.findViewById<View>(R.id.claim_cancel_grant).visibility)
                assertEquals(it.getString(R.string.flow_grant_accepted), it.findViewById<TextView>(R.id.claim_operation_state).text.toString())
            }
            step(scenario) { it.navigate("members") }
            RecyclerViewTestSupport.clickItem(scenario, "member_nam")
            step(scenario) {
                assertEquals(it.getString(R.string.member_nam_title), sheet(it).findViewById<TextView>(R.id.member_user).text.toString())
                assertEquals(View.VISIBLE, sheet(it).findViewById<View>(R.id.member_remove).visibility)
            }
        }
    }

    @Test
    fun frozenAndUnavailableContentStatesHaveDedicatedLayouts() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            step(scenario) { it.navigate("request_detail", request("request_one").apply { putBoolean("frozen", true) }) }
            step(scenario) {
                assertEquals(View.VISIBLE, it.findViewById<View>(R.id.project_freeze).visibility)
                assertFalse(it.findViewById<View>(R.id.detail_sign).isEnabled)
            }
            LayoutCapture.capture(scenario, "project-frozen")
            for (state in listOf("empty", "loading", "error", "forbidden")) {
                step(scenario) { it.navigate("requests", Bundle().apply { putString("ui_state", state) }) }
                step(scenario) {
                    assertNotNull(it.findViewById<View>(R.id.content_state_title))
                    assertEquals(state == "loading", it.findViewById<View>(R.id.content_state_loading).visibility == View.VISIBLE)
                    assertEquals(state == "error", it.findViewById<View>(R.id.content_state_retry).visibility == View.VISIBLE)
                }
                LayoutCapture.capture(scenario, "content-$state")
            }
        }
    }

    @Test
    fun connectionConfigurationReturnsLocallyWithoutClaimingBackendSuccess() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            step(scenario) { it.navigate("connection") }
            click(scenario, R.id.connection_edit)
            step(scenario) {
                sheet(it).findViewById<TextView>(R.id.settings_backend).text = "invalid"
                sheet(it).findViewById<View>(R.id.settings_save).performClick()
                assertEquals(View.VISIBLE, sheet(it).findViewById<View>(R.id.workflow_status).visibility)
                sheet(it).findViewById<TextView>(R.id.settings_backend).text = "http://localhost:8000"
                sheet(it).findViewById<TextView>(R.id.settings_bridge).text = "http://localhost:8765"
                sheet(it).findViewById<View>(R.id.settings_save).performClick()
            }
            scenario.recreate()
            step(scenario) {
                assertEquals("http://localhost:8000", it.findViewById<TextView>(R.id.connection_backend_label).text.toString())
                assertEquals(it.getString(R.string.connection_backend_status), it.findViewById<TextView>(R.id.connection_backend_status).text.toString())
            }
        }
    }

    private fun request(id: String) = Bundle().apply { putString("request_id", id) }
    private fun current(activity: MainActivity) = (activity.supportFragmentManager.findFragmentById(R.id.fragment_container) as NavHostFragment).childFragmentManager.primaryNavigationFragment!!
    private fun destination(activity: MainActivity) = (activity.supportFragmentManager.findFragmentById(R.id.fragment_container) as NavHostFragment).navController.currentDestination!!.id
    private fun sheet(activity: MainActivity) = current(activity).childFragmentManager.findFragmentByTag(WorkflowActionSheet.TAG)!!.requireView()
    private fun step(scenario: ActivityScenario<MainActivity>, block: (MainActivity) -> Unit) {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        scenario.onActivity(block)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }
    private fun click(scenario: ActivityScenario<MainActivity>, id: Int) = step(scenario) { it.findViewById<View>(id).performClick() }
}
