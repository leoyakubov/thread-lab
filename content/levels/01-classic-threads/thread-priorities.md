## A race to a checkpoint

Three platform threads request priorities 1, 5 and 10. Each signals readiness and waits for one shared gate. The caller releases the gate after all three have arrived.

## Under the hood

The first worker to acquire the recorder’s monitor appends its identity. This measures arrival at one synchronized checkpoint. It does not reveal every scheduling decision, the first CPU instruction or how much CPU each worker received.

The thread group can limit effective priority. The operating system and JVM decide how to implement the hint. The ready gate coordinates the start but cannot make the workers execute simultaneously.

## Common mistake

Seeing P10 first in every trial cannot establish a scheduling contract. Adding logging inside a race also changes contention and can alter results.

## Modern alternative

Use a latch, a future or a dependency between tasks to express order. A priority queue can influence which queued job a worker takes next, but it cannot preempt work already running.

## Takeaway

Record what happened and describe only what the program guarantees.
