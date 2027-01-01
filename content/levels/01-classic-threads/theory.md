A file uploader needs a background worker. Who starts it, which information can it share, and what happens when the user cancels? Build the answers from Java's original thread and monitor primitives before handing those responsibilities to an executor.

## From a task to a platform thread

Java 1.0 exposed Thread, Runnable and intrinsic monitors. A Runnable describes work and can be reused. A Thread represents one execution lifetime. Java 5 introduced the executor framework, separating submission from scheduling. Java 21 made virtual threads a standard option for workloads with many blocking tasks. The experiments here use platform threads.

A platform thread typically maps to an OS thread. The JVM creates the execution context and the OS schedules it. When the scheduler switches between threads it saves and restores state such as registers and the instruction position. Each thread has its own stack, but two tasks can capture the same heap object. Starting thousands of platform threads for tiny tasks can spend more time on startup, scheduling and memory than on useful work.

```java
Runnable task = () -> System.out.println(Thread.currentThread().getName());
Thread worker = new Thread(task, "uploader");
worker.run();    // Ordinary call on the caller's stack
worker.start();  // Schedule a separate execution
worker.join();   // Wait for termination
```

For this platform thread the first call executes the task on the caller. It leaves the Thread object NEW. Starting creates a separate path. Starting that same thread again throws IllegalThreadStateException, even after termination. A child exception is not automatically rethrown by join. Decide how to collect failures.

## Six states and three kinds of waiting

**NEW** precedes start. **RUNNABLE** includes a thread that is ready but has no CPU time yet. **BLOCKED** means it needs an intrinsic monitor held by another thread. **WAITING** includes an indefinite join or Object.wait. **TIMED_WAITING** includes sleep and timed waits. **TERMINATED** means execution has ended. A state sample can become outdated immediately.

Sleep delays the current thread and keeps its monitors. Joining waits for the target to end. Object.wait releases the specific monitor on which it is called and must reacquire it before returning. None of these calls guarantees a precise resume time. Priorities provide no portable ordering guarantee.

## Why the lock must cover the whole operation

Imagine two threads reserving the last upload slot. Both can see one slot free and both can commit a reservation. The invariant is that accepted reservations cannot exceed capacity. Guard the check and the change together. Every participant must use the same lock. Two synchronized instance methods lock different monitors when called on different instances. A static synchronized method uses the Class object.

An intrinsic monitor offers mutual exclusion and visibility on a subsequent acquisition. It is reentrant, so the owner can enter another synchronized method on the same object. Other contenders cannot enter until the owner releases it fully. The JVM releases the monitor on exceptional exit from a synchronized block too.

## A queue needs a condition as well as a lock

A consumer that finds no work must allow the producer to enter. Follow the monitor owner below. Pause immediately after the producer signals. Can the consumer take the item yet?

<!-- model -->

```java
synchronized (queue) {
    while (queue.isEmpty()) {
        queue.wait();
    }
    job = queue.removeFirst();
}
job.run();
```

The producer adds under the same monitor and calls `queue.notifyAll()` before leaving it. A notification makes waiting threads eligible to compete. It neither transfers ownership nor reserves an item. Another consumer can win, and a wait can return spuriously. Recheck the condition in a loop. With multiple predicates, notify can select a waiter whose predicate is still false. A bounded producer needs a corresponding loop for space and a signal after removal.

## Cancellation and worker lifetime

An interrupt is a cooperative request. CPU work should inspect its interrupt status at useful boundaries. Methods such as sleep, join and wait can throw InterruptedException and clear the flag. Propagate the exception when possible. When a Runnable cannot propagate it, restore the flag and return after cleanup. Catching and ignoring it can leave a shutdown waiting forever.

A daemon platform thread does not keep the JVM alive once all started non-daemon threads have ended. Critical writes need an explicit completion protocol. A finally block in a daemon is no guarantee of cleanup during JVM shutdown.

## Liveness and the move to executors

A long critical section creates contention. Take a job under the lock and run it outside. If one thread holds A and waits for B while another holds B and waits for A, neither can progress. Acquire multiple locks in a consistent global order. Starvation is different, one thread repeatedly misses its opportunity while others advance.

A thread per task also leaves admission, failure reporting and termination to the caller. A bounded pool limits active workers and can reject excess work. Reuse creates new responsibilities, including clearing task-specific state and deciding how to handle a failed job. The Level 2 pool makes these decisions explicit before Level 3 introduces JDK executors.

## How This Applies to Our Project

Follow [one thread per task](#/learn/thread-per-task/demo) with four generated buffers. Each worker owns a separate stack and reads its own input. Joining the workers lets the caller inspect their results. With hundreds of files, creating one platform thread per input also creates hundreds of execution contexts.

In the [two-slot queue](#/learn/producer-consumer/demo), imagine each item as the index of an image. The producer must wait when both slots are full. A consumer should remove a job under the monitor and compute its digest outside the lock. Otherwise one long calculation prevents another worker from taking a file. Compare that approach with the fixed pool in the [Playground](#/playground).

## Interview questions

**Can join cause a deadlock?** Yes. A parent can wait for a child while holding a separate lock the child needs to finish. Release that lock before joining.

**Why can a notified thread be BLOCKED?** It must regain the monitor, which the notifier can still own. A signal changes eligibility, not ownership.

See the Java API for [Thread](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/lang/Thread.html) and [Object.wait](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/lang/Object.html#wait()).
