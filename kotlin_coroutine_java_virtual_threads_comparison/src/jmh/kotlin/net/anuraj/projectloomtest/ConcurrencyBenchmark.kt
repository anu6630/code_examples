package net.anuraj.projectloomtest

import kotlinx.coroutines.*
import org.openjdk.jmh.annotations.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
open class ConcurrencyBenchmark {

    @Param("1000", "50000") // Added scaling tests
    private var taskCount = 0

    private val sleepTime = 10L // 10ms simulated IO

    private lateinit var platformExecutor: ExecutorService
    private lateinit var loomExecutor: ExecutorService
    private lateinit var loomDispatcher: CoroutineDispatcher
    private lateinit var customIoDispatcher: CoroutineDispatcher

    @Setup
    fun setup() {
        // Platform threads capped to 1000 to show the reality of OS thread limits
        // Attempting to create 50,000 OS threads would likely crash your machine.
        platformExecutor = Executors.newFixedThreadPool(1000)
        
        loomExecutor = Executors.newVirtualThreadPerTaskExecutor()
        loomDispatcher = loomExecutor.asCoroutineDispatcher()
        
        // Ensure native coroutines can scale by removing the default 64-thread cap
        customIoDispatcher = Dispatchers.IO.limitedParallelism(1000)
    }

    @TearDown
    fun tearDown() {
        platformExecutor.shutdown()
        loomExecutor.shutdown()
        (loomDispatcher as? CloseableCoroutineDispatcher)?.close()
    }

    // --- TEST 1: Platform Threads (Baseline) ---
    @Benchmark
    fun javaPlatformThreads() {
        val futures = (1..taskCount).map {
            platformExecutor.submit { 
                Thread.sleep(sleepTime) // Blocks OS thread
            }
        }
        futures.forEach { it.get() }
    }

    // --- TEST 2: Java Virtual Threads (Loom) ---
    @Benchmark
    fun javaVirtualThreads() {
        val futures = (1..taskCount).map {
            loomExecutor.submit { 
                Thread.sleep(sleepTime) // Unmounts Virtual Thread
            }
        }
        futures.forEach { it.get() }
    }

    // --- TEST 3: Kotlin Coroutines (Native) ---
    @Benchmark
    fun kotlinCoroutinesNative() = runBlocking {
        repeat(taskCount) {
            launch(customIoDispatcher) {
                delay(sleepTime) // Suspends Coroutine
            }
        }
    }

    // --- TEST 4: Kotlin Coroutines on Virtual Threads (Hybrid) ---
    @Benchmark
    fun coroutinesOnLoom() = runBlocking {
        repeat(taskCount) {
            launch(loomDispatcher) {
                Thread.sleep(sleepTime) // Loom intercepts block to yield
            }
        }
    }
}