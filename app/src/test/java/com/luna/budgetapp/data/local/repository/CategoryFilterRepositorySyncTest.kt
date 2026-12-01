package com.luna.budgetapp.data.local.repository

import com.google.android.gms.tasks.Task
import com.google.common.truth.Truth.assertThat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.WriteBatch
import com.luna.budgetapp.data.datastore.SettingsDataStore
import com.luna.budgetapp.data.local.dao.CategoryFilterDao
import com.luna.budgetapp.data.local.entity.CategoryFilterEntity
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.CategoryFilter
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryFilterRepositorySyncTest {

    private val category = Category.entries.first()

    // Offline: the commit task never completes (no server acknowledgement).
    private val pendingCommit = mockk<Task<Void>>(relaxed = true) {
        every { isComplete } returns false
    }
    private val batch = mockk<WriteBatch>(relaxed = true) {
        every { commit() } returns pendingCommit
    }
    private val firestore = mockk<FirebaseFirestore>(relaxed = true) {
        every { batch() } returns this@CategoryFilterRepositorySyncTest.batch
    }
    private val auth = mockk<FirebaseAuth> {
        every { currentUser } returns mockk { every { uid } returns "user" }
    }
    private val dao = mockk<CategoryFilterDao>(relaxed = true) {
        coEvery { getAllFiltersOnce() } returns listOf(
            CategoryFilterEntity("Custom", category, true)
        )
    }

    private val repository = CategoryFilterRepositoryImpl(
        dao, firestore, auth, mockk<SettingsDataStore>()
    )

    @Test
    fun `saveProfile returns while the Firestore commit is still pending`() = runTest {
        val job = launch {
            repository.saveProfile(listOf(CategoryFilter("Custom", category, true)))
        }
        runCurrent()
        val completed = job.isCompleted
        job.cancel()

        assertThat(completed).isTrue()
        coVerify { dao.upsertAll(any()) }
        verify { batch.commit() }
    }

    @Test
    fun `deleteProfile returns while the Firestore commit is still pending`() = runTest {
        val job = launch { repository.deleteProfile("Custom") }
        runCurrent()
        val completed = job.isCompleted
        job.cancel()

        assertThat(completed).isTrue()
        coVerify { dao.deleteProfile("Custom") }
        verify { batch.commit() }
    }
}
