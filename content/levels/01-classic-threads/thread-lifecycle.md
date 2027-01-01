## Read a thread snapshot

Imagine a request that has stopped making progress. Is it competing for a lock, waiting for another task, or ready to use a CPU? Java exposes six values through `Thread.getState()`. Sample the same thread at different moments and use the stack trace to explain what you see.

## Before and after start

**NEW** means the Java object exists and nobody has started the thread. **RUNNABLE** covers both executing Java code and being ready to run while waiting for CPU time. In this lab the worker records its own state inside its task.

## Three reasons to stop making progress

**BLOCKED** means the worker needs a Java monitor. Here the observer holds `synchronized (monitor)` when it starts the worker. The worker cannot enter the same synchronized block until the observer leaves.

**WAITING** has no time limit on the wait itself. Think of a latch as a gate. With the count at one, `resume.await()` parks the worker. The observer calls `resume.countDown()` to open the gate. Interruption can also end the wait.

**TIMED_WAITING** has a deadline. We use `finish.await(10, TimeUnit.SECONDS)`. The observer opens the second gate as soon as it captures the state, so a ten-second limit rarely means a ten-second delay. Sleep and timed joins are other examples.

## After the task returns

**TERMINATED** means the thread has finished, whether normally or because an exception escaped. The observer checks that the worker has stopped after a bounded join. To execute the task again, create another thread.

## Under the hood

This experiment takes six selected snapshots. Between BLOCKED and WAITING the worker must execute code again. It can revisit RUNNABLE many times, and another program might skip all three waiting states. The replay spaces snapshots evenly to make them readable. Its duration tells you nothing about actual scheduling.

## Common mistake

A thread waiting for a `ReentrantLock` can appear as WAITING because the implementation parks it. BLOCKED specifically describes monitor acquisition. Another trap is assuming `isAlive()` distinguishes every state. Both NEW and TERMINATED return false.

## Modern alternative

Inspect a real service with a thread dump. Match the thread name and ID, read its top stack frames and look for a monitor owner or a parked wait. Compare several samples before diagnosing a hang. Use latches, futures or other coordination primitives for application logic. Polling state is a diagnostic technique in this controlled lab.

## Takeaway

Ask what would allow the worker to proceed. Releasing a monitor, opening a gate and reaching a deadline are different events, even when all three waits look like inactivity from outside.
