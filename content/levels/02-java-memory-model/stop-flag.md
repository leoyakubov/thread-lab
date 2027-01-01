## Reading a stop request

A worker repeatedly tests a boolean. Another thread changes it once. With ordinary reads and writes there is a data race. An optimizing compiler may reuse a previous read, so an unbounded worker could keep running indefinitely.

## Under the hood

The ready latch points from reader to writer. It tells us that the reader started, but cannot publish a later write back to that reader. The parent joins before inspecting the observation. Seen and Limit describe the final report, not timestamps of individual reads.

## Common mistake

Treating a successful plain read as evidence of safety. A limit also cannot tell us whether the writer ran too late.

## Modern alternative

For blocking work, prefer an interruption protocol that can wake the worker. Reserve spinning for short, measured waits.

## Takeaway

Volatile provides visibility for a matching read. It gives no scheduling deadline.
