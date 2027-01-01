## Freeze, publish, capture

A writer prepares a job containing a version and file names. Its compact record constructor copies the list. Strings are immutable, so the snapshot has no mutable elements shared with the builder. Avoid leaking this during construction.

## Under the hood

The reader starts before the first volatile assignment. It captures the fully constructed object once. A latch then lets the writer edit the source list and publish v2. A second latch schedules the reload after publication and supplies an additional happens-before edge for that reload.

## Common mistake

Wrapping the original list in an unmodifiable view. Mutations through the original alias still change the view.

## Modern alternative

Use an AtomicReference when a replacement must depend atomically on the previous version.

## Takeaway

Safe publication makes construction visible. Defensive copying preserves the snapshot after publication.
