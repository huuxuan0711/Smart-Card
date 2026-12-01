package com.example.smartcard

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.navigation.fragment.NavHostFragment
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.smartcard.ui.requests.RequestPickerBottomSheet
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RequestLayoutsTest {
    @Test
    fun selectionsReturnToFormAndEnvironmentChangeClearsDependentFields() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            step(scenario) { it.navigate("request_form") }
            choose(scenario, R.id.form_artifact, "apk240")
            choose(scenario, R.id.form_environment, "production")
            choose(scenario, R.id.form_device, "pixel7")
            click(scenario, R.id.form_approvers)
            step(scenario) {
                assertFalse(row(it, "linh").isEnabled)
                assertFalse(sheet(it).findViewById<MaterialButton>(R.id.picker_apply).isEnabled)
                row(it, "nam").performClick()
            }
            step(scenario) {
                assertFalse(sheet(it).findViewById<MaterialButton>(R.id.picker_apply).isEnabled)
                row(it, "mai").performClick()
            }
            step(scenario) { sheet(it).findViewById<View>(R.id.picker_apply).performClick() }
            step(scenario) {
                it.findViewById<TextInputEditText>(R.id.form_reason).setText("Kiểm tra bản phát hành")
                assertEquals(it.getString(R.string.form_approvers_count, 2, 2),
                    it.findViewById<TextView>(R.id.form_approvers_sub).text.toString())
            }
            scenario.recreate()
            step(scenario) {
                assertEquals(it.getString(R.string.device_pixel7), it.findViewById<TextView>(R.id.form_device).text.toString())
                assertEquals("Kiểm tra bản phát hành", it.findViewById<TextView>(R.id.form_reason).text.toString())
                assertTrue(it.findViewById<TextView>(R.id.form_approver_names).text.contains("Mai"))
            }
            choose(scenario, R.id.form_environment, "staging")
            step(scenario) {
                assertTrue(it.findViewById<TextView>(R.id.form_device).text.isEmpty())
                assertEquals(View.GONE, it.findViewById<View>(R.id.form_approver_names).visibility)
                assertEquals(it.getString(R.string.form_policy_count, 1), it.findViewById<TextView>(R.id.form_policy).text.toString())
            }
            click(scenario, R.id.form_device)
            step(scenario) {
                val list = sheet(it).findViewById<RecyclerView>(R.id.picker_list)
                assertEquals(1, list.adapter!!.itemCount)
                assertEquals("test_emulator", list.findViewHolderForAdapterPosition(0)!!.itemView.tag)
            }
        }
    }

    @Test
    fun pickerSurvivesRecreationAndCancelDoesNotApplyStagedSelection() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            step(scenario) { it.navigate("request_form") }
            choose(scenario, R.id.form_environment, "production")
            click(scenario, R.id.form_approvers)
            step(scenario) { row(it, "nam").performClick() }
            scenario.recreate()
            step(scenario) {
                assertTrue(row(it, "nam").isSelected)
                assertFalse(sheet(it).findViewById<MaterialButton>(R.id.picker_apply).isEnabled)
                sheet(it).findViewById<TextInputEditText>(R.id.picker_search).setText("khong co ket qua")
            }
            step(scenario) {
                assertEquals(View.VISIBLE, sheet(it).findViewById<View>(R.id.picker_empty).visibility)
                assertFalse(sheet(it).findViewById<MaterialButton>(R.id.picker_apply).isEnabled)
                sheet(it).findViewById<View>(R.id.picker_cancel).performClick()
            }
            step(scenario) {
                assertEquals(it.getString(R.string.form_select_approvers),
                    it.findViewById<TextView>(R.id.form_approvers_sub).text.toString())
            }
            click(scenario, R.id.form_approvers)
            step(scenario) {
                assertFalse(row(it, "nam").isSelected)
                sheet(it).findViewById<TextInputEditText>(R.id.picker_search).setText("ngoc mai")
            }
            step(scenario) {
                assertEquals(1, sheet(it).findViewById<RecyclerView>(R.id.picker_list).adapter!!.itemCount)
            }
        }
    }

    @Test
    fun draftFormAndDetailActionsFollowTheSelectedRequest() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            step(scenario) { it.navigate("request_detail", args("request_two")) }
            step(scenario) {
                assertEquals(View.GONE, it.findViewById<View>(R.id.detail_sign).visibility)
                assertEquals(View.VISIBLE, it.findViewById<View>(R.id.detail_revoke).visibility)
                assertEquals(View.GONE, it.findViewById<View>(R.id.detail_edit).visibility)
            }
            step(scenario) { it.navigate("request_detail", args("request_three")) }
            step(scenario) {
                assertEquals(View.VISIBLE, it.findViewById<View>(R.id.detail_prepare).visibility)
                assertEquals(View.GONE, it.findViewById<View>(R.id.detail_revoke).visibility)
            }
            step(scenario) { it.navigate("request_detail", args("request_draft")) }
            step(scenario) {
                assertEquals(View.VISIBLE, it.findViewById<View>(R.id.detail_edit).visibility)
                assertEquals(View.GONE, it.findViewById<View>(R.id.detail_reject).visibility)
            }
            click(scenario, R.id.detail_edit)
            step(scenario) {
                assertEquals(it.getString(R.string.form_edit_title), it.findViewById<TextView>(R.id.page_title).text.toString())
                assertEquals(it.getString(R.string.environment_production), it.findViewById<TextView>(R.id.form_environment).text.toString())
                assertFalse(it.findViewById<TextView>(R.id.form_reason).text.isEmpty())
            }
            click(scenario, R.id.back_button)
            step(scenario) { it.navigate("request_form") }
            step(scenario) {
                assertEquals(it.getString(R.string.title_request_form), it.findViewById<TextView>(R.id.page_title).text.toString())
                assertTrue(it.findViewById<TextView>(R.id.form_environment).text.isEmpty())
            }
        }
    }

    private fun args(id: String) = Bundle().apply { putString("request_id", id) }
    private fun sheet(activity: MainActivity): View {
        val host = activity.supportFragmentManager.findFragmentById(R.id.fragment_container) as NavHostFragment
        val fragment = host.childFragmentManager.primaryNavigationFragment!!
        return fragment.childFragmentManager.findFragmentByTag(RequestPickerBottomSheet.TAG)!!.requireView()
    }
    private fun row(activity: MainActivity, key: String): View =
        sheet(activity).findViewById<RecyclerView>(R.id.picker_list).findViewWithTag(key)
    private fun step(scenario: ActivityScenario<MainActivity>, action: (MainActivity) -> Unit) {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        scenario.onActivity(action)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }
    private fun click(scenario: ActivityScenario<MainActivity>, id: Int) =
        step(scenario) { it.findViewById<View>(id).performClick() }
    private fun choose(scenario: ActivityScenario<MainActivity>, field: Int, key: String) {
        click(scenario, field)
        step(scenario) { row(it, key).performClick() }
        step(scenario) { sheet(it).findViewById<View>(R.id.picker_apply).performClick() }
    }
}
