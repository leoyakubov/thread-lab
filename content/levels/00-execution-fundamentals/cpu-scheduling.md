## Who decides what runs next?

The **OS scheduler** assigns runnable platform threads to logical processors. A physical core can expose multiple logical processors that share some execution resources.

## What does a context switch cost?

Switching threads requires saving and restoring execution state. A CPU cache holds recently used data near a core. Changing working sets or migrating a thread can reduce cache locality and increase memory stalls.

## Common mistake

A Java thread in the RUNNABLE state may be waiting for processor time. A sleep duration is no guarantee of the precise instant when execution resumes.

## Takeaway

More workers can increase competition for the same hardware. Check CPU time, throughput and scheduling behavior together.
