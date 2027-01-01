# ThreadLab — Interactive Java Concurrency Laboratory

[Open ThreadLab](https://thread-lab.pages.dev/) · [Run the live demo](https://thread-lab.pages.dev/#/playground) · [API status](https://thread-lab-api.onrender.com/api/status)

ThreadLab is an interactive Java concurrency course built around one practical problem. How can a batch media processor finish sooner while producing the same result for every file? [The Project](https://thread-lab.pages.dev/#/project) traces a request through Vue, Spring Boot and the Java runner, compares execution strategies and connects each level to the evolving application.

## Motivation

More workers can overlap blocking waits, compete for CPU time or spend their time waiting for a lock. ThreadLab lets you change one variable and inspect the result. First verify every input, then compare the time spent running sequentially and with a fixed pool. Use the lesson experiments to explain the behavior you observe.

Images make these trade-offs concrete. Uploading bytes uses the network, hashing them uses CPU time and a simulated delay lets you vary blocking independently. The browser displays worker timelines and the backend verifies every SHA-256 result. Timings describe this run on a shared JVM. Repeat the experiment before drawing performance conclusions.

**Available now:** five Level 0 lessons, all twelve [Level 1 lessons](#level-1--classic-threads-and-monitors-java-1014), nine [Java Memory Model lessons](#level-2--java-memory-model) and the live Playground. Start with the [execution fundamentals guide](https://thread-lab.pages.dev/#/level/0/theory) or try the [two-slot queue](https://thread-lab.pages.dev/#/learn/producer-consumer). The Spring Boot API launches a [separate JVM per experiment](#experiment-isolation). The CLI uses the same Java workloads. The [Experiment Builder](https://thread-lab.pages.dev/#/playground) compares CPU-heavy, I/O-heavy and Mixed workloads on generated data or uploaded JPG/PNG batches. Image transformations, persistent storage, the monitoring dashboard and virtual thread experiments are planned.

[Experiment Builder](#experiment-builder) · [Roadmap](#roadmap) · [Web lessons](#web-lessons) · [Deployment](#deployment) · [Quick start](#quick-start) · [First experiment](#first-experiment) · [Dashboard](#dashboard) · [Curriculum](#curriculum)

**Learning path.** Start at [Level 0](#level-0--execution-fundamentals) with the sequential run. Build up to the existing fixed pool at Level 3. The [roadmap](#roadmap) tracks shipped software separately from learning progress.

## Quick start

### Web course

Use Node.js 22.12+ or a newer supported release and npm. Run from the repository root:

```sh
cd frontend
npm ci
npm run dev
```

Open the local URL printed by Vite. The home page links to **Learn** and **Live demo**. The theory diagrams run locally. The Level 0 Live Demo tabs share the Playground batch experiment. Lesson 0.1 also includes a slowed illustration. Lessons 1.1–1.12 and 2.1–2.9 replay observations from a Java process. The Playground shows estimated waits offline and runs real Java when the API is available. Completion, theme and the last lesson stay in local browser storage.

Run `npm test` to validate lesson metadata, Markdown and Java references. Run `npm run build` to run these checks, type-check Vue and build `frontend/dist`. Build from a full checkout because the frontend imports sibling content and Java sources.

### Live demo

Keep Vite running. In a second terminal at the repository root, activate JDK 25 as described below, then run:

```sh
./mvnw verify
java -jar backend/lab-api/target/thread-lab-api.jar
```

Open **Playground** and choose **Run Java**. Try eight tasks, four workers and a 100 ms wait. Compare the estimated 800 ms and 200 ms waits with the measured durations. Open **Task details** for worker names, timestamps and the first digest. The timeline aligns both strategies at zero even though they run one after the other. The bars distinguish simulated waits from the compute interval. JVM timings exclude browser/network time and include instrumentation overhead.

Vite proxies `/api` to Spring Boot at `127.0.0.1:8787` during development. The production build and preview use `VITE_API_ORIGIN` from `frontend/.env.production`. Generated Data sends numeric parameters and uses seed 42. Upload Files sends one multipart request per run. Lessons 1.1–1.12 and 2.1–2.9 send an empty JSON object. All demos invoke prebuilt Java methods. No Java source is submitted.

| Request | Behavior |
| --- | --- |
| GET /api/status | JVM feature version and active run count |
| POST /api/runs | JSON body such as `{"tasks":8,"workers":4,"waitMs":100}`. Returns an SSE stream over the POST response |
| POST /api/runs/images?workers=4&waitMs=100 | Multipart body with repeated `files` fields. Same SSE protocol as generated data. |
| POST /api/experiments/run-vs-start | Send `{}` as JSON. Receive the run ID, five thread observations and a terminal event over SSE |
| POST /api/experiments/thread-lifecycle | Send `{}` as JSON. Receive one start event, six worker snapshots and a terminal event over SSE |
| POST /api/experiments/sleep-and-join | Send `{}` as JSON. Receive one start event, six worker timing records and a terminal event over SSE |
| POST /api/experiments/{slug} | Lessons 1.4–1.12 and 2.1–2.9 accept `{}` and stream a start event, ordered observations and a terminal event. Unknown slugs return 404. |
| DELETE /api/runs/{id} | Request interruption using the UUID from the start event |

**Server-Sent Events (SSE)** let the server send multiple events in one HTTP response. The Vue client reads the POST response with Fetch and decodes each JSON `data:` line, even across network chunks. Unlike a bidirectional WebSocket, this stream carries messages only from the JVM to the browser. Cancellation uses a separate DELETE request. All demos share the same concurrency, rate and timeout limits.

The Playground stream reports start, phase, task completion and timing. It ends with verified, cancelled or failed. Playground verification compares all task IDs and SHA-256 digests. The API accepts 1–24 generated tasks or 1–8 images, 1–8 workers and the [profile-specific wait and intensity ranges](#experiment-builder). Invalid settings return HTTP 400. A third simultaneous run returns HTTP 429. Each API instance allows 30 POST requests per rolling minute. A known Content-Length is required. JSON bodies are limited to 1 KiB. The image endpoint allows 4,160 KiB including multipart framing. Streams time out after 30 seconds.

### Try an image batch

1. Open the standalone [Playground](https://thread-lab.pages.dev/#/playground) and switch from **Generated Data** to **Upload Files**. The embedded Level 0 labs keep generated inputs for repeatable exercises.
2. Drop or select up to eight nonempty JPEG or PNG files, at most 1 MiB each and 4 MiB combined. Selection stays in your browser until **Run Java**. Use non-sensitive images. The original bytes can contain location or other metadata. The UI substitutes numbered names for local filenames.
3. Select the workload profile, worker count and applicable intensity or wait settings. **Run Java** uploads the batch once. The application checks container headers, dimensions and end markers without decoding pixels. These checks do not guarantee a fully decodable image. Invalid batches fail before measurement. Oversized requests return 413.
4. Compare the two phase timings and inspect each digest. Every profile hashes the original bytes. Extra CPU rounds produce a separate result that is checked independently. Neither upload nor input validation is timed. Both strategies use the same byte arrays. The final event includes `digests` in input order, regardless of completion order.
5. Change one setting and rerun to send the selected files again. **Clear files** clears the selection. The application provides no download, file archive or persistent dataset. Run the local stack if the images should stay on your machine.

With Spring Boot running locally, substitute paths to your own test files.

```sh
curl -N -F 'files=@first.jpg' -F 'files=@second.png' \
  'http://127.0.0.1:8787/api/runs/images?workers=2&waitMs=100'
```

### Java CLI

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

The extended CLI syntax is `tasks workers waitMs profile intensity sizeKiB`. The three-argument form keeps the original generated I/O experiment. CLI batches allow 1–100,000 tasks, 1–256 workers, 1–128 KiB per task and up to 128 MiB of generated inputs in total. Allow additional heap for task and result objects. CLI waits can reach 60,000 ms. Use zero for CPU, at least two for Mixed and zero or more for IO. Keep large runs local.

```sh
java -jar backend/lab-runner/target/thread-lab.jar 20 4 100 IO 0 8
java -jar backend/lab-runner/target/thread-lab.jar 20 4 0 CPU 8 8
java -jar backend/lab-runner/target/thread-lab.jar 20 4 100 MIXED 8 8
```

## First experiment

**Prediction.** For 20 tasks that each wait 200 ms, sequential execution spends about four seconds waiting. Four workers can overlap the waits in five waves. Predict what happens with one worker, eight workers, or zero wait, then run each configuration.

The runner generates repeatable inputs from a fixed seed before timing. In the default I/O profile each task waits, computes a SHA-256 digest and returns its ID and digest. The sequential run supplies the reference. The fixed pool submits all tasks before collecting futures. Compare elapsed time, successful tasks per second and output equality. Any mismatch or task failure fails the run. The timings include executor setup and shutdown. This is a demonstration, not a calibrated benchmark.

Read the code in execution order:

1. [FirstExperiment](backend/lab-runner/src/main/java/dev/threadlab/runner/FirstExperiment.java) selects parameters, times each run and checks the output.
2. [Workloads](backend/lab-workloads/src/main/java/dev/threadlab/workloads/Workloads.java) generates independent, repeatable tasks.
3. [Execution](backend/lab-core/src/main/java/dev/threadlab/core/Execution.java) runs the same callables sequentially or on a fixed pool.

### Comparison matrix

All three profiles run sequentially and on a fixed platform pool today. The third strategy will use a virtual thread per task. Automatic sweeps are planned. Keep both the sequential reference and every previous implementation runnable.

| Workload | Work per task | Question |
| --- | --- | --- |
| I/O-heavy | Simulate a wait with Thread.sleep, then replace it with local HTTP or file I/O | How much waiting time can overlap? |
| CPU-heavy | Repeat SHA-256 over a generated buffer and consume the result | Where does adding workers stop helping? |
| Mixed | Simulate read and write waits around real hash computations | How much of each task is spent waiting? |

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

## Web lessons

The website aims to teach the complete course in English. A visitor should be able to follow a lesson, make a prediction, run an experiment and check their reasoning without opening a chat or installing Java.

### Level guides and assessments

Start with **Read level theory** on the home page or **Level theory** in the course menu. Use **In this chapter** to jump to a topic. The models are browser simulations that work without Spring Boot. Use a lesson’s **Live Demo** tab to run Java and compare the observations with the theory.

| Guide | Interactive model | Self-check |
| --- | --- | --- |
| [0 · Execution Fundamentals](https://thread-lab.pages.dev/#/level/0/theory) | Change CPU capacity and I/O delay. Compare elapsed ticks and simultaneous execution for two jobs. | [Level 0 assessment](https://thread-lab.pages.dev/#/level/0/assessment) |
| [1 · Classic Threads](https://thread-lab.pages.dev/#/level/1/theory) | Step through a queue handoff. Track the owner, wait set and consumer around notification and reacquisition. | [Level 1 assessment](https://thread-lab.pages.dev/#/level/1/assessment) |
| [2 · Java Memory Model](https://thread-lab.pages.dev/#/level/2/theory) | Change flag semantics and the order of writes. Decide whether a reader that sees true must see 42. | [Level 2 assessment](https://thread-lab.pages.dev/#/level/2/assessment) |

Each assessment has five questions, feedback, review links and unlimited retries. Scores last only while the assessment is open. Taking an assessment is optional. Only **Mark complete** changes lesson progress.

The first five lessons are **0.1 Process vs Thread**, **0.2 Stack vs Heap**, **0.3 Concurrency vs Parallelism**, **0.4 CPU and the OS Scheduler**, and **0.5 CPU-bound vs I/O-bound**. Later lessons follow the [curriculum](#curriculum).

Each lesson pairs theory with an interactive visualization, syntax-highlighted Java, an output prediction, a practical exercise, common mistakes, a repeatable quiz with explanations, interview questions and a summary. The Code tab links to the running experiment. Source highlighting tied to individual execution events is planned. Label browser simulations, recorded replays and live JVM results distinctly.

Store content in Git under `content/levels/<level>/`. Use a level manifest to order lessons, Markdown for explanations, exercises and interview prompts, and JSON for metadata and questions. Small lessons can share one Markdown file across sections. Render these files through a common Vue template. Reference real Java classes by source path and fail the build if a source is missing. Keep completion and the last lesson in the browser initially. Support previous/next navigation and quiz retries.

### Lesson 1.1 walkthrough

1. Open [Thread and Runnable](https://thread-lab.pages.dev/#/learn/run-vs-start/demo) in **Live Demo**. Predict which thread runs each call and choose **Run Java**.
2. Follow the two lanes. **Pause**, **Step** and **Replay** inspect the same five observations. The spacing represents event order. It does not measure elapsed time or CPU usage. **Run again** starts a new JVM experiment.
3. Compare the thread IDs. The caller runs the first task directly. The worker stays `NEW` until `start()` schedules it. The second task runs on `worker-1`. After `join()`, the caller sees `TERMINATED`.
4. Read the **Code** tab, try the local changes under **Practice**, retry the **Quiz** and compare your answer in **Interview**. The **Theory** tab covers the JVM mechanics, common mistakes and modern alternatives.

Run the [same source](backend/lab-experiments/src/main/java/dev/threadlab/experiments/RunVsStart.java) from the repository root with JDK 25:

```sh
java backend/lab-experiments/src/main/java/dev/threadlab/experiments/RunVsStart.java
```

Both the CLI and the web worker call the example from their own `main` thread. Names and IDs can vary between runs. The example uses a platform thread because calling `run()` directly on a virtual thread does nothing.

### Lesson 1.2 walkthrough

Open [Thread Lifecycle](https://thread-lab.pages.dev/#/learn/thread-lifecycle/demo). Predict what happens when the worker tries to enter a monitor held by the observer, then choose **Run Java**. Follow the same worker ID through all six [Java thread states](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/lang/Thread.State.html).

| Snapshot | What the JVM observed | What allows progress |
| --- | --- | --- |
| NEW | The worker exists but has not started | The observer calls `start()` |
| RUNNABLE | The worker samples itself inside its task | The scheduler lets it continue |
| BLOCKED | The worker tries to enter a synchronized block | The observer releases the monitor |
| WAITING | The worker parks in `resume.await()` | The observer opens the first latch |
| TIMED_WAITING | The worker parks in a timed wait on a second latch | The observer opens the latch before its deadline |
| TERMINATED | The task has returned and the worker has stopped | Another run creates a new thread |

Select a snapshot to pause on its explanation. **Step**, **Resume** and **Replay** reuse the recording. The six samples show one controlled execution. A real thread can revisit RUNNABLE between samples and skip some states entirely. The spacing on screen does not represent wall-clock time.

Run [ThreadLifecycle.java](backend/lab-experiments/src/main/java/dev/threadlab/experiments/ThreadLifecycle.java) with JDK 25 or inspect the raw stream from a local API:

```sh
java backend/lab-experiments/src/main/java/dev/threadlab/experiments/ThreadLifecycle.java
curl -N -H 'Content-Type: application/json' -d '{}' http://127.0.0.1:8787/api/experiments/thread-lifecycle
```

The observer checks `getState()` with bounded waits. A missed sample fails the run. Cancellation interrupts the worker and releases both gates. The backend tests check all six states across 30 runs, worker cleanup on interruption and the HTTP event sequence.

### Lesson 1.3 walkthrough

Open [Sleep and Join](https://thread-lab.pages.dev/#/learn/sleep-and-join/demo). Each batch starts three fresh platform threads. The workers call `Thread.sleep()` for 300, 200 and 100 ms respectively. Predict which strategy allows overlap, then choose **Run Java**.

| Strategy | Caller behavior | Expected elapsed time |
| --- | --- | --- |
| Join immediately | Start one worker and join it before starting the next | About 600 ms, the sum of the waits |
| Start all first | Launch all workers and then join them in launch order | About 300 ms if the waits overlap fully |

The JVM runs the batches in sequence. The replay aligns their start times on one scale and slows playback by a factor of eight. Drag to 150 ms or use **+50 ms** to inspect the green sleep intervals and purple join intervals. Compare the number of sleeping workers. Open **Measured intervals** to see how little time the caller can spend joining a worker that has already finished. **Replay** uses the existing data. **Run again** requests a fresh comparison.

The [Java experiment](backend/lab-experiments/src/main/java/dev/threadlab/experiments/SleepAndJoin.java) measures elapsed time with `System.nanoTime()`. Intervals include scheduling and measurement overhead. The bars show time around method calls, not continuous samples of thread state. Tests check launch and completion order without requiring a particular speedup. Interrupting the caller triggers cleanup of remaining workers.

Run the same example directly with JDK 25 or inspect SSE from the local API:

```sh
java backend/lab-experiments/src/main/java/dev/threadlab/experiments/SleepAndJoin.java
curl -N -H 'Content-Type: application/json' -d '{}' http://127.0.0.1:8787/api/experiments/sleep-and-join
```

### Lessons 1.4–1.12

In **Live Demo**, choose a prediction, then select **Run Java**. The API runs a fixed experiment. After a complete response, the browser replays the recorded events in order. The spacing between steps is illustrative. Use the numbered controls to inspect a step, or expand **JVM observations** for the full trace. **Replay** stays local. **Run again** starts a fresh experiment.

| Lesson | Experiment slug | What to inspect |
| --- | --- | --- |
| [1.4 Interruption](https://thread-lab.pages.dev/#/learn/interruption) | `interruption` | Follow the flag before sleep, in the exception handler and after restoring and clearing it. |
| [1.5 Daemon threads](https://thread-lab.pages.dev/#/learn/daemon-threads) | `daemon-threads` | Compare the final output markers from two child JVMs. |
| [1.6 Priorities and scheduling](https://thread-lab.pages.dev/#/learn/thread-priorities) | `thread-priorities` | Compare checkpoint arrival order across three rounds. Priority cannot guarantee order. |
| [1.7 One thread per task](https://thread-lab.pages.dev/#/learn/thread-per-task) | `thread-per-task` | Match four generated inputs with worker IDs and digest prefixes. Creation and startup times include instrumentation. The optional caller allocation estimate excludes native stacks and worker allocations. |
| [1.8 Race conditions](https://thread-lab.pages.dev/#/learn/race-conditions) | `race-conditions` | Force both reads before either write to reproduce a lost update. The gates demonstrate one interleaving rather than its frequency. |
| [1.9 Synchronized and monitors](https://thread-lab.pages.dev/#/learn/synchronized) | `synchronized` | Compare the two protected read/write pairs against Lesson 1.8. |
| [1.10 Lock contention](https://thread-lab.pages.dev/#/learn/lock-contention) | `lock-contention` | Compare wait, hold and batch times with a 60 ms delay inside and outside the monitor. |
| [1.11 Deadlocks](https://thread-lab.pages.dev/#/learn/deadlocks) | `deadlocks` | Inspect a JVM-confirmed two-monitor cycle and a second run with consistent lock order. |
| [1.12 Producer–consumer queue](https://thread-lab.pages.dev/#/learn/producer-consumer) | `producer-consumer` | Trace four items through two FIFO slots. Check both wait conditions, item order and final occupancy. |

### Lessons 2.1–2.9

Each lesson includes a prediction, a live JVM run, a step-by-step visualization, Java source, an exercise, a quiz and an interview question. [Read the lesson files](content/levels/02-java-memory-model) or start with the [stop flag](https://thread-lab.pages.dev/#/learn/stop-flag).

| Lesson | CLI and API slug | What to look for |
| --- | --- | --- |
| [2.1 Visibility and the stop flag](https://thread-lab.pages.dev/#/learn/stop-flag) | `stop-flag` | Compare two bounded polls and distinguish a missed observation from a visibility guarantee. |
| [2.2 Volatile vs atomic increments](https://thread-lab.pages.dev/#/learn/volatile-counter) | `volatile-counter` | Force two reads of zero and compare the lost update with two atomic increments. |
| [2.3 Happens-before](https://thread-lab.pages.dev/#/learn/happens-before) | `happens-before` | Follow a plain input through start and a result through successful join. |
| [2.4 Reordering and store buffering](https://thread-lab.pages.dev/#/learn/store-buffering) | `store-buffering` | Compare four read pairs over 1,000 trials per mode. Explain why volatile forbids two zeros. |
| [2.5 Release, acquire and memory barriers](https://thread-lab.pages.dev/#/learn/release-acquire) | `release-acquire` | Trace a plain payload through a VarHandle release and matching acquire. |
| [2.6 Publishing immutable snapshots](https://thread-lab.pages.dev/#/learn/safe-publication) | `safe-publication` | Keep a stable job version while a writer edits a list and publishes a replacement. |
| [2.7 Double-checked locking](https://thread-lab.pages.dev/#/learn/double-checked-locking) | `double-checked-locking` | Compare constructor count and two caller observations with and without volatile publication. |
| [2.8 Building a worker pool](https://thread-lab.pages.dev/#/learn/worker-pool) | `worker-pool` | Reuse the Lesson 1.12 queue with two workers. Close admission, reject a fifth job and drain accepted tasks. |
| [2.9 Failure, interruption and shutdown](https://thread-lab.pages.dev/#/learn/pool-shutdown) | `pool-shutdown` | Recover from a task exception, interrupt active work, discard a pending job and join the worker. |

**Reading the traces.** A replay shows observations or a protocol reconstructed after join. It cannot show CPU instructions. Polling has a finite budget. A limit can mean that the writer ran too late. The store-buffering chart aggregates trials outside the measured accesses. A missing pair may still be legal. The plain double-checked initializer can appear to work on every run. Use the ordering argument to evaluate it. The [tests](backend/lab-experiments/src/test/java/dev/threadlab/experiments/MemoryLabsTest.java) check invariants without requiring a rare outcome.

**Teaching pool.** [BoundedBuffer](backend/lab-experiments/src/main/java/dev/threadlab/experiments/BoundedBuffer.java) uses guarded waits and wakes all waiters on state changes. [TeachingPool](backend/lab-experiments/src/main/java/dev/threadlab/experiments/TeachingPool.java) rejects submissions to a full or closed queue. It handles task runtime exceptions but does not replace failed workers. Immediate shutdown depends on cooperative interruption. Level 3 will compare the lifecycle with JDK executors.

### Running a scenario

Use any slug from either table in a POSIX shell or WSL with JDK 25.

```sh
./mvnw -pl backend/lab-experiments -am compile
java -cp backend/lab-experiments/target/classes:backend/lab-workloads/target/classes dev.threadlab.experiments.ClassicLabs store-buffering
curl -N -H 'Content-Type: application/json' -d '{}' http://127.0.0.1:8787/api/experiments/store-buffering
```

The last command needs the API running. The [scenario registry](backend/lab-experiments/src/main/java/dev/threadlab/experiments/ClassicLabs.java) accepts only the listed names. Each observation carries an actor, action, value, explanation and numeric amount for charts. Java tests verify ordering, cancellation behavior in the earlier labs, both queue boundaries, input digests, lock ownership and successful completion. No test assumes a fixed winner or speedup.

### Experiment isolation

Spring Boot owns the HTTP API, validates settings and image headers, limits admission, assigns run IDs and streams events. Each accepted Playground or live lesson run gets a fresh **Java 25 worker process**. The worker classpath contains only `lab-core`, `lab-workloads` and `lab-experiments`. The local CLI already runs in a standalone JVM. Browser-only diagrams do not start workers.

```text
Browser → Spring Boot API → ProcessBuilder → ExperimentWorker
             ↑                    stdin → settings and optional image bytes
             └── event pipe ← stdout  ← observations, timings and results
Browser ← SSE from the API
```

- [WorkerClasspath](backend/lab-api/src/main/java/dev/threadlab/api/WorkerClasspath.java) uses compiled classes during development. The packaged API extracts the three bundled JARs into a private temporary directory once, then removes them on normal shutdown. The container needs writable temporary storage and permission to launch Java.
- [WorkerProcess](backend/lab-api/src/main/java/dev/threadlab/api/WorkerProcess.java) calls the current Java installation directly with a fixed main class, a cleared environment, Serial GC, an 8 MiB initial heap, a 32 MiB maximum heap and `-XX:ActiveProcessorCount=2`. The last flag sets the JVM's processor count for sizing decisions. It does not reserve cores or enforce an OS quota.
- [ExperimentWorker](backend/lab-experiments/src/main/java/dev/threadlab/experiments/ExperimentWorker.java) accepts predefined lesson names or a bounded batch. Files travel through standard input with length prefixes. No user code, JVM flags, commands or file paths are accepted. [EventPipe](backend/lab-experiments/src/main/java/dev/threadlab/experiments/EventPipe.java) carries a fixed set of binary messages. The API forwards observations and reports verification only after a successful process exit.
- The first SSE event includes `id`, `java` and `workerPid`. Compare the PID displayed in Playground across runs. Use the UUID for cancellation. Operating systems can eventually reuse PIDs.
- Two runs can execute concurrently. A DELETE, detected stream disconnect, API shutdown or 28-second deadline stops the worker. The supervisor allows 750 ms for shutdown before forcing termination. A 30-second watchdog also runs inside the worker. Lessons 1.5 and 1.11 each launch their own short-lived probe JVMs, one at a time, with a 24 MiB heap limit and six-second timeout per probe.
- A standalone worker separates heap, thread and GC activity from Spring. Workers still compete for host resources. Process isolation is not a security sandbox. The API only runs bundled examples. The heap limits exclude native memory and thread stacks.

**Measurement boundaries.** Both Playground phases use the same inputs and worker JVM. Upload, header validation, worker startup, pipe transfer of inputs and task preparation happen before timing. Each phase includes Java execution, instrumentation and scheduling. The pool phase includes creation and shutdown. The sequential phase runs first, so class loading and JIT warmup can affect comparisons. Use repeated runs and dedicated benchmarks for performance claims.

### Progress and authoring

**Mark complete** toggles a local flag for the lesson slug, such as `run-vs-start=done`. Progress counts published lessons in each level. Browser `localStorage` also holds `last-lesson` and `theme`. Settings are specific to this site and browser profile. Clearing site data removes them. Quiz choices and JVM traces last only while the view is open. There is no account or cross-device sync.

For the next lesson, add the Markdown and metadata to the level manifest. Register new levels in `frontend/src/course.ts`. The course imports Java experiment files automatically. Add each new scenario to the registry and extend the content checks. Keep teaching scenarios in `lab-experiments`, independent of Spring. Add a bounded API adapter for each new live scenario. Reuse the shared SSE reader and the two-lane `ThreadTrace` component where appropriate. Keep theory, code, practice and quizzes usable when the API is asleep.

## Deployment

The Vue application is hosted on [Cloudflare Pages](https://thread-lab.pages.dev/). The Spring Boot API runs in a Java 25 container on [Render](https://thread-lab-api.onrender.com/api/status) in Frankfurt. A cold start may delay the first experiment. Lessons, quizzes and wait estimates remain available without the API. Runs are transient. PostgreSQL and persistent history are planned.

Render is configured to deploy changes on `main` matching `backend/**`, `pom.xml`, `Dockerfile`, `.mvn/**`, `mvnw` or `.dockerignore`. Its health check uses `/api/status`. The container runs as a non-root user with a 220 MiB maximum heap. Set `APP_FRONTEND_ORIGIN` to change the allowed browser origin.

**If a backend push produces no Render build**, compare the commit with the Render deploy history. Check the branch and path filters, then verify that Render appears in [this repository’s GitHub Apps](https://github.com/leoyakubov/thread-lab/settings/installations). An account installation alone does not grant access to every repository. Follow [Render’s GitHub instructions](https://render.com/docs/git-provider) to select `leoyakubov/thread-lab`. Confirm that the next matching push creates one automatic deploy for the expected commit. If an immediate release is needed and no deploy is pending, use **Deploy latest commit** on the existing service and test the changed endpoint.

[Deploy frontend](https://github.com/leoyakubov/thread-lab/actions/workflows/deploy-frontend.yml) publishes Cloudflare Pages from GitHub Actions. Pushes to main trigger the workflow for frontend files, course content, Java lesson sources in lab-core, lab-workloads and lab-experiments, or the workflow itself. For a manual release, select **Run workflow** on main.

The job installs locked dependencies on Node 24, validates lessons, checks TypeScript, builds the site and deploys frontend/dist. It then checks that the JavaScript at the public URL matches the build. Releases run serially. The GitHub production environment allows main only. It stores CLOUDFLARE_ACCOUNT_ID as a variable and CLOUDFLARE_API_TOKEN as a secret used by the publish step. Rotate the Pages Write token in Cloudflare and update the environment secret together.

Opening a visible production page sends a single nonblocking status request to warm the JVM. Playground reuses an in-flight request or checks again on navigation. No scheduled keep-alive runs while the site is idle. This conserves the shared Render workspace hours, though an immediate first experiment can still experience a cold start.

| Capability | Public demo | Local mode |
| --- | --- | --- |
| Course, quizzes, visualizations | Full course as published | Same content |
| Java execution | Allowlisted, prebuilt experiments with server-side limits | Configurable experiments |
| Experiment Builder | Three bounded profiles and one saved generated configuration | Same web limits, larger generated batches via CLI |
| Heavy benchmarks and profiling | Recorded results or limited diagnostics | Local benchmarks and JFR |
| Daemon shutdown and monitor deadlock | Fixed child JVM probes | Same probes with local source access |
| Memory exhaustion (planned) | Recorded replay only | Isolated child JVMs with resource caps |

The public demo runs the predefined Playground comparison and the live traces for Lessons 1.1–1.12 and 2.1–2.9. More advanced modes in the table are planned. Keep credentials on the server. A custom domain and a local Compose stack are future work.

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

### Planned navigation

Keep **Home**, **Learn** and **The Project** alongside **Playground**. Expand Playground into Experiment Builder, Live Execution and Broken Playground. Add **Benchmarks** for strategy comparisons and scaling, **Monitoring** for JVM, threads, memory, GC, queues and locks, and **History** for saved experiments, run reports and replay.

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

### Standard for every level

Use the same sequence for Levels 0–2 and every new level. Begin with a level guide, teach through individual lessons and finish with a self-assessment.

1. Add `theory.md` alongside `level.json` in the level directory. Introduce a concrete problem, define terms, trace a Java example, explain JVM mechanics and guarantees, and cover pitfalls, alternatives and interview questions. Include primary references and a **How This Applies to Our Project** section that connects the concept to a specific task, a correctness condition and a reproducible experiment. Use second-level headings for the chapter menu.
2. Insert one `<!-- model -->` marker at the relevant point in the guide. Implement that level’s interactive diagram in `frontend/src/ConceptModel.vue`. Let readers vary an assumption or advance a scenario, then explain the resulting state. Label simulations separately from observed JVM events.
3. Register the manifest in `frontend/src/course.ts`, remove the matching planned placeholder and include the level in `frontend/tests/course.test.mjs`. Keep existing lesson slugs stable. Each lesson uses the six tabs below.
4. Add `assessment.json` with at least five distinct scenarios. Each entry supplies a question, options, a zero-based correct index, an explanation in `why` and a same-level lesson slug in `review`. Check that retries reset answers and leave completion intact.
5. Run the frontend build and the relevant Java tests. Check links, model controls, mobile layout, live execution and assessment feedback before publishing. Update the curriculum and guide links.

| Lesson tab | Content |
| --- | --- |
| Theory | Problem, JVM mechanics, guarantees, common mistakes and takeaway |
| Code | Java source, implementation details and predicted outcome |
| Live Demo | Prediction, execution, visual evidence and interpretation |
| Practice | A change to make locally and a way to verify it |
| Quiz | A new question with feedback and a retry |
| Interview | A question to answer independently and a sample explanation |

For deeper experiments, include a minimal example, full implementation, test links, a broken version and a repair. Document benchmark conditions, bottlenecks, charts, comparisons and limitations when measuring performance.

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

**Live today.** Generated buffers or uploaded JPG/PNG files → input checks → configured waits and SHA-256 work → verified timing report. The [interactive pipeline](https://thread-lab.pages.dev/#/project) marks the stages still in development.

**Target design.** Reuse datasets across runs and add the remaining transformations and storage stages.

```text
Batch → read / download → metadata → resize / thumbnail / compress → SHA-256 → upload → notify
```

Skip image processing for binary files. Time reads, transformations and writes independently. Start with local storage, then add controllable HTTP latency and database writes. Use a local mock metadata service with reproducible latency, errors and timeouts. Compare serial download and metadata lookup with fan-out and a join before processing. Exercise repeated I/O → CPU → I/O → CPU → I/O transitions and retain per-stage timings.

### File format roadmap

The public Playground accepts JPEG and PNG uploads and generates binary buffers. It checks image headers and hashes the original bytes. The table describes the planned processing options for each input type. The new formats are roadmap items.

| Input | Target operations | What to measure |
| --- | --- | --- |
| JPG / JPEG, PNG | Extract metadata, resize, generate thumbnails and hash outputs | CPU time and pixel buffer allocation |
| Binary | Read and hash raw files alongside generated buffers | Baseline throughput and I/O latency |
| PDF | Parse pages and extract text | Allocation rate and uneven page costs |
| JSON | Parse, transform and compute statistics | Heap pressure and garbage collection |
| CSV | Filter rows and aggregate partitions | Parallel reduction and partition skew |
| TXT, LOG | Count words, search with regular expressions and analyze logs | Chunk boundaries and CPU scaling |
| XML | Parse, validate and transform documents | Streaming versus in-memory parsing |
| XLSX | Read sheets, aggregate rows and generate reports | Peak heap and parallel sheet processing |
| WebP | Convert images between formats | Codec cost and CPU saturation |
| MP4 | Read metadata, generate thumbnails and simulate transcoding, with optional local FFmpeg | Long-running jobs and cancellation |
| MP3, WAV | Inspect audio metadata, convert formats and process samples | Buffering and CPU demand |
| ZIP | Compress, extract within limits, analyze and hash entries | Work distribution and resource limits |
| GZIP | Stream compression and decompression | Buffer size, throughput and backpressure |

**Experiment Builder extensions.** Keep Generated Data and Upload Files. Add Remote Files from controlled sources, a format selector and a list of compatible operations per format. Add Custom to compose stages and Real Processing to run actual parsers, codecs and storage operations. Preserve the three synthetic profiles as repeatable baselines. For archives, cap entry count and expanded bytes and restrict extraction to the designated working directory.

### Heterogeneous Workload

**Planned local preset · 185 files.** Process 50 JPG images, 20 PDF documents, 10 MP4 videos, 100 JSON files and 5 ZIP archives in one run. For example, generate thumbnails for images, extract PDF text, simulate video transcoding, aggregate JSON statistics and hash archive entries. Keep the public upload limits unchanged.

**Mixed** describes the order of I/O and compute stages within one task. **Heterogeneous Workload** describes the different kinds of tasks sharing one batch. A heterogeneous batch can include CPU-heavy, I/O-heavy and Mixed tasks at the same time.

Use a versioned input manifest with stable file IDs, sizes, operations, input order and seed. Compare each result with its sequential reference. Keep the inputs and total worker budget fixed when changing scheduling policy. Report throughput, queue wait and end-to-end p50/p95/p99 by format alongside overall completion time. Repeat runs before interpreting tail latency for small groups.

- **Level 3 · Executors.** Compare a shared FIFO pool with separate bounded pools for short and long tasks. Submit videos first, then interleave formats. Measure how long JSON tasks wait behind the videos.
- **Level 4 · Fork/Join.** Compare static partitions with work stealing. Vary the split threshold and measure idle time and the last task to finish.
- **Level 7 · Production scenarios.** Compare FIFO, priority scheduling and aging under sustained load. Check whether low-priority files starve and whether each format makes progress.

### Architecture and planned API

```text
Vue → REST → Job API / Benchmark API → Job Manager → Runner
                                            ↓           ↓
                                        Scheduler    Pipeline
                                                     I/O → CPU → storage
```

The current API supervises a separate local JVM per run. A future Job Manager will track persistent state and coordinate retries. Compare one shared executor with separate read, CPU and write pools. Try 50 readers, 8 CPU workers, a queue of 100 and 20 concurrent writes.

| Request | Behavior |
| --- | --- |
| POST /process | Synchronous result |
| POST /jobs | Accept work and return HTTP 202 with a job ID |
| GET /jobs/{id} | State, progress, results and failures |
| GET /jobs/{id}/events | SSE batches based on collection mode |
| GET /jobs/{id}/history | Recorded samples and events for a replay interval |
| DELETE /jobs/{id} | Request cancellation and preserve the report |
| POST /jobs/{id}/pause | Suspend new admissions at stage boundaries and report work still in flight |
| POST /jobs/{id}/resume | Continue pending work without duplicating completed outputs |
| POST /jobs/{id}/retry | Retry eligible failures with bounded attempts and idempotent writes |
| POST /jobs/{id}/repeat | Start a new run from a saved input set and configuration |
| POST /benchmarks | Compare strategies on the same dataset |

Normal transitions are QUEUED → RUNNING → SUCCEEDED or FAILED. Cancellation goes through CANCELLING → CANCELLED. Test completion races, stopping submissions, draining queues and releasing resources. Add idempotency, persistence and restart recovery.

## Experiment Builder

### Version 1 · live before Level 3

Open [Playground](https://thread-lab.pages.dev/#/playground). The [Workload Engine](backend/lab-workloads/src/main/java/dev/threadlab/workloads/Workloads.java) builds one deterministic batch. The isolated JVM runs it sequentially and then on a fixed platform pool. The CLI and web worker use the same task implementation. The embedded Level 0 demos keep the I/O profile.

| Profile | API value | Simulated wait per task | CPU intensity | Work order |
| --- | --- | --- | --- | --- |
| I/O-heavy | `IO` | 10–500 ms | 0 | Wait for input, then hash the original bytes |
| CPU-heavy | `CPU` | 0 ms | 1–10 | Hash the input and perform extra rounds |
| Mixed | `MIXED` | 10–300 ms total | 1–10 | Wait for input, compute, wait for output |

One intensity step adds 100 SHA-256 rounds. Each consumes the previous digest and a 4 KiB block taken from the input prefix and zero-padded when needed. This bounds work independently of file size. Both strategies must agree on task ID, original digest and final work digest. The displayed file fingerprint remains the SHA-256 of the original bytes.

The web form offers 1–24 generated inputs of 1–128 KiB each with seed 42, or one task per [uploaded image](#try-an-image-batch). Choose 1–8 pool workers. Mixed splits the total delay evenly, putting an odd remaining millisecond on output. Wait stages use Thread.sleep. The profile names describe the chosen work, so inspect timings to find the actual bottleneck.

**Try a controlled comparison.** Set eight generated inputs, 8 KiB each, intensity 5 and one worker. Run CPU-heavy, change only workers to four and repeat. Switch to Mixed at 100 ms and repeat both worker counts. Select I/O-heavy to remove extra computation. Check throughput, elapsed time, speedup and each task's stage breakdown. Small batches can be dominated by JIT warmup or pool overhead. Speedup is sequential elapsed time divided by pool elapsed time.

**Save setup** replaces one generated configuration in local browser storage. **Load saved setup** restores it. **Compare recent runs** keeps the last five verified reports while the Playground is open. **Reuse** restores a generated configuration. Uploads are never saved as presets. Equal file counts alone do not imply identical inputs. Cancelled and failed comparisons stay out of the table.

**HTTP contract.** For generated data send JSON to `POST /api/runs`. For uploaded images send `profile`, `intensity`, `workers` and `waitMs` as query parameters on `POST /api/runs/images`. Omitted profiles default to IO, size to 1 KiB and intensity to 0 for IO or 5 for CPU and Mixed. Task events include `startMs`, `computeStartMs`, `computeEndMs` and `endMs`, all relative to the start of the corresponding phase. These are elapsed intervals, not CPU utilization samples.

```sh
curl -N -H 'Content-Type: application/json' -d '{"tasks":8,"workers":4,"profile":"MIXED","waitMs":100,"intensity":5,"sizeKiB":8}' http://127.0.0.1:8787/api/runs
```

### Next experiments · planned

- **Strategy presets.** Compare the same 1,000 tasks with 100 ms waits and a separate CPU-heavy batch. Include a 50-thread platform pool, virtual threads, ExecutorService with Future, CompletableFuture with an explicit executor, structured concurrency and reactive I/O. Separate the orchestration model from its executor and enforce equal downstream limits.
- **Scaling.** Sweep 1, 2, 4, 8, 16 and 32 workers, repeat near the CPU count and automatically flag the saturation region. Keep samples and explain throughput plateaus and tail latency. Save named presets, compare configuration differences, overlay reports and generate an interview-ready summary of evidence and limitations.
- **Flow control.** Try 50 downloads, eight CPU workers, a queue of 100 and 20 uploads. Limit external metadata calls to ten concurrent requests and 100 requests per second independently. Compare a semaphore with rate limiters using token bucket, leaky bucket, fixed window and sliding window algorithms. On overflow test rejection, producer blocking, caller runs, slowing the upstream stage and pausing admission.
- **Cancellation.** Compare Future.cancel(true), interrupt polling, CompletableFuture.orTimeout and structured sibling cancellation. Check actual downstream cleanup separately from the caller observing a timeout. Trace cancellation through download, compute, upload and notification.
- **Advanced controls.** Configure stage-specific pools, queue sizes, latency, deadlines and injected failures. Add persistent history, synchronization with JVM metrics and replay. The following YAML illustrates a future database scenario. Version 1 does not import YAML.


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
| 10 | How do frameworks schedule requests and propagate context? | Compare HTTP stacks under the same load and resource limits |

### Level 0 — Execution fundamentals

[Open the hands-on lab](docs/experiments/00-execution-fundamentals.md) to trace a task, predict the timeline and inspect two JVM thread dumps.

- [ ] Draw the JVM process, its threads, per-thread stacks, shared heap and the data shared by tasks.
- [ ] Distinguish concurrency from parallelism. Relate CPU cores, logical processors, OS scheduling, context switches and CPU caches to observed execution.
- [ ] Trace one generated input from the CLI to its digest. Separate CPU work from simulated I/O and predict which intervals could overlap.

### Level 1 — Classic threads and monitors (Java 1.0–1.4)

- [x] **1.1 Thread and Runnable.** Compare `run()` with `start()` and inspect caller and worker IDs in a live JVM trace.
- [x] **1.2 Thread lifecycle.** Observe NEW, RUNNABLE, BLOCKED, WAITING, TIMED_WAITING and TERMINATED.
- [x] **1.3 Sleep and join.** Model waiting and join a batch of tasks. Compare joining inside and outside the launch loop.
- [x] **1.4 Interruption.** Stop a worker cooperatively and handle interrupted waits.
- [x] **1.5 Daemon threads.** Compare daemon and non-daemon threads at shutdown in a child JVM.
- [x] **1.6 Priorities and scheduling.** Explain why priority cannot guarantee execution order.
- [x] **1.7 Thread per task.** Process one input per platform thread. Measure creation time and memory per task.
- [x] **1.8 Race conditions.** Demonstrate lost updates with concurrent increments.
- [x] **1.9 Synchronized and monitors.** Protect a shared progress counter with `synchronized`.
- [x] **1.10 Lock contention.** Measure how critical section length affects throughput.
- [x] **1.11 Deadlocks.** Reproduce a deadlock in isolation and fix lock order.
- [x] **1.12 Producer–consumer queue.** Build a bounded queue with `wait()` and `notifyAll()`. Discuss when `notify()` is sufficient. Recheck conditions in a loop and test full and empty queues.

### Level 2 — Java Memory Model

- [x] **2.1 Visibility and the stop flag.** Compare two bounded polls and distinguish a missed observation from a visibility guarantee.
- [x] **2.2 Volatile vs atomic increments.** Force two reads of zero and compare the lost update with two atomic increments.
- [x] **2.3 Happens-before.** Follow a plain input through start and a result through successful join.
- [x] **2.4 Reordering and store buffering.** Compare four read pairs over 1,000 trials per mode. Explain why volatile forbids two zeros.
- [x] **2.5 Release, acquire and memory barriers.** Trace a plain payload through a VarHandle release and matching acquire.
- [x] **2.6 Publishing immutable snapshots.** Keep a stable job version while a writer edits a list and publishes a replacement.
- [x] **2.7 Double-checked locking.** Compare constructor count and two caller observations with and without volatile publication.
- [x] **2.8 Building a worker pool.** Reuse the Lesson 1.12 queue with two workers. Close admission, reject a fifth job and drain accepted tasks.
- [x] **2.9 Failure, interruption and shutdown.** Recover from a task exception, interrupt active work, discard a pending job and join the worker.

### Level 3 — Executors and coordination (Java 5+)

- [ ] Measure head-of-line blocking with short and long jobs in the [Heterogeneous Workload](#heterogeneous-workload) preset.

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

- [ ] Test work stealing on uneven partitions in the [Heterogeneous Workload](#heterogeneous-workload) preset.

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

- [ ] Measure fairness, priorities and starvation by file type in the [Heterogeneous Workload](#heterogeneous-workload) preset.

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

### Level 10 — Java Concurrency in Frameworks

Planned after distributed concurrency. Follow the same media request from admission through completion. Use dedicated local servers for these experiments so framework threads are part of the measured system. Keep the existing Spring Boot API as the control plane.

- [ ] **10.1 How HTTP servers handle requests.** Trace a request from the socket to the handler and response.
- [ ] **10.2 JDK HttpServer and executors.** Run the same endpoint with a fixed pool and a virtual thread per request.
- [ ] **10.3 Tomcat thread pools.** Find where requests wait as connectors, workers and queues saturate.
- [ ] **10.4 Spring Boot threading model.** Follow a Spring MVC request through filters, controllers and services.
- [ ] **10.5 Spring @Async and TaskExecutor.** Check proxy boundaries, executor selection, failures and context propagation.
- [ ] **10.6 Spring @Scheduled.** Compare fixed rate and fixed delay with slow and overlapping jobs.
- [ ] **10.7 Spring MVC vs WebFlux.** Measure blocking and reactive handlers with the same downstream limit.
- [ ] **10.8 Netty and the event loop.** Observe the effect of blocking an event loop and move work to a bounded executor.
- [ ] **10.9 Reactive programming vs virtual threads.** Compare cancellation, backpressure and resource use under load.
- [ ] **10.10 Database and thread pools.** Vary connection and worker counts independently and measure acquisition waits.
- [ ] **10.11 Spring transactions and ThreadLocal.** Trace transaction boundaries when work moves to another thread.
- [ ] **10.12 Framework performance comparison.** Compare JDK HttpServer, Javalin, Spring MVC with platform or virtual threads, and WebFlux using matched workloads, warmups and resource budgets.

For the final comparison, fix payloads, offered request rate, CPU and heap budgets, downstream capacity and timeouts. Verify results and report throughput, p50/p95/p99 latency, queue depth, rejected requests and errors together.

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
| Thread explosion and resource leaks | Cap thread creation and track unreleased streams, permits and connections after cancellation |
| Priority inversion | Trace a lock held by a lower-priority worker and discuss scheduler-dependent outcomes |
| False sharing | Compare adjacent and separated counters under identical write pressure |
| Common pool blocking | Block shared ForkJoinPool workers and compare a dedicated I/O pool |
| Retry storm and slow metadata | Inject latency and compare synchronized retries with bounded backoff and jitter |
| Connection exhaustion | Observe blocked callers and timeouts when the database pool is smaller than demand |
| Virtual thread pinning | Use JFR to identify a reproducible case on the selected JDK |
| Blocked event loop | Introduce a slow Netty handler and move blocking work to a bounded executor |
| OutOfMemoryError | Use a controlled local disposable JVM only, with recorded replay for the public site |

For each case, capture the prediction, broken implementation, observed failure, diagnosis, repair and side-by-side comparison. Deadlock, contention and lost updates already have individual lessons. A unified failure catalog with configurable scenarios is planned.

## Roadmap

### Product milestones

The first local live demo is available. The public demo connects Cloudflare Pages to Render. The engineering checklist below tracks the experiments independently so learners can start before every strategy is implemented.

1. [x] **Java baseline.** Run the CLI and verify the same results with both strategies.
2. [x] **Frontend foundation.** Build the responsive Vue shell, navigation, shared styling and production bundle.
3. [x] **Learning Path.** Render Git-backed lessons, diagrams, Java examples and quizzes. Save progress and resume after a reload.
4. [x] **Level 0.** Publish all five lessons with exercises and knowledge checks. Connect the final lesson to the CLI lab.
5. [x] **Local live demo.** Add a Spring Boot adapter, REST controls, cancellation, SSE updates, task timelines and bounded inputs.
6. [x] **First public release.** Deploy the frontend and API with request and resource limits.
   - [x] Automate frontend checks and Pages uploads.
   - [x] Publish The Project, the interactive architecture and pipeline, and project applications for Levels 0–2.
   - [x] Run all web experiments in disposable JVMs with bounded event streams and cancellation.
   - [x] Compare uploaded JPEG and PNG batches with the same sequential and pool runner as generated inputs.
   - [ ] Add persistence when history requires it.
7. [ ] **Levels 1–10.** Ship each concept with a tested Java example, explanation, exercise, visualization and interview prompt.
   - [x] Add multi-level navigation, per-level progress, the experiments module, shared event streaming and Lesson 1.1.
   - [x] Publish Lesson 1.2 with six selectable JVM snapshots, playback and cancellation tests.
   - [x] Publish Lesson 1.3 with measured sleep and join intervals, synchronized replay and a comparison of two launch strategies.
   - [x] Complete Level 1 with nine more runnable lessons, isolated shutdown and deadlock probes, and a bounded queue.
   - [x] Complete Level 2 with nine live memory model and teaching pool lessons.
   - [x] Ship the Workload Engine and Experiment Builder v1 with three profiles, stage timings and recent comparisons.
   - [ ] Next up is Level 3, covering JDK executors and coordination.
8. [ ] **File processing.** Implement the [file format roadmap](#file-format-roadmap), operation selection, controlled remote inputs and the [Heterogeneous Workload](#heterogeneous-workload) preset across Levels 3, 4 and 7.
9. [ ] **Dashboard and analysis.** Expand the Experiment Builder and add Broken Playground, benchmarks, monitoring, history, replay and strategy comparisons incrementally.

### Engineering checklist

1. [x] **Core and baseline.** Maven Wrapper, JUnit, repeatable inputs, task results, sequential execution, fixed pool, Callable and Future.
2. [ ] **Classic threads and shared state.**
   - [x] Trace the sequential path, run one platform thread per input and build a bounded monitor queue.
   - [x] Reuse the queue in a manual pool in Level 2.
   - [ ] Compare the teaching pool with ExecutorService and ThreadPoolExecutor in Level 3.
3. [ ] **CPU vs I/O.**
   - [x] Share three workload profiles between CLI and Playground, verify results and visualize stage timings.
   - [ ] Add real I/O adapters, resource metrics, benchmark presets and automatic scaling charts.
4. [ ] **Fork/Join.** Compare recursive CPU work with the fixed pool and parallel streams.
5. [ ] **Asynchronous pipeline.** CompletableFuture, dedicated executors, synchronous processing, background jobs, timeouts, progress, errors and cancellation.
6. [ ] **Virtual threads and web integration.** Complete the 3 × 3 matrix. Extend the existing image upload and SSE demo with image transformations, ECharts, additional comparisons, Overview and three collection modes.
7. [ ] **Structured concurrency.** Compare task lifetimes, failure propagation and context sharing.
8. [ ] **Load control.** Bounded queues, backpressure, rate limiting, advanced Experiment Builder controls and Broken Playground. Add synchronized charts, source navigation, PostgreSQL history, replay after restart and Redis cache experiments.
9. [ ] **JVM analysis.** Add profiling exercises, profiling lessons in the Learning Path and the Evolution comparison view. Keep all earlier strategies runnable.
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
│   ├── lab-experiments/   # Standalone worker, event protocol and teaching examples
│   ├── lab-monitoring/    # MXBeans, Micrometer and JFR
│   ├── lab-benchmarks/    # JMH and jcstress
│   └── lab-api/           # Spring Boot, JVM supervision, REST and SSE
├── content/levels/        # English lessons, exercises and quizzes
├── frontend/              # Vue, TypeScript and ECharts
├── infrastructure/
│   └── docker-compose.yml
├── docs/
│   ├── concepts/
│   ├── experiments/
│   └── architecture/
└── README.md
```
