# Level 0 — Execution fundamentals

**Can four workers finish a batch almost four times faster on a single CPU core?** Start with a prediction. By the end of this lab you should be able to defend your answer using a timeline and a thread dump.

## 1. Follow one task

Run the commands from the repository root with JDK 25 active.

```sh
./mvnw verify
jar=backend/lab-runner/target/thread-lab.jar
java -jar "$jar" 8 4 100
```

The arguments are the number of tasks, the size of the worker pool and the simulated wait in milliseconds. One invocation runs the same batch twice.

1. [FirstExperiment.main](../../backend/lab-runner/src/main/java/dev/threadlab/runner/FirstExperiment.java) asks for eight tasks. The JVM runs this method on the main thread.
2. [Workloads.simulatedIo](../../backend/lab-workloads/src/main/java/dev/threadlab/workloads/Workloads.java) generates a separate 1,024-byte array for each ID. Each callable captures its ID, input and wait duration. Creating the callable does not execute its body.
3. [Execution.sequential](../../backend/lab-core/src/main/java/dev/threadlab/core/Execution.java) calls the first task on main. The thread sleeps for 100 ms, computes SHA-256, formats the digest and returns a Result. Only then does main call the next task.
4. Execution.fixedPool submits the same tasks to four reusable platform threads. Once it has submitted the batch, main collects results in submission order. The CLI compares IDs and digests across runs.

A **task** describes work. A **thread** executes code. A **process** owns resources such as an address space. Here, one Java process hosts the JVM, application threads and JVM service threads. Eight tasks can run on one thread or a pool of four.

### Sketch the memory layout

Draw two workers executing different tasks before opening the example. Mark the location of the input bytes and the local reference to each input.

<details>
<summary>Example during the pool phase</summary>

```text
One JVM process (selected threads)
  main stack           worker 1 stack       worker 2 stack
  main                 task 0 call          task 1 call
  measure              sleep                sleep
  fixedPool
  Future.get
       |                      |                    |
       v                      v                    v
  Shared heap: tasks, input arrays, futures, results
                 task 0 → byte[1024] A
                 task 1 → byte[1024] B
```

Each thread has its own call stack. Method frames contain local values, including references. A reference in a frame can point to an object on the shared heap. Here, tasks have distinct buffers and read them without mutation. The main thread alone appends to its result list. Shared address space does not imply every thread modifies every object.

</details>

## 2. Predict the timeline

**Concurrency** means multiple tasks can be in progress during the same interval. **Parallelism** means work actually executes at the same instant. A sleeping thread makes no CPU progress and leaves the processor available for other runnable threads.

```text
Idealized wait intervals for eight tasks, 100 ms each
Time (ms)    0   100 200 300 400 500 600 700 800
Sequential   [0] [1] [2] [3] [4] [5] [6] [7]
Worker A     [0] [4]
Worker B     [1] [5]
Worker C     [2] [6]
Worker D     [3] [7]
```

The rows illustrate possible assignments. Worker order can change. For equal waits, estimate the waiting component as `ceil(tasks / workers) × waitMillis`. This ignores computation, startup, scheduling delays and shutdown.

- A **physical core** executes instructions. The OS schedules runnable platform threads on **logical processors**. With simultaneous multithreading, logical processors can share a core and its resources.
- A **context switch** saves one thread's execution state and restores another's. Waking up makes a thread eligible to run. It may still wait for CPU time.
- **CPU caches** keep recently used data near a core. Switching between large working sets or migrating between cores can reduce cache locality. This experiment does not measure cache misses.

## 3. Change one parameter

Write down your expected elapsed times first. Compare both rows of each run.

```sh
java -jar "$jar" 8 1 100
java -jar "$jar" 8 4 100
java -jar "$jar" 8 4 0
```

<details>
<summary>Measured example and interpretation</summary>

One local run per configuration on Temurin 25.0.5.1, macOS arm64. Each pair ran in a fresh JVM, sequential first.

| Tasks | Workers | Wait per task | Sequential | Fixed pool |
| ---: | ---: | ---: | ---: | ---: |
| 8 | 1 | 100 ms | 855.90 ms | 851.02 ms |
| 8 | 4 | 100 ms | 848.44 ms | 215.99 ms |
| 8 | 4 | 0 ms | 11.71 ms | 3.00 ms |

Four workers overlap eight waits in roughly two waves. The 3.93× speedup is possible even on one core because the waits dominate. This run did not restrict the JVM to a single core.

Thread.sleep models waiting. It performs no file or network transfer. With zero wait, hashing eight tiny buffers is too short to establish CPU scaling. The sequential run also pays first-use costs for the digest provider. A sustained CPU experiment needs more computation, warmup, repeated measurements and varied execution order.

</details>

## 4. Inspect the running JVM

Use a longer wait to capture both phases in the same process. This shell example uses the JDK's jcmd tool on macOS or Linux.

```sh
java -jar "$jar" 4 4 1500 &
pid=$!
sleep 1
jcmd "$pid" Thread.print
sleep 5.3
jcmd "$pid" Thread.print
wait "$pid"
```

Look for the main thread and pool workers. Read each stack from the current operation down to its callers. Timing varies. If the second snapshot misses the pool, repeat and capture it just after the Sequential row appears.

| Snapshot | What to look for | Explanation |
| --- | --- | --- |
| Sequential | main → Execution.sequential → task → Thread.sleep | Main executes the task and enters TIMED_WAITING |
| Pool | main → Execution.fixedPool → FutureTask.get | Main waits for a result |
| Pool | Four pool threads inside the task's sleep call | Four tasks are in progress while their workers wait |

A local first snapshot showed 1.20 seconds elapsed and 28.70 milliseconds of CPU time for main. The second showed four workers about 0.50 seconds old, each with less than 1 millisecond of CPU time. These counters cover each thread's lifetime, including setup. A snapshot cannot prove that four cores executed instructions simultaneously.

## 5. Knowledge check

1. With nine tasks, four workers and 100 ms waits, how many waves do you expect? Draw the last wave.
2. Could one worker process multiple tasks? Which part of the code establishes the number of workers?
3. What would change if each sleep became 100 ms of CPU work on a single logical processor?
4. Interview exercise: explain why a 4× reduction in elapsed time does not establish a 4× increase in CPU capacity.

<details>
<summary>Check your reasoning</summary>

1. Three waves of 4, 4 and 1, or roughly 300 ms of waiting.
2. Yes. Execution.fixedPool passes the worker count to Executors.newFixedThreadPool. A worker takes another task when it finishes its current one.
3. Nine tasks would require roughly 900 ms of CPU time in total. On one logical processor, time slicing cannot make those CPU intervals overlap.
4. The observed improvement comes mainly from overlapping waits. Demonstrating CPU scaling requires a controlled CPU-heavy workload and CPU measurements.

</details>

**Next experiment.** Replace the pool with a manually created platform thread and compare calling run() with calling start(). Predict which thread name each version will print.
