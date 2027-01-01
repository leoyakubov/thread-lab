## One operation in source, several in memory

The expression `count++` reads the current value, computes a successor and writes it back. A volatile field orders the accesses. Another worker can still read the same old value before the first write.

## Under the hood

The lab expands the expression and places a latch after both reads to select a legal losing schedule. The second experiment uses `incrementAndGet()`. Each successful operation takes effect at one logical point. Only totals after both joins are compared.

## Common mistake

Calling `atomic.set(atomic.get() + 1)`. Those two safe calls still leave a gap.

## Modern alternative

Use a lock for a multi-field change or an atomic read-modify-write for one counter.

## Takeaway

Choose the unit that must change together before choosing the primitive.
