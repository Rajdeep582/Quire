package com.rajdeepbiswas.quire.feature.notes

import android.os.Looper
import androidx.lifecycle.ViewModelStore
import com.rajdeepbiswas.quire.core.model.NoteBlock
import com.rajdeepbiswas.quire.core.testing.TestRepos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class NoteEditorViewModelTest {
    private lateinit var repos: TestRepos
    private lateinit var appScope: CoroutineScope

    @Before
    fun setUp() {
        repos = TestRepos()
        appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }

    @After
    fun tearDown() {
        appScope.cancel()
        repos.close()
    }

    private fun pumpMain(ms: Long = 20) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }

    private fun settle(cond: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!cond()) {
            if (System.currentTimeMillis() > deadline) throw AssertionError("Timed out waiting for state")
            pumpMain(25)
            Thread.sleep(10)
        }
    }

    @Test
    fun `NoteEditorViewModel loads and debounces title and block edits`() = runBlocking {
        val id = repos.notes.create("Draft", listOf(NoteBlock("b1", NoteBlock.Type.Paragraph, "hello")))
        val vm = NoteEditorViewModel(id, repos.notes, repos.search, appScope)
        settle { !vm.state.value.loading }

        vm.setTitle("Final")
        vm.setBlocks(listOf(NoteBlock("b1", NoteBlock.Type.Paragraph, "updated text")))
        pumpMain(800)
        settle { vm.state.value.saved }

        val saved = repos.notes.observe(id).first()!!
        assertEquals("Final", saved.title)
        assertEquals("updated text", saved.blocks.single().text)
    }

    @Test
    fun `NoteEditorViewModel delete followed by immediate Back does not keep or resurrect note via onCleared`() = runBlocking {
        val id = repos.notes.create("Scratch", listOf(NoteBlock("b1", NoteBlock.Type.Paragraph, "text")))
        val store = ViewModelStore()
        val vm = NoteEditorViewModel(id, repos.notes, repos.search, appScope)
        store.put("ne", vm)
        settle { !vm.state.value.loading }

        vm.setTitle("Modified before delete")
        vm.delete()
        store.clear()

        pumpMain(100)
        Thread.sleep(250)
        pumpMain(100)
        assertNull("Deleted note must remain deleted even when onCleared runs immediately after delete", repos.notes.observe(id).first())
    }
}
