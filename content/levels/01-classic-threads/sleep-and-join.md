## Who waits?

Imagine three thumbnails being fetched from different servers. Each download spends most of its time waiting. We model that delay with **sleep** and use **join** to make sure all three workers finish before we publish the batch. No network request is involved.

**Thread.sleep(300)** pauses the thread executing that line. A sleeping worker is in `TIMED_WAITING`. The scheduler decides when it actually runs again. A sleep inside a synchronized block keeps the monitor locked.

**worker.join()** makes the caller wait for that worker to terminate. The caller can enter `WAITING` while the worker sleeps. If the worker has already finished, the call returns immediately. The worker never waits for the caller to join it.

## One loop or two?

Both versions use fresh platform threads. In the first version, the caller cannot reach the next `start()` until the previous worker finishes.

```java
for (Thread worker : workers) {
    worker.start();
    worker.join();
}
```

Move the joins into a second loop and every worker gets a chance to run before the caller waits.

```java
for (Thread worker : workers) worker.start();
for (Thread worker : workers) worker.join();
```

The first batch takes roughly **300 + 200 + 100 = 600 ms**. The second can approach **300 ms**, the longest wait. The two shorter workers may already be done when the caller reaches their joins. This overlap is possible even on a single CPU core.

## Read the timeline

Both charts start at zero for comparison. The JVM actually runs the batches one after the other. The worker bars measure elapsed time around each sleep call. The caller bars measure each join call, including overhead. A nearly instant join may be too narrow to see. Open **Measured intervals** for exact readings from this run.

## Under the hood

All actions in a worker happen-before another thread successfully returns from joining that worker. This is why the caller can safely read each worker’s own timing entries after an untimed join. A timed `join(100)` may return while the worker is still alive. Check `isAlive()` before treating that return as completion.

## Common mistake

Sleeping for a guessed duration in the caller gives no guarantee that the worker finished. Also, interrupting a caller inside `join()` interrupts its wait. It does not automatically cancel the worker. The experiment explicitly interrupts and joins any remaining workers during cleanup.

## Modern alternative

An executor can manage worker lifetimes. Submit all independent tasks before waiting for their futures. Calling `get()` immediately after each submission can recreate the same serial behavior. Unlike joining a thread, a future can also report a task failure to the caller.

## Takeaway

Start independent work before waiting for its results. Use sleep to model a delay and join to observe completion.
