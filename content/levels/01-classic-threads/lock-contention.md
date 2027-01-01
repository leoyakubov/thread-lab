## A queue at the lock

Suppose three thumbnail workers must update a progress count. Fetching a file is independent work. Holding the progress monitor during that fetch makes the other workers wait for a resource they do not need yet.

## Under the hood

The wide version sleeps for 60 ms and increments inside one shared block. The narrow version sleeps first and holds the monitor only for the increment. A gate releases the workers together. Both versions should report three updates.

**Wait** measures the interval from the request until entry. **Hold** measures time from entry to the last timestamp inside the block. **Batch total** includes the release and joins. Throughput divides three updates by total elapsed seconds. Worker rows appear in worker ID order, not acquisition order.

## Common mistake

Moving a dependent read outside a lock can break correctness. Only move work independent of protected state. These short, instrumented runs include scheduling and timer overhead.

## Modern alternative

Use JFR monitor events and repeated measurements to validate a suspected bottleneck. Partition independent state only after checking its invariants.

## Takeaway

Measure waiting and ownership separately. Keep the smallest correct critical section.
