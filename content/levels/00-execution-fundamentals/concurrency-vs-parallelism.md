## When does work overlap?

**Concurrency** means more than one task can be in progress during an interval. While one thread waits for a file, another can compute a digest. Even a single logical processor can support this pattern.

## When does work run in parallel?

**Parallelism** means work executes at the same instant. Two cores can compute different digests simultaneously. Overlapping task lifetimes alone cannot tell us whether this happened.

## Common mistake

A sleeping thread contributes to the elapsed time of a task while consuming very little CPU. Timing an entire batch mixes those two quantities.

## Takeaway

Compare elapsed time with CPU time before attributing a speedup to parallel execution.
