<script setup lang="ts">
import Pipeline from './Pipeline.vue'
import { levels, published, repo } from './course'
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
    <h2>Processing pipeline</h2>
    <p>
      The current experiment computes a fingerprint of each original input. The delay stands in for
      blocking I/O. Select a stage to see its cost and whether it runs today.
    </p>
    <Pipeline />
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
    <h2>What comes next?</h2>
    <p>
      The planned dashboard will connect CPU, heap and queue measurements to individual stages. The
      <a :href="repo + '#roadmap'">engineering roadmap</a> tracks these features and the remaining
      image operations.
    </p>
  </section>
</template>
<style scoped>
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
