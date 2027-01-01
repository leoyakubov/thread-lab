## From a file to a worker

The lab reuses the batch workload from Level 0. Four deterministic 1 KiB buffers stand in for files. Each worker waits at a gate, simulates a 40 ms read and computes a SHA-256 digest. The caller joins all workers before reading the result array.

## Under the hood

The first four events measure elapsed time around constructing and starting each platform thread. This includes bookkeeping and scheduling effects. The allocation counter measures **heap bytes allocated by the caller** during that window, where the JVM exposes it. It cannot measure native stack reservation or total memory per thread.

The final four events show results in input order. Thread IDs distinguish workers. The same seed should give the same digest prefixes even if the scheduler changes completion order.

## Common mistake

Dividing a process memory snapshot by thread count mixes unrelated heap, stack and runtime costs. A single warmup-sensitive launch is also a poor benchmark.

## Modern alternative

Compare this strategy with a bounded fixed pool in Playground. Virtual threads can reduce the cost of large numbers of blocking tasks.

## Takeaway

Separate launch overhead, worker execution and correctness. Report exactly which resource each measurement covers.
