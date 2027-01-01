<script setup lang="ts">
import { computed, onUnmounted, ref } from 'vue'
import { Play, RotateCcw, Pause, StepForward, Workflow } from '@lucide/vue'
import LifecycleTrace from './LifecycleTrace.vue'
import ThreadTrace from './ThreadTrace.vue'
import { BusyError, streamRun } from './api'

const props = defineProps<{ prediction: string; answer: string; lifecycle: boolean }>()
type Point = { step: string; thread: string; threadId: number; workerState: string | null }
const states = ['NEW', 'RUNNABLE', 'BLOCKED', 'WAITING', 'TIMED_WAITING', 'TERMINATED']
const choices = props.lifecycle
  ? ['WAITING', 'BLOCKED', 'TIMED_WAITING']
  : ['Caller twice', 'Caller → worker', 'Worker twice']
const endpoint = props.lifecycle ? 'thread-lifecycle' : 'run-vs-start'
const last = props.lifecycle ? states.length - 1 : 4
const choice = ref(-1)
const trace = ref<Point[]>([])
const cursor = ref(-1)
const running = ref(false)
const playing = ref(false)
const message = ref('')
const version = ref<number>()
const finished = computed(() => cursor.value === last)
const point = computed(() => trace.value[cursor.value])
const labels = ['new', 'run()', 'start()', 'task', 'join()']
const descriptions = props.lifecycle
  ? [
      'The observer constructed the worker. Its task has not started.',
      'The worker samples itself while executing its task.',
      'The observer owns the monitor. The worker cannot enter synchronized yet.',
      'The worker acquired and released the monitor. It now needs resume.countDown().',
      'The second latch has a 10 s deadline. The observer opens it early.',
      'The task returned. The observer confirmed that the worker is no longer alive.',
    ]
  : [
      'The caller creates worker-1.',
      'The caller executes the task directly.',
      'The worker is still new just before start().',
      'The JVM runs the same task on worker-1.',
      'The caller returns from join().',
    ]
let timer: number | undefined
let controller: AbortController | undefined
function pause() {
  clearInterval(timer)
  playing.value = false
}
function next() {
  if (!finished.value) cursor.value++
  if (finished.value) pause()
}
function step() {
  pause()
  next()
}
function select(index: number) {
  pause()
  cursor.value = index
}
function reset() {
  trace.value = []
  cursor.value = -1
  choice.value = -1
}
function play() {
  if (playing.value) return pause()
  if (finished.value) cursor.value = 0
  playing.value = true
  timer = window.setInterval(next, 1100)
}
async function run() {
  if (running.value) return
  pause()
  trace.value = []
  cursor.value = -1
  running.value = true
  message.value = 'Connecting to the JVM… A cold start may take a minute.'
  controller = new AbortController()
  const signal = AbortSignal.any([controller.signal, AbortSignal.timeout(120000)])
  const points: Point[] = []
  try {
    for await (const event of streamRun('/api/experiments/' + endpoint, {}, signal)) {
      if (event.type === 'start') {
        version.value = event.java
        message.value = 'Collecting thread observations…'
      }
      if (event.type === 'observation') points.push(event.point)
      if (event.type === 'failed' || event.type === 'cancelled') throw Error()
      if (event.type === 'verified') {
        if (props.lifecycle) {
          if (
            points.length !== states.length ||
            points.some((p, i) => p.workerState !== states[i] || p.threadId !== points[0].threadId)
          )
            throw Error()
        } else if (points.map((p) => p.step).join() !== 'created,task,beforeStart,task,joined') {
          throw Error()
        }
        if (signal.aborted) return
        trace.value = points
        message.value = ''
        cursor.value = 0
        if (matchMedia('(prefers-reduced-motion: reduce)').matches) cursor.value = last
        else play()
        return
      }
    }
  } catch (error) {
    message.value =
      error instanceof BusyError
        ? 'The JVM is busy. Try again in a minute.'
        : 'No complete trace received. Retry or continue with the example below.'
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
  <section class="timeline experiment" aria-label="Live demo">
    <div class="sim-title flex items-center gap-2">
      <Workflow :size="17" /> Live demo
      <span class="ml-auto">{{
        trace.length ? 'Java ' + version + ' · Slow replay' : 'Platform thread'
      }}</span>
    </div>
    <div class="predict">
      <fieldset :disabled="running || !!trace.length">
        <legend>{{ prediction }}</legend>
        <div class="flex flex-wrap gap-2">
          <button
            v-for="(item, i) in choices"
            :key="item"
            :aria-pressed="choice === i"
            @click="choice = i"
          >
            {{ item }}
          </button>
        </div>
      </fieldset>
    </div>
    <LifecycleTrace
      v-if="lifecycle && trace.length"
      :states="trace.map((p) => p.workerState!)"
      :cursor="cursor"
      @select="select"
    />
    <ThreadTrace
      v-else-if="trace.length"
      :trace="trace"
      :labels="labels"
      :start-index="2"
      :cursor="cursor"
    />
    <div v-else-if="lifecycle" class="trace-preview">
      <code>new Thread</code><span>→</span><code>start()</code><span>→</span><code>join()</code>
    </div>
    <div v-else class="trace-preview">
      <code>worker.run()</code><span>→</span><code>worker.start()</code><span>→</span
      ><code>worker.join()</code>
    </div>
    <div class="trace-readout" role="status">
      <template v-if="point">
        <strong
          >{{ cursor + 1 }}/{{ trace.length }} · {{ point.thread }} #{{ point.threadId }}</strong
        >
        <span v-if="point.workerState"> · {{ point.workerState }}</span>
        <div>{{ descriptions[cursor] }}</div>
      </template>
      <template v-else>{{
        message || 'Choose a prediction or run Java to reveal the thread IDs.'
      }}</template>
    </div>
    <div class="actions flex items-center gap-2 flex-wrap">
      <button class="primary" :disabled="running" @click="run">
        <Play :size="15" />{{ running ? 'Running…' : trace.length ? 'Run again' : 'Run Java' }}
      </button>
      <template v-if="trace.length">
        <button @click="play">
          <Pause v-if="playing" :size="15" /><RotateCcw v-else :size="15" />{{
            playing ? 'Pause' : finished ? 'Replay' : 'Resume'
          }}
        </button>
        <button :disabled="finished" @click="step"><StepForward :size="15" />Step</button>
      </template>
    </div>
  </section>
  <section v-if="finished" class="box result" aria-live="polite">
    <h2>
      {{
        choice === -1
          ? 'Observed result'
          : choice === 1
            ? 'Correct prediction'
            : 'Compare your prediction'
      }}
    </h2>
    <p v-if="lifecycle">{{ trace[0].thread }} #{{ trace[0].threadId }} · Six JVM states observed</p>
    <template v-else>
      <div v-for="i in [1, 3]" :key="i">
        <code
          >{{ i === 1 ? 'run()' : 'start()' }} → {{ trace[i].thread }} #{{
            trace[i].threadId
          }}</code
        >
      </div>
    </template>
    <p>{{ answer }}</p>
    <button class="complete" @click="reset">Reset prediction</button>
  </section>
</template>

<style scoped>
.experiment {
  --pad: clamp(14px, 3vw, 26px);
  font-size: 14px;
}
.predict,
.actions {
  padding: 18px var(--pad);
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
.experiment button:not(.primary) {
  border: 1px solid #434e68;
  padding: 6px 11px;
  color: #dae0f5;
}
.experiment button[aria-pressed='true'],
.experiment button:not(.primary):enabled:hover {
  background: #343664;
  border-color: #aaa6ff;
  color: white;
}
fieldset:disabled button {
  cursor: default;
}
.trace-preview {
  display: flex;
  justify-content: space-evenly;
  align-items: center;
  padding: 24px 6px;
  color: #c1c7ff;
  font: 500 clamp(10px, 2.6vw, 14px) var(--mono);
}
.trace-readout {
  padding: 12px var(--pad);
  color: #bec9e4;
  min-height: 68px;
  background: #080f203d;
  line-height: 1.65;
  font-size: 13px;
}
.trace-readout strong {
  font: 500 13px var(--mono);
  color: white;
}
.result code {
  font: 500 14px var(--mono);
  color: var(--brand);
}
@media (max-width: 480px) {
  .experiment button:not(.primary),
  .primary {
    font-size: 12px;
    padding: 5px 7px;
  }
  .predict button {
    flex: auto;
  }
}
</style>
