## A cycle with no exit

A transfer needs two accounts. One worker locks A and requests B. The other locks B and requests A. Each holds an exclusive resource, keeps it while waiting, and cannot force the other to release it. The dependencies form a circle.

## Under the hood

The first child uses a gate to ensure both workers own their first monitor. The JVM management bean finds the monitor cycle and checks each worker’s lock owner. The diagram reconstructs those two dependencies from the detection result. It does not claim which worker acquired a lock first.

The workers are daemon threads inside a disposable process. After reporting the cycle, the child exits. A second child acquires A then B on both paths, without that gate. Both workers complete. The parent imposes a deadline on each child.

## Common mistake

A long wait alone does not establish deadlock. Look for a cycle. A waiting worker can still make progress if the owner is simply busy.

## Modern alternative

Choose a stable order by resource ID. When ordering is impractical, timed lock attempts require rollback, release and a bounded retry policy.

## Takeaway

Draw the ownership edges before changing the code. Remove a dependency that closes the cycle.
