## Draw the path

Happens-before is a partial order used to reason about visibility and ordering. Program order connects actions within a thread. Synchronization connects actions across threads. Chains compose transitively.

## Under the hood

The parent sets input to 21 before calling `start()`. The child doubles it and writes 42. The parent reads output only after `Workers.finish()` verifies termination via join. The child records its two observations after computing the answer.

## Common mistake

Replacing join with sleep. A delay offers no evidence that the other thread has finished or published its result.

## Modern alternative

A successful `Future.get()` provides a similar handoff for task results and propagates task failures.

## Takeaway

Find an unbroken path from each write to the read that depends on it.
