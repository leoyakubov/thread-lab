## A task and its thread

A **Runnable** describes work. Its single abstract method is `void run()`, so a lambda can supply the implementation. A **Thread** represents an execution of work. In this experiment, `new Thread(task, "worker-1")` creates a platform thread in the **NEW** state.

```java
Runnable task = () -> System.out.println(Thread.currentThread().getName());
Thread worker = new Thread(task, "worker-1");
worker.run();
worker.start();
worker.join();
```

Run this inside a standard Java `main` method that declares `throws InterruptedException`. The output is `main` followed by `worker-1`. The web demo also starts on `main`, in a fresh worker JVM. Compare thread IDs within a single run. Different JVMs can reuse the same IDs and names.

## Under the hood

**run()** adds a method call to the caller’s stack. The platform thread delegates to its target, and the caller must wait for that method to return. The worker still reports **NEW**.

**start()** schedules the worker with its own stack. The OS can schedule the two platform threads independently, even on one core. The worker can finish before the caller returns from `start()`. This is why the demo samples the state just before starting and after joining.

**join()** waits for the worker to terminate. If the worker already finished, the call returns immediately. The final observation shows **TERMINATED**. A waiting caller can be interrupted.

## Common mistake

Calling `run()` inside a loop executes each task on the caller. Calling `start()` and immediately joining inside the loop also serializes the batch. To allow overlap, start all workers first and then join them. Starting the same thread twice throws `IllegalThreadStateException`.

## Modern alternative

For many independent jobs, submit tasks to an `ExecutorService` and use futures to observe completion. A bounded pool can reuse platform threads. For blocking work, Java 21+ also offers virtual threads. Calling a virtual thread’s `run()` directly does nothing. The direct-call behavior above applies to the platform thread in this example.

## Takeaway

Ask **which thread is executing this line?** Inspect `Thread.currentThread()` inside the task. The thread object you called a method on may be different from the one running the method.
