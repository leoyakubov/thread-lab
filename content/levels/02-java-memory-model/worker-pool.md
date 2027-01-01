## From items to tasks

The buffer now carries Runnable instances. Two long-lived threads repeatedly take a task and call run outside the monitor. Work prepared before submission becomes visible through the queue lock. Later unsynchronized mutations still need their own protocol.

## Under the hood

This pool rejects immediately on saturation. Closing admission under the queue lock wakes waiters. A closed queue still returns pending tasks until empty. Only then does take return null. The lab holds the first two jobs to make the backlog deterministic.

## Common mistake

Holding the queue lock while running user code. That blocks producers and other workers and can create dependency cycles.

## Modern alternative

Use ThreadPoolExecutor with explicit queue bounds and a rejection policy in applications.

## Takeaway

Separate admission, task execution and waiting for termination.
