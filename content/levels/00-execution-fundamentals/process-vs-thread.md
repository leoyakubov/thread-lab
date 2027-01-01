## What is a process?

A **process** is a running instance of a program. When you launch ThreadLab with `java -jar`, the operating system starts a process that hosts the Java Virtual Machine (JVM). It gives the process an address space, a process ID and access to resources such as files and sockets.

## What is a thread?

A **thread** is a path of execution inside a process. In the diagram, the main thread starts two workers. Each has its own call stack. All three can refer to the same objects on the JVM heap.

The main thread submits tasks, waits for their results and checks the digests. A worker can finish one task and pick up another. The JVM also runs service threads for work such as garbage collection. The illustration leaves those out.

## Common mistake

Counting tasks as threads gives the wrong picture. Eight tasks can run on one thread, two reusable workers or eight separate threads.

## Takeaway

The process owns resources. Threads execute code. Tasks describe the work to perform.
