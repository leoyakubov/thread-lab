## Three jobs, three outcomes

Job 1 throws a RuntimeException. The pool reports it and keeps the worker available. Job 2 waits interruptibly with a safety timeout. The controller waits for its start before queuing job 3.

## Under the hood

Immediate shutdown closes the queue and clears pending work under one lock, then interrupts workers. The active task restores the interrupt flag and returns. The discard report and interrupt handler can log in either order. A join completes the protocol.

## Common mistake

Assuming interrupt forcibly kills a Java thread. A task can ignore it. A job already removed from the queue might still start, so design explicit cancellation points.

## Modern alternative

Use ExecutorService with bounded termination waits, error reporting and a policy for unstarted tasks. Inspect Future failures when using submit.

## Takeaway

Handle task failure, pending work and active work separately. Confirm termination before releasing resources.
