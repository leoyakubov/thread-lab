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
  computeStartMs: number
  computeEndMs: number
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
const profiles = [
  {
    key: 'IO',
    name: 'I/O-heavy',
    detail: 'Wait → hash',
    tip: 'Can workers overlap the waits? Try one worker, then four.',
  },
  {
    key: 'CPU',
    name: 'CPU-heavy',
    detail: 'Hash → repeated computation',
    tip: 'No artificial waits. Increase workers until setup and contention outweigh useful work.',
  },
  {
    key: 'MIXED',
    name: 'Mixed',
    detail: 'Wait → compute → wait',
    tip: 'Split one wait budget across input and output. Keep the intensity fixed and vary the delay.',
  },
] as const
type Mode = (typeof profiles)[number]['key']
const mode = ref<Mode>('IO')
const size = ref(1)
const strength = ref(5)
const maxWait = computed(() => (mode.value === 'MIXED' ? 300 : 500))
const wait = computed(() => (mode.value === 'CPU' ? 0 : Math.min(delay.value, maxWait.value)))
const intensity = computed(() => (mode.value === 'IO' ? 0 : strength.value))
const config = computed(() => ({
  profile: mode.value,
  tasks: tasks.value,
  workers: workers.value,
  waitMs: wait.value,
  intensity: intensity.value,
  sizeKiB: upload.value ? 1 : size.value,
}))
type Settings = typeof config.value
type Report = { settings: Settings; sequential: number; pool: number; uploaded: boolean }
const reports = ref<Report[]>([])
const storageKey = 'threadlab.builder.v1'
const saveMessage = ref('')
function loadSaved(): Settings | null {
  try {
    const s = JSON.parse(localStorage.getItem(storageKey) || 'null')
    if (!s || !profiles.some((p) => p.key === s.profile)) return null
    const inRange = (n: number, min: number, max: number) =>
      Number.isInteger(n) && n >= min && n <= max
    if (!inRange(s.tasks, 1, 24) || !inRange(s.workers, 1, 8) || !inRange(s.sizeKiB, 1, 128))
      return null
    if (
      s.profile === 'CPU'
        ? s.waitMs !== 0
        : !inRange(s.waitMs, 10, s.profile === 'MIXED' ? 300 : 500) || s.waitMs % 10 !== 0
    )
      return null
    if (s.profile === 'IO' ? s.intensity !== 0 : !inRange(s.intensity, 1, 10)) return null
    return s
  } catch {
    return null
  }
}
const saved = ref(loadSaved())
function save() {
  try {
    localStorage.setItem(storageKey, JSON.stringify(config.value))
    saved.value = config.value
    saveMessage.value = 'Saved in this browser.'
  } catch {
    saveMessage.value = 'Browser storage is unavailable.'
  }
}
function apply(s: Settings) {
  upload.value = false
  mode.value = s.profile
  workers.value = s.workers
  generated.value = s.tasks
  delay.value = s.waitMs || 100
  strength.value = s.intensity || 5
  size.value = s.sizeKiB
  reset()
  document.getElementById('builder')?.scrollIntoView({ block: 'start' })
}
function stageStyle(t: Task) {
  const duration = t.endMs - t.startMs
  if (!duration || mode.value === 'CPU' || t.computeStartMs === undefined)
    return { background: '#61e5c2' }
  const start = ((t.computeStartMs - t.startMs) * 100) / duration
  const end = mode.value === 'IO' ? 100 : ((t.computeEndMs - t.startMs) * 100) / duration
  return {
    background:
      'linear-gradient(to right,#637798 0% ' +
      start +
      '%, #61e5c2 ' +
      start +
      '% ' +
      end +
      '%, #efb661 ' +
      end +
      '% 100%)',
  }
}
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
  Math.max(1, tasks.value * wait.value, ...log.value.map((t) => t.endMs)),
)
const threads = computed(() => [...new Set(log.value.map((t) => t.thread))])
let controller: AbortController | undefined

const connecting = ref(true)
checkJvm()
  .then((version) => (java.value = version))
  .catch(() => {})
  .finally(() => (connecting.value = false))
function reset() {
  saveMessage.value = ''
  workerPid.value = undefined
  digests.value = []
  log.value = []
  times.value = {}
  message.value = ''
  digest.value = ''
}
watch([files, upload, generated, workers, delay, mode, size, strength], reset)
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
    const settings = config.value
    let path = '/api/runs'
    let body: object = settings
    if (upload.value) {
      const data = new FormData()
      files.value.forEach((file, i) => data.append('files', file, 'image-' + i))
      path +=
        '/images?workers=' +
        settings.workers +
        '&waitMs=' +
        settings.waitMs +
        '&profile=' +
        settings.profile +
        '&intensity=' +
        settings.intensity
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
          if (times.value.sequential && times.value.pool) {
            reports.value.unshift({
              settings,
              uploaded: upload.value,
              sequential: times.value.sequential,
              pool: times.value.pool,
            })
            reports.value.length = Math.min(5, reports.value.length)
          }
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
      Run one batch sequentially and on a fixed thread pool. Compare elapsed time and throughput
      after Java verifies both results.
    </p>
    <div class="box" id="builder">
      <fieldset v-if="!embedded" :disabled="running" class="inputs">
        <legend class="kicker">Experiment Builder</legend>
        <div class="profiles">
          <button
            :aria-label="p.name"
            v-for="p in profiles"
            :key="p.key"
            :aria-pressed="mode === p.key"
            @click="mode = p.key"
          >
            <strong>{{ p.name }}</strong
            ><span>{{ p.detail }}</span>
          </button>
        </div>
        <p class="hint">{{ profiles.find((p) => p.key === mode)?.tip }}</p>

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
        <label v-if="!embedded && !upload"
          >Input size <b>{{ size }} KiB</b
          ><input type="range" min="1" max="128" v-model.number="size"
        /></label>
        <label v-if="mode !== 'IO'"
          >CPU intensity <b>{{ strength }} / 10</b
          ><input type="range" min="1" max="10" v-model.number="strength"
        /></label>
        <label v-if="mode !== 'CPU'"
          >Wait per task <b>{{ wait }} ms</b
          ><input
            type="range"
            min="10"
            :max="maxWait"
            step="10"
            :value="wait"
            @input="delay = Number(($event.target as HTMLInputElement).value)"
        /></label>
      </fieldset>
      <div v-if="!embedded" class="plan">
        <strong
          >{{ tasks }} tasks · {{ workers }} workers · {{ intensity * 100 }} extra rounds per
          task</strong
        >
        <div v-if="intensity">
          Each extra round hashes the preceding digest and a 4 KiB block. This controls work
          independently of file size.
        </div>
        <div v-if="mode === 'MIXED'">
          {{ wait / 2 }} ms input wait + compute + {{ wait / 2 }} ms output wait
        </div>
        <div v-if="!upload" class="actions">
          <button :disabled="running" @click="save">Save setup</button>
          <button v-if="saved" :disabled="running" @click="apply(saved)">Load saved setup</button>
          <small aria-live="polite">{{ saveMessage }}</small>
        </div>
      </div>
      <div class="run-row">
        <button v-if="!running" :disabled="!tasks" class="primary" @click="run">
          <Play :size="16" fill="currentColor" />{{ digest ? 'Run again' : 'Run Java' }}
        </button>
        <button v-else class="secondary" @click="cancel"><Square :size="14" />Cancel</button>
        <span role="status" class="flex items-center gap-2"
          ><CircleCheck v-if="digest" :size="18" color="#16b398" />{{
            message ||
            (upload ? 'One task per image · SHA-256' : 'Seed 42 · ' + size + ' KiB per task')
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
              ...stageStyle(t),
              left: (100 * t.startMs) / horizon + '%',
              width: (100 * (t.endMs - t.startMs)) / horizon + '%',
            }"
          ></i>
        </div>
      </div>
      <div class="legend">
        Each strategy starts at its own time zero.
        <div class="keys">
          <span class="read" v-if="mode !== 'CPU'">Input wait</span><span>Compute</span
          ><span class="write" v-if="mode === 'MIXED'">Output wait</span>
        </div>
      </div>
    </div>
    <div class="comparison">
      <div v-for="phase in phases" :key="phase" class="box">
        <div>{{ phase === 'sequential' ? 'Sequential' : 'Fixed pool' }}</div>
        <strong>{{ times[phase]?.toFixed(2) ?? '—' }} ms</strong>
        <span>Estimated wait · {{ (phase === 'pool' ? waves : tasks) * wait }} ms</span>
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
              <th>Strategy</th>
              <th>Thread</th>
              <th>Input wait (ms)</th>
              <th>Compute (ms)</th>
              <th>Output wait (ms)</th>
              <th>Start (ms)</th>
              <th>End (ms)</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="t in log" :key="t.phase + t.task">
              <td>{{ upload ? files[t.task]?.name : t.task }}</td>
              <td>{{ t.phase }}</td>
              <td>{{ t.thread }}</td>
              <td>{{ mode === 'CPU' ? '—' : (t.computeStartMs - t.startMs).toFixed(2) }}</td>
              <td>{{ (t.computeEndMs - t.computeStartMs).toFixed(2) }}</td>
              <td>{{ mode === 'MIXED' ? (t.endMs - t.computeEndMs).toFixed(2) : '—' }}</td>
              <td>{{ t.startMs.toFixed(2) }}</td>
              <td>{{ t.endMs.toFixed(2) }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </details>
    <section v-if="!embedded && reports.length" class="prose recent">
      <h2>Compare recent runs</h2>
      <p>
        Last five verified batches in this view. Times are in milliseconds. Uploaded batches can
        contain different files. Reuse a generated setup to change one variable.
      </p>
      <div class="overflow-auto">
        <table>
          <thead>
            <tr>
              <th>Profile</th>
              <th>Inputs</th>
              <th>Workers</th>
              <th>Wait</th>
              <th>Intensity</th>
              <th>Sequential</th>
              <th>Pool</th>
              <th>Speedup</th>
              <th>Setup</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(r, i) in reports" :key="i">
              <td>{{ r.settings.profile }}</td>
              <td>
                {{ r.settings.tasks }} × {{ r.uploaded ? 'image' : r.settings.sizeKiB + ' KiB' }}
              </td>
              <td>{{ r.settings.workers }}</td>
              <td>{{ r.settings.waitMs }}</td>
              <td>{{ r.settings.intensity }}</td>
              <td>{{ r.sequential.toFixed(2) }}</td>
              <td>{{ r.pool.toFixed(2) }}</td>
              <td>{{ (r.sequential / r.pool).toFixed(2) }}×</td>
              <td>
                <button v-if="!r.uploaded" :disabled="running" @click="apply(r.settings)">
                  Reuse</button
                ><span v-else>—</span>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
    <div class="prose">
      <h2>How to read the results</h2>
      <p>
        {{ tasks }} tasks fit into {{ waves }} {{ waves === 1 ? 'wave' : 'waves' }} of up to
        {{ workers }} workers. The estimate counts waits only. JVM measurements include scheduling,
        hashing and executor setup. Starting the worker JVM and transferring inputs happen before
        timing. Thread.sleep models a delay without transferring data. Compute is elapsed wall time
        for hashing, including any scheduling delays. It does not measure CPU utilization.
      </p>
      <p v-if="!embedded">
        Sequential always runs first. JVM warmup can make the second phase look faster, especially
        on small CPU batches. Repeat runs before drawing conclusions.
      </p>
      <p v-if="!origin && !java && !connecting">
        Start the local API after building with ./mvnw verify. Estimates work offline.
      </p>
      <pre v-if="!origin && !java && !connecting">
java -jar backend/lab-api/target/thread-lab-api.jar</pre
      >
      <p v-if="upload">
        Each task hashes the original image bytes once for the file digest. The two phases share one
        batch. A matching digest confirms they processed identical content. No resizing or thumbnail
        generation runs yet.
      </p>
      <template v-else
        ><p>Repeat this batch with the CLI</p>
        <pre>
java -jar backend/lab-runner/target/thread-lab.jar {{ tasks }} {{ workers }} {{ wait }} {{
            mode
          }} {{ intensity }} {{ size }}</pre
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

#builder {
  scroll-margin-top: calc(var(--head) + 16px);
}
.profiles {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
  margin-top: 14px;
}
.profiles button {
  text-align: left;
  background: var(--side);
  border: 1px solid var(--line);
  border-radius: 12px;
  padding: 14px;
}
.profiles span,
.hint,
.plan {
  display: block;
  font-size: 13px;
}
.profiles button[aria-pressed='true'] {
  border-color: var(--brand);
  background: var(--tint);
  color: var(--brand);
}
.plan {
  margin-top: 20px;
  background: var(--side);
  border-radius: 10px;
  padding: 12px 16px;
}
.actions,
.keys {
  display: flex;
  gap: 16px;
  flex-wrap: wrap;
  margin-top: 6px;
}
.actions button,
.recent button {
  color: var(--brand);
  font-weight: 600;
}
.keys span {
  font-size: 12px;
}
.keys span::before {
  content: '';
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: 2px;
  margin-right: 6px;
  background: #61e5c2;
}
.keys .read::before {
  background: #637798;
}
.keys .write::before {
  background: #efb661;
}
.lane i {
  border: 0;
}
.profiles strong {
  font-weight: 650;
}
.hint {
  margin-bottom: 18px;
}
.inputs {
  margin-inline: 0;
}
.lane i {
  min-width: 1px;
  background: #61e5c2;
}
.recent table {
  white-space: nowrap;
}
@media (max-width: 640px) {
  .profiles {
    grid-template-columns: 1fr;
    gap: 6px;
  }
  .profiles button {
    padding: 8px 12px;
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
  }
  .profiles span {
    font-size: 11px;
  }
  .profiles strong {
    font-size: 14px;
  }
}
</style>
