## What limits the batch?

A **CPU-bound** task spends most of its time executing instructions. An **I/O-bound** task spends much of its time waiting for data or a remote service. ThreadLab models a wait with sleep and computes a digest over a small byte array.

## Try the real workload

The Playground estimates the waiting component. Use the local Java lab to measure actual wall time. Try one and four workers with equal waits, then repeat with zero wait.

## Common mistake

Thread.sleep does not read a file or contact a server. Real services have connection limits, queues and variable latency.

## Takeaway

Overlap independent waits when the downstream service can handle them. For CPU-heavy work, measure scaling around the available processor count.
