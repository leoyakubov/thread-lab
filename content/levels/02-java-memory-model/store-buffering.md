## Two stores, two loads

Both variables start at zero. Left writes x then reads y. Right writes y then reads x. The first number is the left read. A cyclic barrier counts completed pairs and resets the fields between trials. It adds no edge between the two participants’ accesses within a trial.

## Under the hood

For volatile x and y, (0,0) would require write x before read y before write y before read x before write x. No total order can satisfy that cycle. With plain fields the reads can both see initial values. Store buffering is one possible explanation.

## Common mistake

Expecting every allowed result to appear. The barrier, scheduler, JIT and hardware can heavily skew the distribution.

## Modern alternative

Use jcstress for deeper outcome testing across JVM configurations. Reason from the memory model even when a stress run looks clean.

## Takeaway

Distinguish outcomes the model forbids from outcomes you did not observe.
