<script setup lang="ts">
import { ref, computed, onUnmounted, watch } from 'vue'
import { Play, Square, CircleCheck, Activity } from '@lucide/vue'
import { lab } from './course'

type Phase = 'sequential' | 'pool'
interface Task {
  task: number
  phase: Phase
  thread: string
  startMs: number
  endMs: number
}
const tasks = ref(8),
  workers = ref(4),
  delay = ref(100)
const running = ref(false),
  id = ref(''),
  message = ref(''),
  digest = ref('')
const java = ref<number>()
const log = ref<Task[]>([])
const times = ref<Partial<Record<Phase, number>>>({})
const phases = ['sequential', 'pool'] as const
const waves = computed(() => Math.ceil(tasks.value / workers.value))
const horizon = computed(() => Math.max(1, tasks.value * delay.value, ...log.value.map((t) => t.endMs)))
const threads = computed(() => [...new Set(log.value.map((t) => t.thread))])
let controller: AbortController | undefined

const origin = import.meta.env.VITE_API_ORIGIN || ''
const connecting = ref(true)
fetch(origin + '/api/status', { signal: AbortSignal.timeout(90000) })
  .then((r) => r.json())
  .then((status) => (java.value = status.java))
  .catch(() => {})
  .finally(() => (connecting.value = false))
function reset() {
  log.value = []
  times.value = {}
  message.value = ''
  digest.value = ''
}
watch([tasks, workers, delay], reset)

async function run() {
  if (running.value) return
  reset()
  running.value = true
  message.value = 'Connecting to the JVM… The first run may take a minute.'
  controller = new AbortController()
  const timeout = setTimeout(() => controller?.abort(), 120000)
  try {
    const response = await fetch(origin + '/api/runs', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ tasks: tasks.value, workers: workers.value, waitMs: delay.value }),
      signal: controller.signal,
    })
    if (response.status === 429) {
      message.value = 'The demo is busy or has reached its request limit. Try again in a minute.'
      return
    }
    if (
      !response.ok ||
      !response.body ||
      !response.headers.get('content-type')?.includes('text/event-stream')
    )
      throw Error()
    const reader = response.body.pipeThrough(new TextDecoderStream()).getReader()
    let buffer = ''
    while (true) {
      const { value, done } = await reader.read()
      if (done) throw Error()
      buffer += value
      const lines = buffer.split('\n')
      buffer = lines.pop()!
      for (const line of lines) {
        if (!line.startsWith('data:')) continue
        const event = JSON.parse(line.slice(5))
        switch (event.type) {
          case 'start':
            id.value = event.id
            java.value = event.java
            break
          case 'phase':
            message.value = event.phase === 'pool' ? 'Running fixed pool…' : 'Running sequentially…'
            break
          case 'task':
            log.value.push(event)
            break
          case 'timing':
            times.value[event.phase as Phase] = event.ms
            break
          case 'verified':
            digest.value = event.digest
            message.value = event.count + ' matching IDs and digests'
            return
          case 'cancelled':
            message.value = 'Run cancelled.'
            return
          case 'failed':
            message.value = 'Java experiment failed. Try another run.'
            return
        }
      }
    }
  } catch {
    java.value = undefined
    message.value = 'Connection interrupted. Please retry in a minute.'
  } finally {
    clearTimeout(timeout)
    running.value = false
    id.value = ''
  }
}
async function cancel() {
  if (!id.value) return
  try {
    const res = await fetch(origin + '/api/runs/' + id.value, { method: 'DELETE', keepalive: true })
    if (!res.ok) throw Error()
  } catch {
    if (running.value) message.value = 'Cancellation could not be confirmed.'
  }
}
onUnmounted(() => {
  void cancel()
  controller?.abort()
})
</script>

<template>
  <div class="demo">
    <div class="flex items-center justify-between">
      <div class="kicker">Live demo</div>
      <span class="api-state" :class="{ online: java }">{{
        java ? 'Java ' + java + ' connected' : connecting ? 'Starting JVM…' : 'API offline'
      }}</span>
    </div>
    <h1>Playground</h1>
    <p class="intro">
      Run the same batch sequentially and on a fixed thread pool. Each Java task waits, then computes a
      SHA-256 digest.
    </p>
    <div class="box">
      <fieldset :disabled="running" class="sliders">
        <label
          >Tasks <b>{{ tasks }}</b
          ><input type="range" min="1" max="24" v-model.number="tasks"
        /></label>
        <label
          >Workers <b>{{ workers }}</b
          ><input type="range" min="1" max="8" v-model.number="workers"
        /></label>
        <label
          >Wait per task <b>{{ delay }} ms</b
          ><input type="range" min="10" max="500" step="10" v-model.number="delay"
        /></label>
      </fieldset>
      <div class="run-row">
        <button v-if="!running" class="primary" @click="run">
          <Play :size="16" fill="currentColor" />{{ digest ? 'Run again' : 'Run Java' }}
        </button>
        <button v-else class="secondary" :disabled="!id" @click="cancel">
          <Square :size="14" />Cancel
        </button>
        <span role="status" class="flex items-center gap-2"
          ><CircleCheck v-if="digest" :size="18" color="#16b398" />{{
            message || 'Seed 42 · 1 KB per task'
          }}</span
        >
        <span v-if="running" class="ml-auto">{{ log.length }} / {{ 2 * tasks }} tasks</span>
      </div>
    </div>
    <div class="results">
      <div class="flex items-center gap-2">
        <Activity :size="19" />
        <h2>Execution timeline</h2>
        <span v-if="digest && times.sequential && times.pool" class="ratio ml-auto"
          >{{ (times.sequential / times.pool).toFixed(2) }}× speedup</span
        >
      </div>
      <div v-if="!log.length" class="empty">Completed Java tasks will appear here by thread.</div>
      <div v-for="thread in threads" :key="thread" class="lane">
        <span>{{ thread }}</span>
        <div>
          <i
            v-for="t in log.filter((t) => t.thread === thread)"
            :key="t.task"
            :class="t.phase"
            :title="'Task ' + t.task + ' · ' + (t.endMs - t.startMs).toFixed(2) + ' ms'"
            :style="{
              left: (100 * t.startMs) / horizon + '%',
              width: (100 * (t.endMs - t.startMs)) / horizon + '%',
            }"
          ></i>
        </div>
      </div>
      <div class="legend">
        Each row starts at its strategy’s time zero. Bars include simulated waits.
      </div>
    </div>
    <div class="comparison">
      <div v-for="phase in phases" :key="phase" class="box">
        <div>{{ phase === 'sequential' ? 'Sequential' : 'Fixed pool' }}</div>
        <strong>{{ times[phase]?.toFixed(2) ?? '—' }} ms</strong>
        <span>Estimated wait · {{ (phase === 'pool' ? waves : tasks) * delay }} ms</span>
        <span v-if="times[phase]">{{ ((tasks * 1000) / times[phase]!).toFixed(1) }} tasks/s</span>
      </div>
    </div>
    <details v-if="log.length">
      <summary>Task details</summary>
      <p v-if="digest" class="break-all">First digest · {{ digest }}</p>
      <div class="overflow-auto">
        <table>
          <thead>
            <tr>
              <th>Task</th>
              <th>Thread</th>
              <th>Start (ms)</th>
              <th>End (ms)</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="t in log" :key="t.phase + t.task">
              <td>{{ t.task }}</td>
              <td>{{ t.thread }}</td>
              <td>{{ t.startMs.toFixed(2) }}</td>
              <td>{{ t.endMs.toFixed(2) }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </details>
    <div class="prose">
      <h2>How to read the results</h2>
      <p>
        {{ tasks }} tasks fit into {{ waves }} {{ waves === 1 ? 'wave' : 'waves' }} of up to
        {{ workers }} workers. The estimate counts waits only. JVM measurements include scheduling,
        hashing and executor setup. Thread.sleep models a delay without transferring data.
      </p>
      <p v-if="!origin && !java && !connecting">
        Start the local API after building with ./mvnw verify. Estimates work offline.
      </p>
      <pre v-if="!origin && !java && !connecting">
java -jar backend/lab-api/target/thread-lab-api.jar</pre
      >
      <p>Repeat this batch with the CLI</p>
      <pre>java -jar backend/lab-runner/target/thread-lab.jar {{ tasks }} {{ workers }} {{ delay }}</pre>
      <a :href="lab" target="_blank" rel="noopener">Open the Java lab ↗</a>
    </div>
  </div>
</template>
