<script setup lang="ts">
import { ref, computed, onUnmounted, watch } from 'vue'
import { Upload, X, Play, Square, CircleCheck, Activity } from '@lucide/vue'
import { lab } from './course'
import { checkJvm, origin, streamRun, BusyError, InvalidBatchError } from './api'

defineProps<{ embedded?: boolean }>()
type Phase = 'sequential' | 'pool'
interface Task {
  task: number
  phase: Phase
  thread: string
  startMs: number
  endMs: number
}
const generated = ref(8),
  upload = ref(false),
  files = ref<File[]>([]),
  selectionError = ref(''),
  dragging = ref(false),
  digests = ref<string[]>([]),
  tasks = computed(() => (upload.value ? files.value.length : generated.value)),
  workers = ref(4),
  delay = ref(100)
const running = ref(false),
  id = ref(''),
  message = ref(''),
  digest = ref('')
const java = ref<number>()
const workerPid = ref<number>()
const log = ref<Task[]>([])
const times = ref<Partial<Record<Phase, number>>>({})
const phases = ['sequential', 'pool'] as const
const waves = computed(() => Math.ceil(tasks.value / workers.value))
const horizon = computed(() =>
  Math.max(1, tasks.value * delay.value, ...log.value.map((t) => t.endMs)),
)
const threads = computed(() => [...new Set(log.value.map((t) => t.thread))])
let controller: AbortController | undefined

const connecting = ref(true)
checkJvm()
  .then((version) => (java.value = version))
  .catch(() => {})
  .finally(() => (connecting.value = false))
function reset() {
  workerPid.value = undefined
  digests.value = []
  log.value = []
  times.value = {}
  message.value = ''
  digest.value = ''
}
watch([files, upload, generated, workers, delay], reset)
const mib = 1024 * 1024
const bytes = computed(() => files.value.reduce((n, f) => n + f.size, 0))
function addFiles(list: FileList | null) {
  dragging.value = false
  if (!list || running.value || !upload.value) return
  const next = [...files.value, ...list]
  if (next.length > 8) selectionError.value = 'Choose up to eight images.'
  else if (next.some((f) => !f.size || f.size > mib))
    selectionError.value = 'Each file must be nonempty and at most 1 MiB.'
  else if (next.reduce((n, f) => n + f.size, 0) > 4 * mib)
    selectionError.value = 'The batch exceeds 4 MiB.'
  else if (next.some((f) => !/[.](jpe?g|png)$/i.test(f.name)))
    selectionError.value = 'Choose JPG or PNG files.'
  else {
    files.value = next
    selectionError.value = ''
  }
}
function choose(event: Event) {
  const picker = event.target as HTMLInputElement
  addFiles(picker.files)
  picker.value = ''
}
function remove(index?: number) {
  files.value = files.value.filter((_, i) => index !== undefined && index !== i)
  selectionError.value = ''
}

async function run() {
  if (running.value || !tasks.value) return
  reset()
  running.value = true
  message.value = 'Connecting to the JVM… The first run may take a minute.'
  controller = new AbortController()
  const timeout = setTimeout(() => controller?.abort(), 120000)
  try {
    const settings = { tasks: tasks.value, workers: workers.value, waitMs: delay.value }
    let path = '/api/runs'
    let body: object = settings
    if (upload.value) {
      const data = new FormData()
      files.value.forEach((file, i) => data.append('files', file, 'image-' + i))
      path += '/images?workers=' + workers.value + '&waitMs=' + delay.value
      body = data
      message.value = 'Sending images to Java… The first run may take a minute.'
    }
    for await (const event of streamRun(path, body, controller.signal)) {
      switch (event.type) {
        case 'start':
          id.value = event.id
          java.value = event.java
          workerPid.value = event.workerPid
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
          digests.value = event.digests ?? []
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
  } catch (error) {
    if (controller.signal.reason === 'cancel') {
      message.value = 'Request cancelled.'
      return
    }
    if (error instanceof InvalidBatchError) {
      message.value = 'Java rejected this batch. Check image contents and size limits.'
      return
    }
    if (error instanceof BusyError) {
      message.value = 'The demo is busy or has reached its request limit. Try again in a minute.'
      return
    }
    java.value = undefined
    message.value = 'Connection interrupted. Please retry in a minute.'
  } finally {
    clearTimeout(timeout)
    running.value = false
    id.value = ''
  }
}
async function cancel() {
  if (!id.value) {
    controller?.abort('cancel')
    return
  }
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
    <h1 v-if="!embedded">Playground</h1>
    <p class="intro">
      Run the same batch sequentially and on a fixed thread pool. Each Java task waits, then
      computes a SHA-256 digest.
    </p>
    <div class="box">
      <fieldset v-if="!embedded" :disabled="running" class="inputs">
        <legend class="sr-only">Batch source</legend>
        <div class="modes">
          <button :aria-pressed="!upload" @click="upload = false">Generated Data</button
          ><button :aria-pressed="upload" @click="upload = true">Upload Files</button>
        </div>
        <template v-if="upload">
          <label
            class="drop"
            :class="{ dragging }"
            @dragover.prevent="dragging = !running"
            @dragleave="dragging = false"
            @drop.prevent="addFiles($event.dataTransfer?.files ?? null)"
          >
            <Upload :size="24" /><strong>Drop JPG or PNG files here, or browse</strong>
            <span>Up to 8 files · 1 MiB each · 4 MiB total</span>
            <input
              type="file"
              accept=".jpg,.jpeg,.png,image/jpeg,image/png"
              multiple
              class="sr-only"
              @change="choose"
            />
          </label>
          <p v-if="selectionError" role="alert">{{ selectionError }} No files added.</p>
          <p class="privacy">
            Run Java sends the original bytes, including any embedded metadata, to the public API.
            Use non-sensitive images. The app keeps no file archive. Transfer and validation are
            outside the timings.
          </p>
          <div v-for="(file, i) in files" :key="i" class="file-row">
            <span>{{ i + 1 }}. {{ file.name }}</span
            ><small>{{ Math.ceil(file.size / 1024) }} KiB</small>
            <button :aria-label="'Remove ' + file.name" @click="remove(i)"><X :size="16" /></button>
            <code v-if="digests[i]">{{ digests[i] }}</code>
          </div>
          <div v-if="files.length" class="flex justify-between text-sm">
            <span
              >{{
                bytes < mib ? Math.ceil(bytes / 1024) + ' KiB' : (bytes / mib).toFixed(2) + ' MiB'
              }}
              / 4 MiB</span
            ><button @click="remove()">Clear files</button>
          </div>
        </template>
      </fieldset>
      <fieldset :disabled="running" class="sliders">
        <span v-if="upload"
          >Files / tasks <b>{{ tasks }}</b></span
        >
        <label v-else
          >Tasks <b>{{ tasks }}</b
          ><input type="range" min="1" max="24" v-model.number="generated"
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
        <button v-if="!running" :disabled="!tasks" class="primary" @click="run">
          <Play :size="16" fill="currentColor" />{{ digest ? 'Run again' : 'Run Java' }}
        </button>
        <button v-else class="secondary" @click="cancel"><Square :size="14" />Cancel</button>
        <span role="status" class="flex items-center gap-2"
          ><CircleCheck v-if="digest" :size="18" color="#16b398" />{{
            message || (upload ? 'One task per image · SHA-256' : 'Seed 42 · 1 KB per task')
          }}</span
        >
        <span v-if="running" class="ml-auto">{{ log.length }} / {{ 2 * tasks }} tasks</span>
      </div>
    </div>
    <div class="results">
      <div class="legend">
        {{ workerPid ? 'Worker JVM · PID ' + workerPid : 'One isolated JVM per run' }} ·
        <RouterLink to="/project">How it works →</RouterLink>
      </div>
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
              <td>{{ upload ? files[t.task]?.name : t.task }}</td>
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
        hashing and executor setup. Starting the worker JVM and transferring inputs happen before
        timing. Thread.sleep models a delay without transferring data.
      </p>
      <p v-if="!origin && !java && !connecting">
        Start the local API after building with ./mvnw verify. Estimates work offline.
      </p>
      <pre v-if="!origin && !java && !connecting">
java -jar backend/lab-api/target/thread-lab-api.jar</pre
      >
      <p v-if="upload">
        Each task hashes the original image bytes after the simulated wait. The two phases share one
        batch. A matching digest confirms they processed identical content. No resizing or thumbnail
        generation runs yet.
      </p>
      <template v-else
        ><p>Repeat this batch with the CLI</p>
        <pre>
java -jar backend/lab-runner/target/thread-lab.jar {{ tasks }} {{ workers }} {{ delay }}</pre
        >
        <a :href="lab" target="_blank" rel="noopener">Open the Java lab ↗</a></template
      >
    </div>
  </div>
</template>
<style scoped>
.inputs {
  min-width: 0;
  margin-bottom: 22px;
}
.modes {
  display: flex;
  gap: 3px;
  background: var(--side);
  border: 1px solid var(--line);
  padding: 4px;
  border-radius: 10px;
  width: fit-content;
  max-width: 100%;
}
.modes button {
  padding: 8px 12px;
  font-size: 14px;
  font-weight: 600;
  border-radius: 7px;
}
.modes [aria-pressed='true'] {
  background: var(--brand);
  color: var(--paper);
}
.drop {
  display: grid;
  justify-items: center;
  text-align: center;
  border: 1px dashed var(--brand);
  border-radius: 12px;
  padding: 24px 12px;
  color: var(--brand);
  margin: 18px 0 10px;
  cursor: pointer;
  font-size: 14px;
  gap: 6px;
}
.drop:focus-within,
.drop:hover,
.dragging {
  background: var(--tint);
}
.drop span,
.privacy {
  font-size: 13px;
  color: var(--muted);
}
[role='alert'] {
  color: var(--brand);
  font-weight: 600;
}
.file-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto auto;
  align-items: center;
  gap: 10px;
  border-bottom: 1px solid var(--line);
  padding: 10px 0;
  margin-bottom: 10px;
  overflow-wrap: anywhere;
  font-size: 14px;
}
.file-row code {
  grid-column: 1/-1;
  font-size: 12px;
  color: var(--brand);
}
.file-row button {
  padding: 6px;
}
</style>
