A worker writes a result and sets a ready flag. A second thread sees the flag. Can it still read the old result? The Java Memory Model (JMM) tells us which values a read is allowed to observe. To answer this question, trace the communication between the two threads.

## What the model describes

The JVM runtime model describes stacks, frames, heap objects and other data areas. The JMM describes the behavior of reads, writes and synchronization across threads. Knowing that a field lives in a shared object tells us who can reach it. It does not tell us which write another thread can observe.

Java 5 adopted the revised model developed through JSR-133. It strengthened volatile ordering and specified initialization guarantees for correctly constructed objects with final fields. Older advice about lazy initialization can predate these rules. The same language guarantees apply to platform and virtual threads.

## Hardware and compiler transformations

A core can hold values in registers, use nearby L1 and L2 caches, consult a last-level cache such as L3 and eventually access RAM. The exact sharing and layout depend on the processor. Store buffers can let a core continue while a store is still becoming observable elsewhere. Cache coherence for one location is insufficient to establish an order across two separate locations.

The JIT compiler can remove redundant loads, move independent computations or keep a value in a register when Java semantics permit it. In a racy polling loop a repeated plain read might therefore fail to notice a change. A diagram of stale caches alone cannot explain every legal outcome. Sleeping, yielding and spin hints provide no publication edge.

## Visibility, atomicity and ordering

**Visibility** asks whether a reader is guaranteed to see a write. **Atomicity** asks what action is indivisible relative to other threads. **Ordering** asks which actions must be observed in a particular relationship. A volatile field can publish information while still allowing two increments to lose an update.

Expand `count++` into read, add and write. Both threads can read 7 before either writes 8. A volatile counter obeys its access rules throughout this execution. Use an atomic increment for a single counter, or one lock for an invariant involving multiple fields.

Two accesses conflict when they address the same variable and at least one writes. Conflicting accesses unordered by happens-before constitute a data race. A broader race condition can exist even when every individual call is thread-safe. For example, checking a concurrent queue and removing an item in separate calls leaves time for another consumer.

## Build a happens-before proof

Program order connects actions within a thread. Synchronization supplies edges across threads. Transitivity joins the edges into paths. Happens-before is a partial order. Independent actions can remain unordered. A correctly synchronized program has the benefit of reasoning about its executions as sequentially consistent interleavings.

**Monitors.** An unlock precedes a subsequent lock on the same monitor. Locking unrelated objects does not connect the protected accesses.

**Volatile.** A write precedes subsequent reads of that same volatile variable in synchronization order. Volatile accesses participate in a total synchronization order consistent with program order. A plain payload written before a volatile signal can travel along this edge.

**Lifetime.** Calling start precedes actions in the started thread. A thread's actions precede successful detection of its termination, for example by a completed join. Returning because a timeout expired is insufficient. An interrupt also synchronizes with detection of that interruption.

## Try to publish a result

Assume one writer, one reader, initially zero data and a false flag. The reader sees true and then reads data. Switch the access mode and move the payload write. Find the one configuration below that guarantees 42.

<!-- model -->

```java
class Result {
    int data;
    volatile boolean ready;
    void publish() {
        data = 42;
        ready = true;
    }
    int read() {
        return ready ? data : -1;
    }
}
```

A successful path runs from the data write through the volatile write to the matching read and finally to the data read. With no competing payload write, the reader gets 42. Reading data before testing ready would put that read outside the path. The protocol also assumes the writer will not reuse the same flag for an unrelated result.

## Reordering and memory barriers

Start x and y at zero. One thread writes x = 1 then reads y. The other writes y = 1 then reads x. With plain fields both reads can yield zero. With both fields volatile, that pair would require the first write before the first read before the second write before the second read before the first write. No total order contains such a cycle.

A JVM can enforce ordering by restricting compiler transformations and using suitable CPU instructions or memory barriers. The exact choice varies by architecture. Volatile does not require a trip to RAM for every access. A trace of Java values cannot identify which instruction executed.

A VarHandle release store orders earlier accesses before publication. A matching acquire load orders later accesses after observation. These modes can support a one-way handoff. They do not provide the same total order across independent variables as volatile accesses. A fence alone carries no payload or indication of which writer a reader observed.

## Final fields and safe publication

When construction completes without leaking this, final fields have special initialization guarantees. Those protections also cover relevant construction-time state reachable through a final reference. They do not protect later mutations. A final list reference can still point to a mutable list. Copy the input and ensure the elements are immutable when building a snapshot.

For replaceable state, build the complete object, assign it to a volatile reference and capture that reference once per operation. Two reads can select different versions. A monitor handoff, class initialization or the documented handoff in a concurrent queue can also publish a constructed object.

In double-checked locking, the inner synchronized check prevents duplicate creation. An unlocked fast path needs safe publication too. A volatile instance reference supplies it for ordinary mutable constructor state. For a static singleton, a nested holder class often makes the argument simpler.

## How This Applies to Our Project

The upload handler prepares the image bytes before submitting a task. Submission to the executor publishes those earlier actions to the worker. The worker computes a digest. A successful Future.get makes its result available to the coordinator, which compares results in input order even when workers finish out of order.

The byte array itself is mutable. The lab leaves it untouched across both runs. If a resize stage edited it in place, the second strategy could hash a different input. Use a separate output buffer. Compare the [snapshot lesson](#/learn/safe-publication/demo) with the [worker pool](#/learn/worker-pool/demo) and trace where a job becomes visible. A volatile progress counter alone would still lose concurrent increments.

## Interview questions

**Can a passing stress test prove visibility?** A test samples executions. Draw the ordering path and identify competing writes. A legal but rare failure can be absent from a million trials.

**Does a queue protect a job forever?** Submission can publish earlier initialization to the consumer. Later edits by the producer need a separate protocol. Prefer immutable job inputs.

Consult [JLS Chapter 17](https://docs.oracle.com/javase/specs/jls/se25/html/jls-17.html), the [JSR-133 FAQ](https://www.cs.umd.edu/~pugh/java/memoryModel/jsr-133-faq.html) and the [VarHandle API](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/lang/invoke/VarHandle.html).
