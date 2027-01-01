<script setup lang="ts">
import Pipeline from './Pipeline.vue'
import { levels, published, repo } from './course'
const formats = [
  [
    'JPG / JPEG, PNG',
    'Extract metadata, resize, generate thumbnails and hash outputs',
    'CPU time and pixel buffer allocation',
  ],
  [
    'Binary',
    'Read and hash raw files alongside generated buffers',
    'Baseline throughput and I/O latency',
  ],
  ['PDF', 'Parse pages and extract text', 'Allocation rate and uneven page costs'],
  ['JSON', 'Parse, transform and compute statistics', 'Heap pressure and garbage collection'],
  ['CSV', 'Filter rows and aggregate partitions', 'Parallel reduction and partition skew'],
  [
    'TXT, LOG',
    'Count words, search with regular expressions and analyze logs',
    'Chunk boundaries and CPU scaling',
  ],
  ['XML', 'Parse, validate and transform documents', 'Streaming versus in-memory parsing'],
  [
    'XLSX',
    'Read sheets, aggregate rows and generate reports',
    'Peak heap and parallel sheet processing',
  ],
  ['WebP', 'Convert images between formats', 'Codec cost and CPU saturation'],
  [
    'MP4',
    'Read metadata, generate thumbnails and simulate transcoding, with optional local FFmpeg',
    'Long-running jobs and cancellation',
  ],
  [
    'MP3, WAV',
    'Inspect audio metadata, convert formats and process samples',
    'Buffering and CPU demand',
  ],
  [
    'ZIP',
    'Compress, extract within limits, analyze and hash entries',
    'Work distribution and resource limits',
  ],
  ['GZIP', 'Stream compression and decompression', 'Buffer size, throughput and backpressure'],
]
const batch = [
  ['JPG', 50],
  ['PDF', 20],
  ['MP4', 10],
  ['JSON', 100],
  ['ZIP', 5],
] as const
const total = batch.reduce((sum, [, count]) => sum + count, 0)
const experiments = [
  [
    3,
    'Executors',
    'Compare a shared FIFO pool with separate bounded pools for short and long tasks. Submit videos first, then interleave formats. Measure how long JSON tasks wait behind the videos.',
  ],
  [
    4,
    'Fork/Join',
    'Compare static partitions with work stealing. Vary the split threshold and measure idle time and the last task to finish.',
  ],
  [
    7,
    'Production scenarios',
    'Compare FIFO, priority scheduling and aging under sustained load. Check whether low-priority files starve and whether each format makes progress.',
  ],
]
const evolution = [
  'Set a sequential baseline and separate CPU work from simulated waits.',
  'Run one platform thread per generated input and coordinate a bounded queue.',
  'Publish immutable job snapshots and build a small pool with explicit shutdown.',
  'Compare the teaching pool with ExecutorService and configurable queues.',
  'Split uneven batches with Fork/Join and compare parallel streams.',
  'Compose reads, transformations and writes with CompletableFuture.',
  'Compare platform and virtual threads for blocking work.',
  'Apply backpressure, rate limits, retries and cancellation.',
  'Profile allocation, garbage collection and CPU usage under load.',
  'Distribute work across processes and design for partial failure.',
  'Trace request threads and compare server models with the same batch and resource limits.',
]
const frameworks = [
  'How HTTP servers handle requests',
  'JDK HttpServer and executors',
  'Tomcat thread pools',
  'Spring Boot threading model',
  'Spring @Async and TaskExecutor',
  'Spring @Scheduled',
  'Spring MVC vs WebFlux',
  'Netty and the event loop',
  'Reactive programming vs virtual threads',
  'Database and thread pools',
  'Spring transactions and ThreadLocal',
  'Framework performance comparison',
]
</script>
<template>
  <div class="kicker">The Project · ThreadLab</div>
  <h1>One batch, different ways to run it</h1>
  <p class="intro">
    How much faster can eight files finish with four workers? Start with the same input, run two
    Java strategies and check every result before comparing elapsed time.
  </p>
  <div class="guide-links">
    <RouterLink to="/playground">Try the Playground →</RouterLink
    ><RouterLink to="/level/0/theory">Start with the theory →</RouterLink>
  </div>
  <section class="prose">
    <h2>Workload Engine · live</h2>
    <p>
      Choose a question before starting. Does more parallelism hide a wait, speed up computation or
      simply create overhead? The <RouterLink to="/playground">Experiment Builder</RouterLink> runs
      all three profiles on generated inputs or your images.
    </p>
    <div class="box">
      <p>
        <strong>I/O-heavy.</strong> Simulate a blocking read, then hash the input. Try eight tasks
        with a 100 ms wait. Compare one worker with four.
      </p>
      <p>
        <strong>CPU-heavy.</strong> Remove the wait and add 100–1,000 rounds of hashing per task.
        Increase the pool size while holding intensity fixed. Find where throughput stops improving.
      </p>
      <p>
        <strong>Mixed.</strong> Split a total wait between input and output, with computation
        between them. Keep intensity unchanged and vary the delay to see which stage dominates.
      </p>
    </div>
    <p>
      Save one generated configuration in this browser or reuse a recent setup. Compare the last
      five verified runs in this view. Each task bar separates wait and compute intervals. These are
      elapsed times. Measuring CPU utilization requires additional instrumentation.
    </p>
    <h2>Processing pipeline</h2>
    <p>
      The current experiment computes a fingerprint of each original input. The delay stands in for
      blocking I/O. Select a stage to see its cost and whether it runs today.
    </p>
    <Pipeline />
    <h2>File format roadmap</h2>
    <p>
      Today the Playground accepts JPG and PNG uploads or generates binary buffers. We plan to add
      controlled remote inputs and let you choose operations for each format. Custom will let you
      compose stages. Real Processing will run parsers and codecs alongside the existing synthetic
      experiments.
    </p>
    <details class="formats">
      <summary>Planned file operations and measurements</summary>
      <dl>
        <div v-for="[name, operation, focus] in formats" :key="name">
          <dt>{{ name }}</dt>
          <dd>
            {{ operation }}<small>{{ focus }}</small>
          </dd>
        </div>
      </dl>
    </details>
    <div class="box heterogeneous">
      <div class="kicker">Planned local experiment · {{ total }} files</div>
      <h2>Heterogeneous Workload</h2>
      <p>
        What happens to a tiny JSON file when ten videos arrive first? The live
        <strong>Mixed</strong> profile combines waits and computation inside each task. This planned
        experiment puts different file types and processing costs in the same queue.
      </p>
      <figure>
        <figcaption>Sample batch by file count</figcaption>
        <div v-for="[format, count] in batch" :key="format" class="file-share">
          <strong>{{ format }}</strong
          ><span aria-hidden="true"><i :style="{ width: (100 * count) / total + '%' }"></i></span
          ><b>{{ count }}</b>
        </div>
      </figure>
      <p>
        Keep the same files and worker budget across strategies. Verify each output against the
        sequential run. Compare throughput, time in the queue and completion latency by format. A
        fast batch can still hide a long wait for small files.
      </p>
      <p v-for="[level, title, description] in experiments" :key="level">
        <strong>Level {{ level }} · {{ title }}.</strong> {{ description }}
      </p>
      <a :href="repo + '#heterogeneous-workload'">Read the experiment plan ↗</a>
    </div>
    <h2>Architecture</h2>
    <p>
      Spring Boot handles HTTP, upload validation, cancellation and event streaming. It starts a
      fresh Java process for each lesson demo or Playground run. The experiment has its own heap,
      threads and garbage collector. Select a step to follow the handoff.
    </p>
    <Pipeline architecture />
    <h2>What does the timer include?</h2>
    <p>
      The API sends settings and optional image bytes through a pipe. Inside the worker, Java
      prepares one batch and times both phases in sequence. The clock excludes process startup and
      input transfer. It includes task scheduling, hashing, simulated waits and pool setup and
      shutdown.
    </p>
    <p>
      Run twice and compare the worker PIDs in the Playground. Each worker starts with a fresh JVM
      and a 32 MiB heap limit. Spring and the worker still share the host’s CPU and memory budget.
      The API stops a worker that exceeds 28 seconds. Cancelling a run stops that process without
      restarting the API.
    </p>
    <h2>Strategy comparison</h2>
    <div class="strategies">
      <div class="box">
        <h2>Sequential</h2>
        One thread finishes each task before starting the next. Eight waits of 100 ms add up to 800
        ms before other costs.
      </div>
      <div class="box">
        <h2>Fixed pool</h2>
        Four workers share eight tasks. Two ideal waves of waits take 200 ms. Thread creation,
        hashing and scheduling add overhead.
      </div>
    </div>
    <p>
      Try a 10 ms delay, then 300 ms. Keep your batch and worker count fixed. Look for overlapping
      waits on different lanes. Overlap alone cannot tell you how many cores were busy. A single run
      is a demonstration, so repeat it before drawing conclusions.
    </p>
    <h2>Project evolution</h2>
    <p>
      The lessons explore individual mechanisms with small examples. The public Playground currently
      compares sequential execution and a fixed pool. The custom pool is a separate teaching
      experiment.
    </p>
    <div v-for="(name, i) in levels" :key="name" class="milestone">
      <span class="kicker">{{ i }} · {{ published[i] ? 'Live' : 'Planned' }}</span>
      <div>
        <RouterLink v-if="published[i]" :to="'/level/' + i + '/theory'">{{ name }} →</RouterLink
        ><strong v-else>{{ name }}</strong
        ><br />{{ evolution[i] }}
      </div>
    </div>
    <details>
      <summary>Level 10 · Java Concurrency in Frameworks · Planned</summary>
      <p>
        Where does a request wait when the web server has more threads than the database has
        connections? Follow requests across framework boundaries and test the trade-offs.
      </p>
      <p v-for="(topic, i) in frameworks" :key="topic">
        <strong>10.{{ i + 1 }}</strong> · {{ topic }}
      </p>
      <a :href="repo + '#level-10--java-concurrency-in-frameworks'"
        >See the experiments on GitHub ↗</a
      >
    </details>
    <h2>Engineering roadmap · planned</h2>
    <p>
      Keep each implementation runnable as the course grows. Connect every new approach to the same
      verified batch so results can be compared.
    </p>
    <details>
      <summary>Media pipeline and job controls</summary>
      <p>
        Download inputs, fetch metadata from a controllable local HTTP service, resize or compress
        images, generate thumbnails, upload results and send a notification. Give each stage its own
        queue and worker budget.
      </p>
      <p>
        Compare a synchronous request with a background job. Add pause, resume, cancellation across
        stages, retry, repeat, timeouts, idempotency and recovery after restart. Later, distribute
        jobs through a broker.
      </p>
    </details>
    <details>
      <summary>Backpressure and rate limits</summary>
      <p>
        Try 50 downloads, eight CPU workers, 100 queue slots and 20 uploads. Limit metadata requests
        to ten in flight and 100 per second. Compare semaphores, token and leaky buckets, fixed and
        sliding windows. When queues fill, reject, block, run on the caller, slow producers or pause
        admission.
      </p>
    </details>
    <details>
      <summary>Broken Playground</summary>
      <p>
        Start with a prediction, reproduce a controlled failure and inspect the evidence. Fix the
        code and rerun the same workload. Explore deadlocks, races, starvation, thread and
        connection pool exhaustion, slow services, runaway retries, leaks and partial failures.
      </p>
      <a :href="repo + '#broken-playground'">Full failure catalog →</a>
    </details>
    <details>
      <summary>Benchmarks, monitoring and replay</summary>
      <p>
        Compare fixed pools, virtual threads, CompletableFuture, structured tasks and reactive I/O.
        Sweep worker counts and find saturation. Report throughput, latency percentiles, CPU, heap,
        GC, contention and queue depth. Separate detailed demo traces, periodic monitoring and
        minimal benchmark runs.
      </p>
      <p>
        Add saved presets, configuration differences, persistent reports, synchronized replay and an
        interview summary with measured trade-offs.
      </p>
    </details>
    <h2>What comes next?</h2>
    <p>
      The planned dashboard will connect CPU, heap and queue measurements to individual stages. The
      <a :href="repo + '#roadmap'">engineering roadmap</a> tracks these features and the remaining
      file processing experiments.
    </p>
  </section>
</template>
<style scoped>
.formats dl > div {
  display: grid;
  grid-template-columns: minmax(110px, 1fr) 3fr;
  gap: 10px;
  margin-top: 14px;
  padding-top: 14px;
  border-top: 1px solid var(--line);
}
.formats dt,
figcaption {
  color: var(--text);
  font-weight: 650;
}
.formats small {
  display: block;
  color: var(--muted);
}
.heterogeneous h2 {
  margin-top: 8px;
}
figure {
  background: var(--side);
  border-radius: 12px;
  padding: 16px;
  margin: 18px 0;
}
figcaption {
  margin-bottom: 10px;
  font-size: 14px;
}
.file-share {
  display: grid;
  grid-template-columns: 48px 1fr 32px;
  gap: 10px;
  align-items: center;
  font: 500 13px/2 var(--mono);
}
.file-share span,
.file-share i {
  display: block;
  border-radius: 4px;
  height: 10px;
  background: var(--tint);
}
.file-share i {
  background: var(--brand);
}
.file-share b {
  text-align: right;
}
@media (max-width: 540px) {
  .formats dl > div {
    grid-template-columns: 1fr;
    gap: 2px;
  }
}

.strategies {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}
.strategies .box {
  margin: 10px 0;
}
.milestone {
  display: grid;
  grid-template-columns: 132px 1fr;
  align-items: baseline;
  padding: 16px 0;
  border-bottom: 1px solid var(--line);
}
@media (max-width: 600px) {
  .strategies,
  .milestone {
    grid-template-columns: 1fr;
    gap: 6px;
  }
}
</style>
