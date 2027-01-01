<script setup lang="ts">
import { computed, onUnmounted, ref } from 'vue'
import {
  Workflow,
  Play,
  Pause,
  RotateCcw,
  StepForward,
  StepBack,
  ArrowRight,
  LockKeyhole,
  Flag,
} from '@lucide/vue'
import { streamRun, BusyError, origin } from './api'

import MemoryTrace from './MemoryTrace.vue'
interface Step {
  actor: string
  action: string
  value: string
  detail: string
  amount: number
}
const props = defineProps<{
  memory: boolean
  slug: string
  prediction: string
  choices: string[]
  expected: number
  answer: string
}>()
const predictionIndex = ref(-1)
const points = ref<Step[]>([])
const cursor = ref(0)
const current = computed(() => points.value[cursor.value])
const past = computed(() => points.value.slice(0, cursor.value + 1))
const last = computed(() => cursor.value === points.value.length - 1)
const playing = ref(false)
const busy = ref(false)
const status = ref('')
const version = ref(0)
const nestedProbe = ['deadlocks', 'daemon-threads'].includes(props.slug)
const explanations: Record<string, string> = {
  interruption: 'Follow the interrupt flag through the exception handler.',
  'daemon-threads': 'Compare two child JVMs as their main threads return.',
  'thread-priorities': 'Three priorities race to one checkpoint in each round.',
  'thread-per-task': 'Four generated files, four threads, four digests.',
  'race-conditions': 'Track the local copies and the shared counter.',
  synchronized: 'Inspect two increments under one monitor.',
  'lock-contention': 'Compare the same delay inside and outside a monitor.',
  deadlocks: 'Compare opposite lock order with a shared lock order.',
  'producer-consumer': 'Follow four items through a two-slot FIFO buffer.',
}
const queue = computed<number[]>(() =>
  props.slug === 'producer-consumer' && current.value ? JSON.parse(current.value.value) : [],
)
const peak = computed(() => Math.max(1, ...points.value.map((p) => p.amount)))
const groups = computed(() => [...new Set(points.value.map((step) => step.actor))])
function byActor(actor: string) {
  return past.value.filter((step) => step.actor === actor)
}
function latest(actor: string) {
  return byActor(actor).at(-1)
}
let timer: number | undefined
let controller: AbortController | undefined
let runId = ''
function pause() {
  window.clearInterval(timer)
  playing.value = false
}
function select(n: number) {
  pause()
  cursor.value = n
}
function play() {
  if (playing.value) return pause()
  if (last.value) cursor.value = 0
  playing.value = true
  timer = window.setInterval(() => {
    cursor.value++
    if (last.value) pause()
  }, 950)
}
function reset() {
  select(0)
  points.value = []
  predictionIndex.value = -1
  status.value = ''
}
function cancel() {
  controller?.abort()
  if (runId)
    void fetch(origin + '/api/runs/' + runId, { method: 'DELETE', keepalive: true }).catch(() => {})
}
async function run() {
  if (busy.value) return
  select(0)
  points.value = []
  busy.value = true
  status.value = 'Connecting to Java… The first run may take a minute.'
  controller = new AbortController()
  const signal = AbortSignal.any([controller.signal, AbortSignal.timeout(120000)])
  const trace: Step[] = []
  try {
    for await (const event of streamRun('/api/experiments/' + props.slug, {}, signal)) {
      if (event.type === 'start') {
        version.value = event.java
        runId = event.id
        status.value = nestedProbe
          ? 'Running a nested JVM probe…'
          : 'Running on Java ' + event.java + '…'
      } else if (event.type === 'observation') {
        const p = event.point
        if (
          !p ||
          ![p.actor, p.action, p.value, p.detail].every((s) => typeof s === 'string') ||
          !Number.isFinite(p.amount)
        )
          throw Error()
        trace.push(p)
        status.value = p.actor + ' · ' + p.action
      } else if (event.type === 'verified' && trace.length) {
        if (signal.aborted) return
        points.value = trace
        status.value = ''
        if (matchMedia('(prefers-reduced-motion: reduce)').matches) cursor.value = trace.length - 1
        else play()
        return
      } else throw Error()
    }
  } catch (error) {
    status.value = controller.signal.aborted
      ? 'Run cancelled.'
      : error instanceof BusyError
        ? 'Demo busy. Try again in a minute.'
        : 'No complete trace. Retry or read the lesson below.'
  } finally {
    runId = ''
    busy.value = false
  }
}
onUnmounted(() => {
  pause()
  cancel()
})
</script>

<template>
  <section class="timeline classic" aria-label="Live demo">
    <div class="sim-title flex items-center gap-2">
      <Workflow :size="17" />Live demo
      <span class="ml-auto">{{
        current
          ? 'Java ' + version + ' · Event replay'
          : nestedProbe
            ? 'Nested JVM probe'
            : 'Isolated JVM'
      }}</span>
    </div>
    <div class="pad">
      <fieldset :disabled="busy || !!current">
        <legend>{{ prediction }}</legend>
        <div class="flex flex-wrap gap-2">
          <button
            v-for="(label, i) in choices"
            :key="label"
            :aria-pressed="predictionIndex === i"
            @click="predictionIndex = i"
          >
            {{ label }}
          </button>
        </div>
      </fieldset>
      <template v-if="current">
        <div class="stage">
          <MemoryTrace v-if="memory" :points="points" :cursor="cursor" :slug="slug" />
          <div v-else-if="slug === 'producer-consumer'" class="flow">
            <div :class="{ lit: current.actor === 'Producer' }">Producer</div>
            <ArrowRight />
            <div class="stack">
              <small>Front · {{ queue.length }}/2</small>
              <div class="slots">
                <strong v-for="i in 2" :key="i" :class="{ filled: queue[i - 1] !== undefined }">{{
                  queue[i - 1] ?? '·'
                }}</strong>
              </div>
            </div>
            <ArrowRight />
            <div :class="{ lit: current.actor === 'Consumer' }">Consumer</div>
          </div>
          <div v-else-if="slug === 'race-conditions' || slug === 'synchronized'" class="flow">
            <template v-for="actor in ['A', 'B']" :key="actor">
              <div v-if="actor === 'B'" class="stack counter">
                <small>{{ slug === 'synchronized' ? 'One monitor' : 'Shared count' }}</small>
                <strong>{{ current.value }}</strong>
              </div>
              <div class="stack" :class="{ lit: current.actor === actor }">
                <small>Worker {{ actor }}</small>
                <strong>{{ latest(actor)?.value ?? '–' }}</strong>
                <small>{{ latest(actor)?.action ?? 'Ready' }}</small>
              </div>
            </template>
          </div>
          <div v-else-if="slug === 'deadlocks'" class="lock-map">
            <div
              v-for="(actor, i) in ['Left', 'Right']"
              :key="actor"
              :class="{ danger: cursor === 2, lit: cursor === 4 }"
            >
              <b>{{ actor }}</b>
              <span><LockKeyhole />{{ i === 0 || cursor >= 3 ? 'A' : 'B' }}</span>
              <ArrowRight />
              <span><LockKeyhole />{{ i === 0 || cursor >= 3 ? 'B' : 'A' }}</span>
              <small>{{
                cursor >= 3 ? (last ? 'Joined' : 'Ordered') : cursor >= i ? 'Blocked' : '…'
              }}</small>
            </div>
          </div>
          <div v-else-if="slug === 'thread-priorities' || slug === 'daemon-threads'" class="rounds">
            <div v-for="actor in groups" :key="actor">
              <b>{{ actor }}</b>
              <span
                v-for="n in 3"
                :key="n"
                :class="{ lit: current.actor === actor && byActor(actor).length === n }"
                >{{ byActor(actor)[n - 1]?.value ?? '·' }}</span
              >
            </div>
          </div>
          <div v-else-if="slug === 'interruption'" class="flag-view">
            <Flag :size="30" :class="{ raised: current.amount === 1 }" />
            <div>
              <small>{{ current.actor }} · {{ current.action }}</small
              ><strong>{{ current.value }}</strong>
            </div>
          </div>
          <div v-else class="bars">
            <div
              v-for="(p, i) in points"
              :key="i"
              :class="{ pending: i > cursor, chosen: i === cursor }"
            >
              <span>{{ p.actor }} · {{ p.action }}</span>
              <div><i :style="{ width: (100 * p.amount) / peak + '%' }"></i></div>
              <b>{{ p.value }}</b>
            </div>
          </div>
        </div>
        <div class="stepper" aria-label="Recorded steps">
          <button
            v-for="(point, i) in points"
            :key="i"
            :aria-label="'Step ' + (i + 1) + ' · ' + point.action"
            :aria-current="cursor === i ? 'step' : undefined"
            :class="{ past: i < cursor }"
            @click="select(i)"
          >
            {{ i + 1 }}
          </button>
        </div>
        <div class="note" role="status">
          <b
            >{{ cursor + 1 }}/{{ points.length }} · {{ current.actor }} · {{ current.action }} →
            {{ current.value }}</b
          >
          <div>{{ current.detail }}</div>
        </div>
      </template>
      <p v-else class="note" role="status">
        {{
          status ||
          explanations[slug] ||
          'Make a prediction, then replay observations from a fresh Java run.'
        }}
      </p>
      <div class="flex items-center flex-wrap gap-2">
        <button class="primary" :disabled="busy" @click="run">
          <Play :size="14" />{{ busy ? 'Running…' : current ? 'Run again' : 'Run Java' }}
        </button>
        <button v-if="busy" @click="cancel">Cancel</button>
        <template v-if="current">
          <button @click="play">
            <Pause v-if="playing" :size="14" /><RotateCcw v-else :size="14" />{{
              playing ? 'Pause' : last ? 'Replay' : 'Resume'
            }}
          </button>
          <button :disabled="cursor === 0" @click="select(cursor - 1)" aria-label="Previous step">
            <StepBack :size="15" />
          </button>
          <button :disabled="last" @click="select(cursor + 1)" aria-label="Next step">
            <StepForward :size="15" />
          </button>
        </template>
      </div>
    </div>
  </section>
  <section class="box" v-if="current">
    <h2>
      {{
        predictionIndex < 0
          ? 'Observed result'
          : predictionIndex === expected
            ? 'Correct prediction'
            : 'Compare your prediction'
      }}
    </h2>
    <p>{{ answer }}</p>
    <details>
      <summary>JVM observations · {{ points.length }} steps</summary>
      <button
        v-for="(p, i) in points"
        :key="i"
        class="record"
        :aria-current="i === cursor ? 'step' : undefined"
        @click="select(i)"
      >
        <strong>{{ i + 1 }}. {{ p.actor }} · {{ p.action }} → {{ p.value }}</strong>
        <span>{{ p.detail }}</span>
      </button>
    </details>
    <button class="complete mt-3" @click="reset">Reset prediction</button>
  </section>
</template>
<style scoped>
.classic {
  font-size: 14px;
  --mint: #5be3c3;
  --light: #c5d2ec;
}
.pad {
  padding: 20px clamp(14px, 3vw, 24px);
}
legend {
  font-weight: 550;
  margin-bottom: 12px;
}
.classic button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  border-radius: 8px;
  min-height: 36px;
  font-size: 13px;
}
.classic button:not(.primary) {
  border: 1px solid #48536a;
  padding: 5px 11px;
  color: #dce4fa;
}
.classic button[aria-pressed='true'],
.classic button:not(.primary):enabled:hover {
  background: #343664;
  border-color: #aba6ff;
  color: white;
  opacity: 1;
}
.note {
  font-size: 13px;
  color: var(--light);
  margin: 15px 0;
  line-height: 1.7;
}
.note b {
  color: white;
  font: 500 13px var(--mono);
}
.stage {
  margin: 18px 0;
  padding: 20px 0;
  border-block: 1px solid #ffffff18;
  background: radial-gradient(#ffffff13 1px, transparent 1px) 0 0/14px 14px;
}
.flow,
.slots,
.flag-view {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: clamp(5px, 1vw, 16px);
}
.flow > div,
.rounds span,
.lock-map > div,
.flag-view {
  border: 1px solid #435171;
  border-radius: 10px;
  background: #1a243a;
  padding: 12px;
  color: var(--light);
  text-align: center;
}
.flow > svg {
  color: var(--mint);
  width: 17px;
}
.stack {
  display: grid;
  gap: 6px;
  flex: 1;
}
.stage small {
  font-size: 12px;
}
.stage strong {
  font: 600 20px var(--mono);
  color: white;
}
.slots strong {
  flex: 1;
  border: 1px dashed #64789c;
  border-radius: 6px;
  padding: 4px;
}
.slots strong.filled {
  background: var(--mint);
  color: #11233b;
}
.stage .lit,
.stage .counter,
.stage .raised {
  border-color: var(--mint);
  color: var(--mint);
  background: #153d40;
}
.stage .danger {
  border-color: #ff988e;
  color: #ffb0ab;
}
.lock-map,
.rounds,
.bars {
  display: grid;
  gap: 8px;
}
.lock-map > div,
.rounds > div,
.bars > div {
  display: grid;
  align-items: center;
  gap: 8px;
  grid-template-columns: 1fr 1fr 1fr 1fr;
}
.lock-map > div {
  grid-template-columns: 1fr 1fr 20px 1fr 1fr;
}
.lock-map span {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
}
.lock-map svg {
  width: 15px;
}
.rounds span {
  font: 500 13px var(--mono);
  padding: 8px 0;
}
.flag-view {
  gap: 24px;
}
.flag-view strong {
  display: block;
  margin-top: 6px;
}
.bars > div {
  grid-template-columns: 155px 1fr 96px;
  font-size: 12px;
  color: var(--light);
}
.bars b {
  text-align: right;
  font: 500 12px var(--mono);
}
.bars .pending {
  opacity: 0.55;
}
.bars .chosen {
  color: var(--mint);
}
.bars i {
  display: block;
  height: 10px;
  border-radius: 5px;
  background: var(--mint);
}
.bars span {
  overflow-wrap: anywhere;
}
.stepper {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(30px, 1fr));
  gap: 5px;
}
.classic .stepper button:not(.primary) {
  padding: 0;
  min-height: 30px;
  min-width: 28px;
  font: 12px var(--mono);
}
.classic .stepper button.past {
  background: #254055;
}
.classic .stepper button[aria-current] {
  background: var(--mint);
  color: #0c2634;
}
.record {
  display: grid;
  text-align: left;
  width: 100%;
  font-size: 13px;
  border-bottom: 1px solid var(--line);
  padding: 8px;
}
.record[aria-current] {
  background: var(--tint);
}
@media (max-width: 560px) {
  .classic button:not(.primary),
  .classic .primary {
    padding: 5px 8px;
    font-size: 12px;
  }
  .stage,
  .stage small,
  .rounds span {
    font-size: 11px;
  }
  .flow > div,
  .lock-map > div {
    padding: 8px 4px;
  }
  .stage strong {
    font-size: 15px;
  }
  .slots {
    gap: 3px;
  }
  .bars > div {
    grid-template-columns: 105px 1fr 75px;
    font-size: 11px;
    gap: 4px;
  }
  .bars b {
    font-size: 10px;
  }
  .rounds > div {
    gap: 4px;
  }
}
</style>
