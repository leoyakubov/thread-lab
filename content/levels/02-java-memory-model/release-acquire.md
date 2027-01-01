## A one-way handoff

The sender writes 42 and then calls `setRelease` on ready. The receiver polls with `getAcquire`. Only when it reads the published true does it access the payload. The replay reconstructs the protocol after join so tracing cannot synchronize the handoff.

## Under the hood

Release keeps prior accesses before publication. Acquire keeps following accesses after observation. The JVM can constrain compiler motion and select hardware instructions or barriers as needed. This pair does not impose the global synchronization order of volatile accesses across independent variables.

## Common mistake

Assuming a fence alone delivers a value to another thread. You also need a communication protocol. The receiver can exhaust its bounded attempts before the sender runs.

## Modern alternative

Start with volatile for a simple signal. Use weaker access modes only with a clear ordering proof and a measured need.

## Takeaway

Identify the release, its matching acquire and the data protected by their order.
