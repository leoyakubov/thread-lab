# ThreadLab — Interactive Java Concurrency Laboratory

ThreadLab uses a batch media pipeline to explore how Java applications behave under load. Run the same work with different execution strategies, check the results, and explain the trade-offs using measurements. Each lab also provides material for senior Java backend interviews.

**Stage 1** covers a command-line experiment, sequential execution and a fixed pool of platform threads. The dashboard, virtual threads, full media pipeline and services described below are planned.

[Quick start](#quick-start) · [First experiment](#first-experiment) · [Dashboard](#dashboard) · [Curriculum](#curriculum) · [Roadmap](#roadmap)

**Learning path.** Start at [Level 0](#level-0--execution-fundamentals) with the sequential run. Build up to the existing fixed pool at Level 3. The [roadmap](#roadmap) tracks shipped software separately from learning progress.

## Quick start

Use JDK 25 and the included Maven Wrapper. The first build downloads Maven and dependencies. No database or web server is required. With SDKMAN, run `sdk env install` if the JDK in `.sdkmanrc` is missing, then `sdk env`. Otherwise set JAVA_HOME and PATH to a JDK 25 installation.

```sh
java -version
./mvnw clean verify
java -jar backend/lab-runner/target/thread-lab.jar
```

On Windows use `.\mvnw.cmd clean verify`. To vary the workload, pass the task count, worker count and simulated wait per task in milliseconds, in that order.

```sh
java -jar backend/lab-runner/target/thread-lab.jar 20 4 200
```

## First experiment

**Prediction.** For 20 tasks that each wait 200 ms, sequential execution spends about four seconds waiting. Four workers can overlap the waits in five waves. Predict what happens with one worker, eight workers, or zero wait, then run each configuration.

The runner generates repeatable inputs from a fixed seed before timing. Each task waits, computes a SHA-256 digest and returns its ID and digest. The sequential run supplies the reference. The fixed pool submits all tasks before collecting futures. Compare elapsed time, successful tasks per second and output equality. Any mismatch or task failure fails the run. The timings include executor setup and shutdown. This is a demonstration, not a calibrated benchmark.

Read the code in execution order:

1. [FirstExperiment](backend/lab-runner/src/main/java/dev/threadlab/runner/FirstExperiment.java) selects parameters, times each run and checks the output.
2. [Workloads](backend/lab-workloads/src/main/java/dev/threadlab/workloads/Workloads.java) generates independent, repeatable tasks.
3. [Execution](backend/lab-core/src/main/java/dev/threadlab/core/Execution.java) runs the same callables sequentially or on a fixed pool.

### Planned comparison matrix

| Workload | Work per task | Question |
| --- | --- | --- |
| I/O-heavy | Simulate a wait with Thread.sleep, then replace it with local HTTP or file I/O | How much waiting time can overlap? |
| CPU-heavy | Repeat SHA-256 over a generated buffer and consume the result | Where does adding workers stop helping? |
| Mixed | Read data, transform it and write the result | Which stage accumulates a backlog? |

Run each workload sequentially, with a fixed platform pool and with a virtual thread per task. Start with 20 tasks per combination, then try 1,000. Sweep 1, 2, 4, 8, 16 and 32 workers and values around availableProcessors(). Repeat the virtual thread run with the same downstream concurrency limit as the fixed pool. Report simulated waits separately from real I/O.

The matrix is complete when one local command verifies all nine combinations, prints a comparison table and closes every executor.

## Technology choices

| Stage | Tools | Purpose |
| --- | --- | --- |
| Core | JDK 25, Maven Wrapper, JUnit Jupiter | Pure Java workloads, execution strategies, repeatable builds and tests |
| Web | Spring Boot, Spring MVC, REST, SSE | Control jobs over HTTP and stream progress to the browser |
| Frontend | Vue 3, TypeScript, Vite, Vue Router, Pinia, Tailwind CSS | Navigation, shared run state, selected time and styling |
| Visualization | Apache ECharts, Canvas, SVG | Live lines, heatmaps, scatter plots, bars, timelines, zoom and pipeline animations |
| Monitoring | JMX / MXBeans, Micrometer, JFR, HdrHistogram | JVM samples, counters, diagnostic events and latency distributions |
| Analysis | JMH, jcstress, JDK Mission Control, jcmd, async-profiler | Microbenchmarks, concurrency correctness and profiling |
| Persistence | PostgreSQL, JDBC, HikariCP | Run history, recovery and connection pool experiments |
| Cache | Redis | Cache stampedes, request deduplication and shared limits |
| Infrastructure | Docker Compose | Start optional dependencies locally |
| Distributed workers | RabbitMQ or Kafka | Delivery, redelivery and recovery across processes |

Keep Spring out of the execution core. Isolate JDK 25 Structured Concurrency examples in a separate build and runtime configuration with `--enable-preview`.

## Dashboard

One local UI will connect theory and executable examples to live measurements and recorded runs. Keep recent results in memory first. Add PostgreSQL for history across restarts. Prometheus and Grafana remain optional future integrations for studying production monitoring across multiple instances.

| View | Capabilities |
| --- | --- |
| Overview | JVM connection and JDK version, CPU, heap, thread counts, progress, throughput and pipeline |
| Learn | Theory, source, common mistakes and interview questions |
| Playground / Experiments | Configure, predict, start, inspect and cancel a run |
| Benchmarks | Compare strategies, pool sizes, latency and resource usage |
| Monitoring | Explore JVM, Threads, Memory, GC, Locks and Queues on a shared timeline |
| Broken Lab | Reproduce failures in isolation, inspect evidence and test fixes |
| History / Replay | Open reports and replay recorded events |
| Settings | Configure collection mode, refresh rate and history retention |

### Learning Path and Evolution of Java Concurrency

The Learn view will group lessons by level and track completed exercises and knowledge checks. The Evolution view will show what problem motivated each approach. Select a workload to compare implementations side by side, inspect their source and replay recorded runs. Keep earlier implementations available as new ones arrive.

### Metric sources

| Signal | Source |
| --- | --- |
| JVM process and system CPU | com.sun.management.OperatingSystemMXBean |
| Heap and non-heap usage | MemoryMXBean |
| Collection counts and cumulative GC time | GarbageCollectorMXBean |
| Individual GC pauses | JFR events |
| Platform thread counts, states and deadlocks | ThreadMXBean |
| Virtual threads | Runner counters and enabled JFR events |
| Lock contention | JFR and available ThreadMXBean statistics for platform threads |
| Active workers and queues | ThreadPoolExecutor, BlockingQueue and stage counters |
| Throughput and errors | Micrometer counter deltas over a time interval |
| p50, p95 and p99 latency | Micrometer timers for recent windows, HdrHistogram for per-run distributions |
| Active and idle connections, waiting callers | HikariCP metrics via Micrometer |
| Task lifecycle | Runner events with run ID, task ID, stage and elapsed time |

```text
MXBeans + JFR ───┐
Micrometer ──────┼─→ Metrics Collector ──→ SSE ──→ Vue + ECharts
Runner events ───┘           └─→ History ──→ REST ──→ Replay
```

Collect data in the JVM doing the work, including isolated child processes. Batch SSE updates, bound the buffer and mark dropped samples so a slow browser cannot block workers. Use low-cardinality tags such as strategy and stage. Keep task IDs and filenames in events.

### Collection modes

| Mode | Data | Experience |
| --- | --- | --- |
| Demo | Detailed task events and selected JVM metrics | Updates every 100–250 ms, animations and detailed replay |
| Monitoring | Interval aggregates | One-second updates and historical trends |
| Benchmark | Essential timing, results and errors | Final report without live charts or detailed replay |

Refresh cadence is independent of event timestamp precision. A short run may finish between samples, so the runner always creates a separate report. Record the mode and compare runs under equivalent conditions.

### Synchronized inspection and replay

Raise upload latency to five seconds and move the cursor to 12.450 s. Compare CPU, heap, active workers, queue occupancy, throughput and GC pauses at the same point. Select a task to see its stage and open the corresponding Java source.

Store configuration, code revision, summary, metric samples and events relative to run start. Support pause, seek, zoom and playback speed changes without executing tasks again. Show actual sample times and gaps. Aggregates alone cannot reconstruct individual events.

## Lab format

Each lab ships in a small commit with a description, runnable example, tests and findings. Follow the cycle of theory, design, implementation, code review, execution, visualization, documentation and interview practice.

| Tab | Content |
| --- | --- |
| Theory | Problem, JVM mechanics and guarantees |
| Implementation | Minimal snippet, complete class, line-by-line explanation and test link |
| Playground | Inputs, prediction, execution and cancellation |
| Visualization | Threads, tasks, queues and bottlenecks |
| Benchmarks | Conditions, charts, comparisons and limitations |
| Pitfalls | Broken version, symptoms, diagnosis, fix and rerun |
| Practical Exercise | Implement a change, run the interactive demo and verify the result with a test |
| Knowledge Check | Predict a new outcome, explain the mechanism and identify a limitation |
| Interview | Senior-level questions, alternatives and trade-offs |

**Predict → Run → Explain.** What happens to 1,000 CPU-intensive tasks on eight cores when the pool grows from 8 to 100? Record a prediction, compare it with the measurements and change one variable at a time.

### Example implementation

A future virtual thread lab will use a method like this:

```java
static <T> List<T> run(List<Callable<T>> tasks)
        throws InterruptedException, ExecutionException {
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
        var futures = tasks.stream().map(executor::submit).toList();
        var results = new ArrayList<T>();
        for (var future : futures) {
            results.add(future.get());
        }
        return results;
    }
}
```

Explore submission order versus completion order, when failures become visible and why close can wait for remaining tasks. Add cancellation and fail-fast behavior in separate labs.

Extract marked snippets from compiled project sources at build time using concept IDs. Fail the build for missing or duplicate IDs. Keep explanations in Markdown and show the implementation used by the runner.

## Media pipeline

Start with uploaded JPG/PNG batches and generated binary files. Reuse datasets across runs.

```text
Batch → read → metadata → resize / thumbnail → SHA-256 → write → task summary
```

Skip image processing for binary files. Time reads, transformations and writes independently. Start with local storage, then add controllable HTTP latency and database writes.

| Extension | Operations | Focus |
| --- | --- | --- |
| PDF, JSON, CSV | Parse, extract, compute statistics and hash | CPU, allocations and heap |
| MP4 | Metadata, thumbnails, simulated transcoding and optionally FFmpeg | Long CPU and I/O stages |
| ZIP | Bounded extraction, analysis and hashing | Work distribution and resource limits |

### Architecture and planned API

```text
Vue → REST → Job API / Benchmark API → Job Manager → Runner
                                            ↓           ↓
                                        Scheduler    Pipeline
                                                     I/O → CPU → storage
```

Start in one JVM. The Job Manager tracks state and the scheduler coordinates timeouts and retries. Compare one shared executor with separate read, CPU and write pools. Try 50 readers, 8 CPU workers, a queue of 100 and 20 concurrent writes.

| Request | Behavior |
| --- | --- |
| POST /process | Synchronous result |
| POST /jobs | Accept work and return HTTP 202 with a job ID |
| GET /jobs/{id} | State, progress, results and failures |
| GET /jobs/{id}/events | SSE batches based on collection mode |
| GET /jobs/{id}/history | Recorded samples and events for a replay interval |
| DELETE /jobs/{id} | Request cancellation and preserve the report |
| POST /benchmarks | Compare strategies on the same dataset |

Normal transitions are QUEUED → RUNNING → SUCCEEDED or FAILED. Cancellation goes through CANCELLING → CANCELLED. Test completion races, stopping submissions, draining queues and releasing resources. Add idempotency, persistence and restart recovery.

## Experiment Builder

Save, repeat and compare workloads without changing Java code. Configure file sources, sizes and counts, CPU work, latency, strategies, pools, queues, rate limits, timeouts and faults. Example of a planned database scenario:
```yaml
experiment:
  name: mixed-workload
  seed: 42
  tasks: 1000
  strategy: VIRTUAL_THREADS
  pipeline:
    - type: HTTP_REQUEST
      latencyMs: 150
    - type: IMAGE_RESIZE
      width: 1920
    - type: SHA256
      iterations: 100
    - type: DATABASE_WRITE
  concurrency:
    maxConcurrentRequests: 100
    cpuPoolSize: 8
    queueCapacity: 200
    rateLimitPerSecond: 100
  failures:
    probability: 0.05
    timeoutMs: 2000
```

- **Thread Timeline** distinguishes task stages from JVM thread states. Show CPU work, I/O, queue waits, blocking, errors and cancellation. Aggregate large runs and allow drill-down.
- **Pipeline** displays arrivals, completions, worker utilization, queue depth and capacity at each stage.
- **Live Metrics** includes completed, rejected, cancelled and failed tasks alongside CPU, heap, GC, contention, throughput and latency.
- **Compare** overlays runs, highlights configuration differences and plots throughput against pool size.

## Measurement protocol

1. Record JDK, JVM flags, OS, processor count, memory limits, seed, configuration and revision. Change one factor at a time.
2. Separate warmup and measured iterations. Rotate strategy order, repeat runs, report median and spread, and account for caching and background load.
3. Use System.nanoTime() for intervals. Record submission, start and completion to distinguish queue time, service time and end-to-end latency.
4. Report sample count and errors. Avoid conclusions from tail percentiles on small samples.
5. Check reference results and exactly one terminal state per task. Compare instrumented and minimal runs to quantify monitoring overhead.
6. Use JMH for isolated operations, the runner for whole pipelines and jcstress for Java Memory Model outcomes. Compare fixed-rate arrivals with response-driven requests to investigate coordinated omission.

| Strategy | Parameters | Elapsed | Success/s | p50 / p95 / p99 | Queue p95 | CPU | Peak heap | Errors |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| — | — | — | — | — | — | — | — | — |

Include predictions, observations, explanations, limitations and follow-up experiments. Practice explaining the findings with concrete numbers and trade-offs.

## Curriculum

Follow the evolution of Java concurrency from classic threads to modern task lifetimes. Each level pairs a **Learning Track** question with a **Project Track** deliverable. Use JDK 25 throughout. The Java versions identify milestones in the API, and the exercises group related ideas even when they appeared in different releases.

| Level | Learning Track | Project Track |
| --- | --- | --- |
| 0 | When can work overlap? | Trace the sequential CLI through generation, execution and reporting |
| 1 | How do threads start, coordinate and stop? | Process files manually, count progress and build a task queue |
| 2 | When can another thread safely see a change? | Publish job state safely and finish a teaching thread pool |
| 3 | Which responsibilities can the JDK take over? | Compare the manual pool with the current executor and a configurable pool |
| 4 | How can workers share uneven CPU work? | Split a batch recursively and measure work stealing |
| 5 | How do dependent stages compose? | Build an asynchronous media pipeline |
| 6 | How do we scale blocking I/O and manage related tasks? | Compare virtual threads and structured job lifetimes |
| 7 | What happens when demand exceeds capacity? | Bound the pipeline and handle failures |
| 8 | Which resource limits throughput? | Correlate dashboard metrics with JVM profiles |
| 9 | What changes when workers run in different processes? | Recover jobs and prevent duplicate effects |

### Level 0 — Execution fundamentals

- [ ] Draw the JVM process, its threads, per-thread stacks, shared heap and the data shared by tasks.
- [ ] Distinguish concurrency from parallelism. Relate CPU cores, logical processors, OS scheduling, context switches and CPU caches to observed execution.
- [ ] Trace one generated input from the CLI to its digest. Separate CPU work from simulated I/O and predict which intervals could overlap.

### Level 1 — Classic threads and monitors (Java 1.0–1.4)

- [ ] Create a platform thread with Thread and Runnable. Log the caller and worker names to compare run() with start().
- [ ] Process one input per thread. Use sleep() to model waiting and join() to wait for the batch. Test interruption and explain why priorities cannot guarantee execution order.
- [ ] Compare daemon and non-daemon threads at JVM shutdown in a child process.
- [ ] Reproduce NEW, RUNNABLE, BLOCKED, WAITING, TIMED_WAITING and TERMINATED.
- [ ] Measure platform thread creation time and memory per task.
- [ ] Demonstrate lost updates with concurrent increments.
- [ ] Measure monitor contention and synchronized critical section length.
- [ ] Protect a shared progress counter with synchronized. Reproduce a deadlock in isolation and fix the lock order.
- [ ] Build a bounded producer–consumer queue with wait(), notify() and notifyAll(). Recheck conditions in a loop and test both full and empty queues.

### Level 2 — Java Memory Model

- [ ] Compare visibility of a shared stop flag with atomicity of count++ using volatile.
- [ ] Explore happens-before, safe publication and reordering under the Java Memory Model.
- [ ] Separate visibility, atomicity and ordering. Explain how memory barriers relate to JVM implementations of these guarantees.
- [ ] Publish immutable job snapshots. Review double-checked locking with and without a volatile reference.
- [ ] Use the Level 1 queue to build a small teaching pool with reusable workers. Test shutdown, interruption, worker failure and rejection after shutdown.

### Level 3 — Executors and coordination (Java 5+)

- [ ] Compare the teaching pool with Executor, ExecutorService and the existing Execution.fixedPool implementation. Explain why submitting all tasks before calling get() matters.
- [ ] Compare Runnable, Callable, Future and ExecutorService results, failures and shutdown.
- [ ] Tune fixed pools and examine uncontrolled cached pool growth.
- [ ] Vary ThreadPoolExecutor core size, maximum size, keep-alive and queue capacity.
- [ ] Compare Abort, CallerRuns, Discard and DiscardOldest rejection policies.
- [ ] Compare ScheduledExecutorService fixed rate and fixed delay with slow operations.
- [ ] Test Future.cancel(true), Thread.interrupt(), InterruptedException handling and polling in CPU loops.
- [ ] Compare fair and unfair ReentrantLock wait times and throughput.
- [ ] Limit concurrent requests with Semaphore and verify permit recovery after failures.
- [ ] Model producer–consumer imbalance with BlockingQueue.
- [ ] Test compound operations and atomic updates with ConcurrentHashMap.
- [ ] Measure CopyOnWriteArrayList write cost across read/write ratios.
- [ ] Show ThreadLocal isolation, stale state on reused threads and cleanup.
- [ ] Coordinate worker startup with CountDownLatch and repeated phases with CyclicBarrier.
- [ ] Replace the synchronized counter with AtomicInteger and explain compare-and-set (CAS).

### Level 4 — Fork/Join (Java 7)

- [ ] Explore recursive decomposition and work stealing with ForkJoinPool.
- [ ] Coordinate starts, repeated barriers and dynamic participants with CountDownLatch, CyclicBarrier and Phaser.
- [ ] Use RecursiveTask to aggregate results and RecursiveAction for independent transformations. Tune the split threshold on uneven batches and compare with the fixed pool.

### Level 5 — Functional and asynchronous concurrency (Java 8+)

- [ ] Show parallel stream interference in the common pool.
- [ ] Compose CompletableFuture stages with thenApply, thenCompose, allOf and anyOf. Test fan-out, fan-in and failures with explicit executors.
- [ ] Compare AtomicInteger, CAS and LongAdder under contention and explain concurrent reads.
- [ ] Compare ReadWriteLock and StampedLock under read-heavy load, including optimistic validation.
- [ ] Build a read → transform → write pipeline with dedicated executors. Trace which thread handles each continuation, failure and recovery.
- [ ] Explore reactive programming fundamentals through demand, subscription, cancellation and a slow consumer.

### Level 6 — Modern concurrency (Java 21–25)

- [ ] Compare virtual threads on blocking I/O and CPU workloads. Inspect carrier scheduling.
- [ ] Inspect pinning with JFR for the selected JDK. Ordinary blocking inside synchronized is no longer a reliable pinning example on JDK 25.
- [ ] Trace Project Loom mounting and unmounting on carrier threads. Migrate blocking tasks from pooled platform threads to a virtual thread per task while retaining downstream limits.
- [ ] Explore structured task lifetimes, failure propagation and sibling cancellation.
- [ ] Compare Scoped Values with ThreadLocal for request context.
- [ ] Use Structured Concurrency (preview in JDK 25) to tie parallel subtasks to a single job. Compare failure and timeout behavior with CompletableFuture.

### Level 7 — Production scenarios

- [ ] Compare blocking and rejection as bounded queues fill under backpressure.
- [ ] Send 1,000 requests to a service limited to 20 requests per second. Control concurrency separately.
- [ ] Isolate slow dependencies with bulkheads and observe circuit breaker recovery.
- [ ] Compare synchronized retries with bounded exponential backoff, jitter and timeouts.
- [ ] Test graceful shutdown, deadlines and recovery.
- [ ] Run 10,000 virtual threads against 10 PostgreSQL connections to study starvation.
- [ ] Reproduce a cache stampede and coalesce duplicate requests with singleflight.
- [ ] Propagate cancellation through a job and make retries idempotent. Verify that a repeated request cannot publish a second result.

### Level 8 — JVM internals and performance

- [ ] Measure context switching, thread allocation, memory footprint and CPU saturation.
- [ ] Change data layout to investigate cache locality and false sharing.
- [ ] Diagnose lock contention, allocations and GC with JFR, Mission Control, jcmd thread dumps and async-profiler flame graphs.
- [ ] Apply Amdahl’s law to estimate speedup limits from the serial fraction.
- [ ] Use Little’s law to relate average in-flight work, throughput and time in a stable system.
- [ ] Locate saturation, compare throughput and latency, and check for coordinated omission.
- [ ] Separate JIT warmup from steady-state measurements with JMH. Investigate memory model outcomes with jcstress and correlate recorded dashboard events with a JVM profile.

### Level 9 — Distributed concurrency

- [ ] Move jobs through a message queue to multiple worker processes. Stop a worker between storing a result and acknowledging delivery.
- [ ] Compare at-least-once delivery with exactly-once semantics. Identify the transaction boundary and verify idempotent writes after redelivery.
- [ ] Compare optimistic and pessimistic locking under different database isolation levels when workers claim the same job.
- [ ] Test distributed lock expiry and stale writes. Coordinate a shared rate limit across workers and measure total throughput.

## Broken Playground

Provide a prediction, reproducer, broken code, diagnostic evidence, fix and rerun for each scenario. Isolate potentially hanging or resource-intensive experiments in child JVMs with heap, task and thread limits. The parent enforces a deadline, collects diagnostics and stops stalled children.

| Failure | Experiment |
| --- | --- |
| Deadlock | Acquire two locks in opposite order, coordinate with a barrier, inspect a thread dump and enforce lock ordering |
| Livelock and starvation | Distinguish activity without progress from one task waiting indefinitely |
| Race condition | Coordinate increments and compare with an atomic counter |
| Nested executor deadlock | Block every worker waiting for subtasks in the same pool |
| Pool exhaustion | Saturate workers with slow I/O and measure unrelated requests |
| Unbounded concurrency or queues | Exceed service capacity until a controlled safety threshold |
| ThreadLocal leak | Observe stale context on a reused worker and clean up in finally |
| Oversized CPU pool | Compare 1, 8 and 100 workers on 1,000 tasks |
| Small queue | Set capacity to 10 and compare rejection policies |
| Slow writes | Delay uploads by five seconds and locate the backlog |
| Cancellation | Cancel a batch of 1,000 files and verify resource release |
| Partial failure | Fail file 347 and compare retry, skip and fail-fast |

## Roadmap

1. [x] **Core and baseline.** Maven Wrapper, JUnit, repeatable inputs, task results, sequential execution, fixed pool, Callable and Future.
2. [ ] **Classic threads and shared state.** Trace the sequential path, add a platform thread per task, build a monitor queue and a manual pool, then compare it with ExecutorService and ThreadPoolExecutor.
3. [ ] **CPU vs I/O.** Expand the CLI to three workload profiles, detailed metrics, correctness tests and scaling charts.
4. [ ] **Fork/Join.** Compare recursive CPU work with the fixed pool and parallel streams.
5. [ ] **Asynchronous pipeline.** CompletableFuture, dedicated executors, synchronous processing, background jobs, timeouts, progress, errors and cancellation.
6. [ ] **Virtual threads and web demo.** Complete the 3 × 3 matrix. Add JPG/PNG, Spring Boot, Vue, ECharts, SSE, source views, predictions, comparisons, Overview and three collection modes.
7. [ ] **Structured concurrency.** Compare task lifetimes, failure propagation and context sharing.
8. [ ] **Load control.** Bounded queues, backpressure, rate limiting, Experiment Builder and Broken Playground. Add synchronized charts, source navigation, PostgreSQL history, replay after restart and Redis cache experiments.
9. [ ] **JVM analysis.** Add profiling exercises, the Learning Path and the Evolution comparison view. Keep all earlier strategies runnable.
10. [ ] **Distributed workers.** API → queue → worker processes → storage. Verify redelivery, idempotency, worker failure and recovery. Include database isolation, distributed locking and rate limits.

Each stage adds relevant labs, tests, documentation, interview questions and measured findings.

### Planned layout

```text
thread-lab/
├── backend/
│   ├── lab-core/          # Execution contracts and strategies
│   ├── lab-workloads/     # Generated inputs and media operations
│   ├── lab-runner/        # CLI, measurements and reports
│   ├── lab-strategies/    # Advanced execution strategies
│   ├── lab-experiments/   # Scenarios and teaching examples
│   ├── lab-monitoring/    # MXBeans, Micrometer and JFR
│   ├── lab-benchmarks/    # JMH and jcstress
│   └── lab-api/           # Spring Boot, REST and SSE
├── frontend/              # Vue, TypeScript and ECharts
├── infrastructure/
│   └── docker-compose.yml
├── docs/
│   ├── concepts/
│   ├── experiments/
│   └── architecture/
└── README.md
```
