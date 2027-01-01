<script setup lang="ts">
import { computed, ref, onUnmounted } from 'vue'
import { Play, Pause, RotateCcw, StepForward, Workflow } from '@lucide/vue'
import { BusyError, streamRun } from './api'

defineProps<{ prediction: string; answer: string }>()
interface Timing {
  phase: 'immediate' | 'batch'
  worker: string
  delayMs: number
  sleepStartMs: number
  sleepEndMs: number
  joinStartMs: number
  joinEndMs: number
}
const choice = ref(-1)
const points = ref<Timing[]>([])
const version = ref<number>()
const running = ref(false)
const message = ref('')
const cursor = ref(0)
const playing = ref(false)
const groups = computed(() => [
  { name: 'Join immediately', rows: points.value.slice(0, 3) },
  { name: 'Start all first', rows: points.value.slice(3) },
])
const end = computed(() => Math.ceil(Math.max(1, ...points.value.map((p) => p.joinEndMs))))
const complete = computed(() => cursor.value >= end.value)
const percent = (ms: number) => (100 * ms) / end.value + '%'
const bar = (from: number, to: number) => ({ left: percent(from), width: percent(to - from) })
const ms = (value: number) => value.toFixed(2) + ' ms'
const count = (rows: Timing[]) =>
  rows.filter((p) => p.sleepStartMs <= cursor.value && cursor.value < p.sleepEndMs).length
let frame = 0
let controller: AbortController | undefined

function pause() {
  cancelAnimationFrame(frame)
  playing.value = false
}
function seek(time: number) {
  pause()
  cursor.value = Math.min(end.value, time)
}
function play() {
  if (playing.value) return pause()
  if (complete.value) cursor.value = 0
  const start = performance.now()
  const from = cursor.value
  playing.value = true
  function advance(now: number) {
    cursor.value = Math.min(end.value, from + Math.max(0, now - start) / 8)
    if (complete.value) pause()
    else frame = requestAnimationFrame(advance)
  }
  frame = requestAnimationFrame(advance)
}
function reset() {
  pause()
  cursor.value = 0
  points.value = []
  choice.value = -1
  message.value = ''
}
async function run() {
  if (running.value) return
  pause()
  points.value = []
  cursor.value = 0
  running.value = true
  message.value = 'Connecting to the JVM… A cold start may take a minute.'
  controller = new AbortController()
  const signal = AbortSignal.any([controller.signal, AbortSignal.timeout(120000)])
  const result: Timing[] = []
  try {
    for await (const event of streamRun('/api/experiments/sleep-and-join', {}, signal)) {
      if (event.type === 'start') {
        version.value = event.java
        message.value = 'Running with a join after each start…'
      }
      if (event.type === 'observation') {
        result.push(event.point)
        message.value =
          result.length < 3
            ? 'Joined ' + result.length + ' of 3 workers…'
            : 'Measuring the second batch…'
      }
      if (event.type === 'failed' || event.type === 'cancelled') throw Error()
      if (event.type === 'verified') {
        if (
          result.length !== 6 ||
          result.some(
            (p, i) =>
              p.phase !== (i < 3 ? 'immediate' : 'batch') ||
              p.worker !== 'worker-' + ((i % 3) + 1) ||
              ![p.sleepStartMs, p.sleepEndMs, p.joinStartMs, p.joinEndMs].every(Number.isFinite) ||
              p.joinEndMs < p.sleepEndMs ||
              p.sleepEndMs < p.sleepStartMs ||
              p.joinEndMs < p.joinStartMs,
          )
        )
          throw Error()
        if (signal.aborted) return
        points.value = result
        message.value = ''
        if (matchMedia('(prefers-reduced-motion: reduce)').matches) cursor.value = end.value
        else play()
        return
      }
    }
  } catch (error) {
    message.value =
      error instanceof BusyError
        ? 'The JVM is busy. Try again in a minute.'
        : 'No complete run received. Retry or read the example below.'
  } finally {
    running.value = false
  }
}
onUnmounted(() => {
  pause()
  controller?.abort()
})
</script>

<template>
  <section class="timeline join-demo" aria-label="Sleep and join live demo">
    <div class="sim-title flex items-center gap-2">
      <Workflow :size="17" /> Live demo
      <span class="ml-auto">{{
        points.length ? 'Java ' + version + ' · 8× slower replay' : '3 platform threads'
      }}</span>
    </div>
    <div class="inside">
      <fieldset :disabled="running || !!points.length">
        <legend>{{ prediction }}</legend>
        <div class="flex flex-wrap gap-2">
          <button
            v-for="(label, i) in ['Join immediately', 'Start all first', 'Neither']"
            :key="label"
            :aria-pressed="choice === i"
            @click="choice = i"
          >
            {{ label }}
          </button>
        </div>
      </fieldset>
      <template v-if="points.length">
        <div class="key flex flex-wrap gap-4">
          <span>Worker · sleep()</span><span>Caller · join()</span>
        </div>
        <div v-for="group in groups" :key="group.name" class="batch">
          <div class="flex items-center justify-between">
            <strong>{{ group.name }}</strong
            ><b>{{ ms(group.rows[2].joinEndMs) }}</b>
          </div>
          <div class="plot">
            <span>Caller</span>
            <div class="track">
              <i
                class="join-bar"
                v-for="p in group.rows"
                :key="p.worker"
                :style="bar(p.joinStartMs, p.joinEndMs)"
                :title="'Join ' + p.worker + ' · ' + ms(p.joinEndMs - p.joinStartMs)"
              ></i>
            </div>
            <template v-for="p in group.rows" :key="p.worker">
              <span>{{ p.worker }}</span>
              <div class="track">
                <i
                  :style="bar(p.sleepStartMs, p.sleepEndMs)"
                  :title="'Sleep · ' + ms(p.sleepEndMs - p.sleepStartMs)"
                ></i>
              </div>
            </template>
            <div class="ruler"><div class="needle" :style="{ left: percent(cursor) }"></div></div>
          </div>
          <div class="axis">
            <span>0</span><span>{{ count(group.rows) }} sleeping</span><span>{{ end }} ms</span>
          </div>
        </div>
        <div class="scrub">
          <span>{{ Math.round(cursor) }} ms</span>
          <input
            aria-label="Replay time in milliseconds"
            type="range"
            min="0"
            :max="end"
            :value="Math.round(cursor)"
            @input="seek(($event.target as HTMLInputElement).valueAsNumber)"
          />
        </div>
      </template>
      <div v-else class="delays flex justify-between">
        <span v-for="(delay, i) in [300, 200, 100]" :key="delay"
          >worker-{{ i + 1 }}<strong>{{ delay }} ms</strong></span
        >
      </div>
      <p role="status">
        {{
          message ||
          (points.length
            ? 'Both charts start at zero. Drag to compare the waits.'
            : 'Predict the result or run both batches on the JVM.')
        }}
      </p>
      <div class="flex flex-wrap items-center gap-2">
        <button class="primary" :disabled="running" @click="run">
          <Play :size="14" />{{ running ? 'Running…' : points.length ? 'Run again' : 'Run Java' }}
        </button>
        <template v-if="points.length">
          <button @click="play">
            <Pause v-if="playing" :size="14" /><RotateCcw v-else :size="14" />{{
              playing ? 'Pause' : complete ? 'Replay' : 'Resume'
            }}
          </button>
          <button :disabled="complete" @click="seek(Math.round(cursor) + 50)">
            <StepForward :size="14" />+50 ms
          </button>
        </template>
      </div>
    </div>
  </section>
  <section v-if="points.length" class="box join-result">
    <h2>
      {{
        choice < 0
          ? 'Observed result'
          : choice === 1
            ? 'Correct prediction'
            : 'Compare your prediction'
      }}
    </h2>
    <p>{{ answer }}</p>
    <details>
      <summary>Measured intervals</summary>
      <div v-for="group in groups" :key="group.name">
        <table>
          <caption>
            {{
              group.name
            }}
            · milliseconds
          </caption>
          <thead>
            <tr>
              <th>Worker</th>
              <th>Sleep window</th>
              <th>Join time</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="p in group.rows" :key="p.worker">
              <td>{{ p.worker }}</td>
              <td>{{ p.sleepStartMs.toFixed(1) }} – {{ p.sleepEndMs.toFixed(1) }}</td>
              <td>{{ (p.joinEndMs - p.joinStartMs).toFixed(3) }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </details>
    <button class="complete mt-3" @click="reset">Reset prediction</button>
  </section>
</template>

<style scoped>
.join-demo {
  font-size: 14px;
  --sleep: #50dbbd;
  --join: #aba4ff;
  --label: 78px;
}
.inside {
  padding: 20px clamp(14px, 3vw, 24px);
}
legend {
  font-weight: 550;
  margin-bottom: 12px;
}
button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  border-radius: 8px;
  min-height: 36px;
  font-size: 13px;
}
.join-demo button:not(.primary) {
  border: 1px solid #48536a;
  padding: 5px 11px;
  color: #dce4fa;
}
.join-demo button[aria-pressed='true'],
.join-demo button:not(.primary):enabled:hover {
  background: #343664;
  border-color: #aba6ff;
  color: white;
  opacity: 1;
}
.delays {
  padding: 20px 0;
  margin-top: 10px;
  font: 12px var(--mono);
  color: #bdcae2;
  text-align: center;
}
.delays strong {
  display: block;
  color: var(--sleep);
  font-size: 16px;
  margin-top: 5px;
}
.key,
.axis,
p {
  color: #bfcae3;
  font-size: 12px;
}
.key {
  margin: 20px 0 8px;
}
.key span:before {
  content: '';
  display: inline-block;
  width: 9px;
  height: 9px;
  background: var(--sleep);
  border-radius: 3px;
  margin-right: 6px;
}
.key span + span:before {
  background: var(--join);
}
.batch {
  border-top: 1px solid #ffffff21;
  padding: 11px 0;
}
.batch b,
.scrub span {
  font: 500 13px var(--mono);
  color: #e1e6ff;
}
.plot {
  position: relative;
  display: grid;
  grid-template-columns: var(--label) 1fr;
  align-items: center;
  row-gap: 5px;
  margin-top: 10px;
  font: 12px var(--mono);
  color: #c0cde7;
}
.track {
  position: relative;
  height: 14px;
  border-radius: 4px;
  background: #ffffff0a;
}
.track i {
  background: var(--sleep);
  height: 100%;
  border-radius: 4px;
  position: absolute;
}
.track .join-bar {
  background: var(--join);
  border-right: 1px solid #141a33;
}
.ruler {
  position: absolute;
  inset: 0 0 0 var(--label);
  pointer-events: none;
}
.needle {
  position: absolute;
  top: -3px;
  bottom: -3px;
  width: 2px;
  background: white;
  box-shadow: 0 0 6px #0d153a;
}
.axis {
  margin: 6px 0 0 var(--label);
  display: flex;
  justify-content: space-between;
  font-variant-numeric: tabular-nums;
}
.scrub {
  display: grid;
  grid-template-columns: var(--label) 1fr;
  align-items: center;
}
input {
  width: calc(100% + 16px);
  margin-left: -8px;
  accent-color: var(--sleep);
}
p {
  margin: 8px 0 14px;
}
.join-result p {
  font-size: inherit;
  color: inherit;
}
table {
  width: 100%;
  font-size: 13px;
  text-align: left;
  font-variant-numeric: tabular-nums;
}
caption {
  text-align: left;
  margin: 12px 0 4px;
  font-weight: 600;
}
td,
th {
  border-top: 1px solid var(--line);
  padding: 4px 0;
}
@media (max-width: 520px) {
  .join-demo {
    --label: 65px;
  }
  .join-demo button:not(.primary),
  .primary {
    padding: 5px 7px;
    font-size: 12px;
  }
  .plot,
  table,
  .axis {
    font-size: 11px;
  }
  .join-result {
    padding: 14px;
  }
}
</style>
