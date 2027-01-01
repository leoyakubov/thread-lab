## Construction and publication

Two callers wait at a common gate and request a configuration. A local variable holds the first read. Only a null result leads to the monitor, where another read decides whether to build. The trace reports callers by slot after join, independent of arrival order.

## Under the hood

The monitor protects creation. A caller that sees a non-null plain reference outside the monitor has no corresponding acquire. It could read the default zero for the non-final size field. The volatile write after construction and subsequent volatile read close this gap.

## Common mistake

Counting constructors and inferring visibility. The counter increments before construction and readers never consult it to acquire the instance.

## Modern alternative

For a static singleton, consider a nested holder class. Class initialization supplies synchronization and lazy initialization.

## Takeaway

Prove both uniqueness and visibility on every path, including the one that skips the lock.
