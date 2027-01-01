## Two slots, two conditions

The queue accepts an item only when its size is below capacity. A consumer can take an item only when the queue contains data. Both checks and both changes happen under the buffer’s monitor.

## Under the hood

The consumer starts first. The lab holds the producer back until an empty wait occurs. After taking item 1 the consumer allows the producer to reach a full wait. These gates make both boundaries observable. They are teaching aids outside the buffer’s normal protocol.

`wait()` releases the buffer monitor and suspends the caller. It must reacquire the monitor before continuing. With one producer and one consumer, a put can use `notify()` because at most one other worker is eligible. A take uses `notifyAll()`. Neither call hands the lock directly to a waiter.

## Common mistake

Replacing the while loop with an if assumes the predicate stays true until execution resumes. Also distinguish FIFO item order from the order in which waiting threads obtain the lock.

## Modern alternative

Use `ArrayBlockingQueue` for a production bounded queue. Its put and take operations implement blocking and interruption. Plan how the workers will stop when the producer is finished.

## Takeaway

State the two predicates, check them under the same monitor and signal after changing the queue. You now have the work buffer needed for a teaching thread pool.
