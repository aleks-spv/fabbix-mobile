package com.fabbixmb.app

import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.fabbixmb.app.data.worker.SyncWorker
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Uses the real application: in 1.0 WorkManager could not create the worker, so alerts never came. */
@RunWith(RobolectricTestRunner::class)
class SyncWorkerTest {
    @Test
    fun `worker is created by the app's factory and runs`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<MyApplication>()
        val worker = TestListenableWorkerBuilder<SyncWorker>(app).setWorkerFactory(app.workerFactory).build()
        assertEquals(ListenableWorker.Result.success(), worker.doWork())
    }
}
