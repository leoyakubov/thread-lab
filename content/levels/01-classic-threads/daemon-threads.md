## What keeps a JVM alive?

A metrics sampler may have nothing left to do after an application finishes. A file writer may still have critical work. Daemon status tells the JVM whether the thread should keep the process running during normal shutdown.

## Under the hood

Two disposable JVMs run the same code. Each starts a worker, waits for its startup marker and prints a marker just before main returns. The worker joins main, waits 200 ms and tries to print a final marker. Only the daemon flag changes.

A regular worker keeps the process alive. Once all non-daemon threads terminate, shutdown can begin. A daemon may still run briefly. Missing output is an observation of this run, not a promise about the precise point at which execution stops.

## Common mistake

A daemon is not a low-priority thread. Its flag concerns process lifetime. A `finally` block on a daemon is not a durable shutdown mechanism.

## Modern alternative

Virtual threads are daemon threads. Keep a handle to important work and explicitly join it or manage its lifetime with an executor.

## Takeaway

Choose daemon status according to what must survive the return of main. Explicitly await work that matters.
