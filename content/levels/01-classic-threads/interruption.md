## A cancellation request

Imagine cancelling a thumbnail export. The worker may be writing a file and needs a chance to close it. Calling `interrupt()` signals the target. The task decides how to stop safely.

## Under the hood

The worker signals readiness just before `Thread.sleep(3000)`. An interrupt can arrive just before sleep or while it is waiting. Both paths lead to `InterruptedException` in this example. The worker sees a cleared flag in the handler.

The demo deliberately restores the flag, reads it with `isInterrupted()`, then calls `Thread.interrupted()` to demonstrate the clearing read. It restores the status once more before returning. A CPU loop without interruptible waits needs explicit checks.

```java
while (!Thread.currentThread().isInterrupted()) {
    processOneChunk();
}
```

## Common mistake

Catching the exception and continuing the loop can swallow the only cancellation signal. Acquiring an intrinsic monitor is also not an interruptible wait.

## Modern alternative

A future’s `cancel(true)` can request interruption of a running task. The task still needs a cleanup policy.

## Takeaway

Identify who owns cancellation. Propagate the exception or preserve the flag and exit at a safe boundary.
