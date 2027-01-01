## A missing completion

An increment looks like one operation in source code. Conceptually it reads a shared value, computes a new value and stores it. Two workers can base their work on the same old value.

## Under the hood

The experiment deliberately separates the read and write. A latch holds both workers until both have read zero. A second gate makes A write before B. This forces a particular lost update every time, without relying on lucky scheduling.

The gates make the example a controlled demonstration of a **logical race**. They order the writes and do not measure the frequency of an unsynchronized data race. In a free-running program a count might occasionally be correct.

## Common mistake

Joining both workers makes their completed actions visible. It cannot recover an update that was already overwritten. Protecting the write alone also leaves a stale read outside the critical section.

## Modern alternative

Use `AtomicInteger.incrementAndGet()` for a single counter. For invariants spanning several fields, consider one lock covering the whole transition.

## Takeaway

Identify the smallest operation that must appear indivisible. Here it starts with the read.
