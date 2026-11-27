package com.example.smartcard

import android.view.View
import androidx.navigation.fragment.NavHostFragment
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.example.smartcard.ui.common.PreviewListAdapter
import org.junit.Assert.assertTrue

/** Waits for layout/diffs and scrolls to data items, rather than depending on attached child IDs. */
internal object RecyclerViewTestSupport {
    fun recycler(activity: MainActivity): RecyclerView? {
        val host = activity.supportFragmentManager.findFragmentById(R.id.fragment_container) as NavHostFragment
        return host.childFragmentManager.primaryNavigationFragment?.view as? RecyclerView
    }

    fun await(scenario: ActivityScenario<MainActivity>, condition: (MainActivity) -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        do {
            var ready = false
            scenario.onActivity { ready = condition(it) }
            if (ready) return
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            Thread.sleep(30)
        } while (System.currentTimeMillis() < deadline)
        assertTrue("RecyclerView did not reach the expected state", false)
    }

    fun reveal(scenario: ActivityScenario<MainActivity>, id: Int) {
        var found = false
        var count = 0
        scenario.onActivity {
            found = it.findViewById<View>(id) != null
            count = recycler(it)?.adapter?.itemCount ?: 0
        }
        if (found) return
        for (position in 0 until count) {
            scenario.onActivity { recycler(it)?.scrollToPosition(position) }
            await(scenario) { recycler(it)?.findViewHolderForAdapterPosition(position) != null }
            scenario.onActivity { found = it.findViewById<View>(id) != null }
            if (found) return
        }
    }

    fun clickItem(scenario: ActivityScenario<MainActivity>, key: String) {
        var position = -1
        await(scenario) { activity ->
            val concat = recycler(activity)?.adapter as? ConcatAdapter ?: return@await false
            var offset = 0
            for (adapter in concat.adapters) {
                val index = (adapter as? PreviewListAdapter)?.currentList?.indexOfFirst { it.key == key } ?: -1
                if (index >= 0) {
                    position = offset + index
                    return@await true
                }
                offset += adapter.itemCount
            }
            false
        }
        scenario.onActivity { recycler(it)?.scrollToPosition(position) }
        await(scenario) { recycler(it)?.findViewHolderForAdapterPosition(position)?.itemView?.tag == key }
        scenario.onActivity {
            checkNotNull(recycler(it)?.findViewHolderForAdapterPosition(position)).itemView.performClick()
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }
}
