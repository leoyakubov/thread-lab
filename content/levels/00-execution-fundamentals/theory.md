Two photographs arrive for processing. Each job waits for a file, computes a digest and returns a result. Before adding threads, ask which resources each step needs, which steps depend on one another and how you will know whether anything improved.

## What actually runs?

A **process** gives a running program an address space and operating-system resources such as open files. Starting a typical Java application creates a process hosting a JVM. The JVM runs application code alongside infrastructure such as garbage collection and compilation threads. One application thread finishing does not necessarily end the process.

A **task** describes a unit of work. A **thread** carries a sequence of instructions through methods. A **core** provides hardware execution resources. Those three counts can differ. Eight file tasks can sit in one queue, two platform workers can take them in turn and a single available CPU can alternate between those workers.

A process boundary usually isolates memory. Threads in one JVM can share objects cheaply, but they also share the consequences of accidental mutation. Choose a separate process when you need to contain a crash or terminate an uncooperative experiment independently.

## Concurrency, parallelism and dependencies

**Concurrency** means multiple activities can make progress over overlapping lifetimes. **Parallelism** means work actually executes at the same time. A single CPU can interleave two jobs. Two available cores can execute independent computations simultaneously. Neither arrangement removes a dependency such as needing the file contents before computing its digest.

Picture two jobs with three CPU steps each. On one core they need at least six CPU ticks in total. If both pause for I/O, the second job can use CPU time the first would otherwise leave idle. Change the core count and wait time below. Look for a tick with two running jobs, then a tick where one waits and its peer runs.

<!-- model -->

## From a method call to a shared object

Every JVM thread has its own stack of frames. Calling a method creates a frame with local variables and an operand stack. Returning removes that frame. The heap is the logical shared area for objects and arrays. These are abstract runtime areas. An optimizing JVM may eliminate allocations or keep values in registers.

```java
class Batch {
    int finished;
    void record() {
        int next = finished + 1;
        finished = next;
    }
}
Batch batch = new Batch();
Runnable job = batch::record;
```

If two workers invoke the same job, each invocation owns a different local variable named `next`. Both invocations still reach the same `batch.finished`. They can both read zero and write one. A local reference does not give its owner exclusive access to the referenced object. A safer design lets each worker return an independent result and lets one coordinator combine them.

## How the scheduler spends a tick

A runnable platform thread competes for execution time. The OS can preempt a running thread, preserve its execution context and resume another. A context switch costs work, and a returning thread may need to reload data into caches. The JVM's RUNNABLE state covers both executing and ready-to-run threads.

When a worker blocks waiting for input, the CPU can do something else. A busy loop instead keeps asking for progress and consumes CPU time. A thread waiting in a queue and a thread waiting for a disk have different bottlenecks even when neither completes a job. Inspect the operation and thread state together.

## Decide what to measure

**Latency** measures time from one request to its completion, including time in a queue. **Throughput** measures completed work per unit of time. A batch of eight files finishing in two seconds has throughput of four files per second. The slowest file can still take almost two seconds. The reciprocal of throughput is not generally an individual request's latency.

For CPU-heavy work start near the CPU capacity available to the process. For blocking work, extra workers can overlap waits until a downstream limit such as a connection pool takes over. Increasing concurrency beyond that point may mostly increase queueing and memory use.

If one quarter of a batch must remain serial, four perfectly utilized workers need at least 0.25 + 0.75 / 4 = 0.4375 of the original time under that model. Even ideal speedup is only about 2.29×. Scheduling, contention and startup add costs. Compare identical inputs, check the results, warm up the JVM and repeat before attributing a difference to the worker count.

## How This Applies to Our Project

Start with four uploaded images and one worker in the [Playground](#/playground). Each file is one task. Compare the sequential and pool totals. A one-worker pool can add setup cost even though it cannot overlap tasks.

Set four workers and increase the wait from 10 to 300 ms. Look for bars on different rows covering the same interval. The delay models a blocking operation. The real upload and header checks have already finished when the timer starts. The digest calculation consumes CPU time. Explain which part of the elapsed time you expect to overlap.

## Interview questions

**Can one core benefit from two workers?** Yes, when one worker can use time the other spends blocked. Two fully busy computations still compete for that core.

**Would a private stack prevent lost updates?** Trace the references. Two independent frames can point to the same mutable object. Give each task its own result or coordinate access to the shared state.

Read more in the [JVM specification on runtime data areas and frames](https://docs.oracle.com/javase/specs/jvms/se25/html/jvms-2.html#jvms-2.5).
