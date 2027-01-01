## One counter, one monitor

A monitor is associated with an object. A thread entering `synchronized (monitor)` must own that object’s monitor. Another contender waits until the owner exits. The JVM releases the monitor even when an exception leaves the block.

## Under the hood

Both workers start behind a gate and compete for the same object. The first owner reads zero and writes one. The second reads one and writes two. The letters A and B can swap. The four operations must still appear in two uninterrupted pairs.

A synchronized instance method locks its receiver. A static synchronized method locks the class object. Those objects are generally different. Intrinsic monitors are reentrant, so an owner can acquire the same monitor again.

## Common mistake

Building a new lock inside each invocation gives every caller its own monitor. No two callers would contend, and the shared counter would remain unprotected.

## Modern alternative

Use an explicit lock when you need timed acquisition or interruptible waiting. Always release it in a finally block after successful acquisition.

## Takeaway

Protect the invariant with one consistent monitor. Keep unrelated work outside the block.
