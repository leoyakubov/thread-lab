<script setup lang="ts">
import { computed, ref } from 'vue'
defineProps<{ level: number }>()
const cores = ref(1),
  delay = ref(2),
  step = ref(0),
  ordered = ref(true),
  early = ref(false)
// Round-robin simulation. Each job spends one tick submitting I/O and two processing it.
const ticks = computed(() => {
  const work = [0, 0],
    ready = [0, 0],
    history: string[][] = []
  let first = 0
  while (work.some((n) => n < 3)) {
    const t = history.length
    const states: string[] = work.map((n, i) => (n === 3 ? 'Done' : ready[i] > t ? 'I/O' : 'Ready'))
    let free = cores.value
    for (const i of [first, 1 - first]) {
      if (states[i] !== 'Ready' || !free) continue
      states[i] = 'CPU'
      if (++work[i] === 1) ready[i] = t + 1 + delay.value
      free--
      first = 1 - i
    }
    history.push(states)
  }
  return history
})
const stages = [
  [
    'Consumer',
    'Checking',
    'Ready',
    'The consumer locks the empty queue. It cannot remove an item.',
  ],
  [
    'Free',
    'Waiting',
    'Ready',
    'wait() puts the consumer in the wait set and releases the monitor.',
  ],
  [
    'Producer',
    'Waiting',
    'Adding',
    'The producer acquires the monitor and inserts one job. The consumer is still waiting.',
  ],
  [
    'Producer',
    'Blocked',
    'Signalling',
    'notifyAll() wakes the consumer. It cannot retake the lock until the producer exits.',
  ],
  [
    'Free',
    'Contending',
    'Outside',
    'The producer unlocks. The consumer can now acquire the monitor.',
  ],
  [
    'Consumer',
    'Taking',
    'Outside',
    'The consumer reacquires the lock and rechecks the predicate. It removes the job.',
  ],
  [
    'Free',
    'Running job',
    'Outside',
    'The consumer leaves the monitor before running the job. Another producer can enter.',
  ],
]
const current = computed(() => stages[step.value])
const guaranteed = computed(() => ordered.value && !early.value)
</script>
<template>
  <section class="model" aria-label="Interactive model">
    <div class="model-label">Interactive model · illustrative</div>
    <template v-if="level === 0">
      <h2>Two jobs on a scheduler</h2>
      <div class="controls">
        <label
          >CPU cores
          <select v-model.number="cores">
            <option>1</option>
            <option>2</option>
          </select></label
        >
        <label
          >I/O wait · {{ delay }} ticks <input type="range" min="0" max="4" v-model.number="delay"
        /></label>
      </div>
      <div class="ticks" v-for="job in [0, 1]" :key="job">
        <b>{{ job ? 'B' : 'A' }}</b>
        <span
          v-for="(tick, i) in ticks"
          :key="i"
          :class="{ cpu: tick[job] === 'CPU', io: tick[job] === 'I/O' }"
          :title="tick[job]"
          >{{ tick[job] === 'Ready' ? 'R' : tick[job] === 'Done' ? '–' : tick[job] }}</span
        >
      </div>
      <p role="status">
        <strong>{{ ticks.length }} elapsed ticks</strong> ·
        {{ ticks.filter((t) => t.every((v) => v === 'CPU')).length }} with parallel execution
      </p>
      <p>
        Read left to right. Each column is one tick. R means ready for CPU time. A dash means
        finished. Each job uses one CPU tick before I/O and two after. This scheduler rotates
        priority and ignores switching costs.
      </p>
    </template>
    <template v-else-if="level === 1">
      <h2>Who owns the queue?</h2>
      <div class="flow">
        <div :class="{ lit: current[0] === 'Consumer' }">
          Consumer<b>{{ current[1] }}</b>
        </div>
        <div>
          Queue<b>{{ step >= 2 && step <= 4 ? '[ job ]' : '[ ]' }}</b>
        </div>
        <div :class="{ lit: current[0] === 'Producer' }">
          Producer<b>{{ current[2] }}</b>
        </div>
      </div>
      <div class="controls">
        <button :disabled="step === 0" @click="step--">Back</button>
        <input aria-label="Monitor step" type="range" min="0" max="6" v-model.number="step" />
        <button @click="step = (step + 1) % 7">{{ step === 6 ? 'Restart' : 'Next' }}</button>
      </div>
      <p role="status">
        <strong>{{ step + 1 }} / 7 · Monitor {{ current[0] }}</strong
        ><br />{{ current[3] }}
      </p>
    </template>
    <template v-else-if="level === 2">
      <h2>Can the reader rely on 42?</h2>
      <div class="controls">
        <label
          >Flag
          <select v-model="ordered">
            <option :value="true">volatile</option>
            <option :value="false">plain</option>
          </select></label
        >
        <label
          >Write data
          <select v-model="early">
            <option :value="false">before flag</option>
            <option :value="true">after flag</option>
          </select></label
        >
      </div>
      <div class="handoff">
        <div>
          Writer<b :class="{ lit: !early }">{{ early ? 'ready = true' : 'data = 42' }}</b
          >↓<b>{{ early ? 'data = 42' : 'ready = true' }}</b>
        </div>
        <div class="bridge" :class="{ broken: !ordered }">
          <span>{{ ordered ? 'Flag edge' : 'No edge' }}</span>
          <svg aria-hidden="true" viewBox="0 0 100 100" preserveAspectRatio="none">
            <path
              :d="early ? 'M0 20 H96' : 'M0 80 H50 V20 H96'"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              :stroke-dasharray="ordered ? 'none' : '5 5'"
            />
            <path v-if="ordered" d="M84 14 L98 20 L84 26" fill="currentColor" />
            <path v-else d="M83 14 L97 26 M83 26 L97 14" stroke="currentColor" stroke-width="3" />
          </svg>
        </div>
        <div>Reader<b>ready == true</b>↓<b :class="{ lit: guaranteed }">read data</b></div>
      </div>
      <p role="status">
        <strong>{{ guaranteed ? 'Guaranteed · 42' : 'Allowed · 0 or 42' }}</strong
        ><br />{{
          !ordered
            ? 'A plain flag does not establish a synchronization edge, even if the reader sees true.'
            : early
              ? 'The flag orders the signal, but the payload write comes too late to travel with it.'
              : 'The earlier write reaches the reader through the volatile flag. Trace the path from the writer’s first action to the reader’s last.'
        }}
      </p>
    </template>
  </section>
</template>
<style scoped>
.model {
  margin: 28px 0;
  padding: clamp(14px, 3vw, 30px);
  background: radial-gradient(ellipse at top right, #23345a, transparent 75%), #101727;
  color: #cdd9ef;
  border-radius: 16px;
  font: 14px/1.6 system-ui;
}
.model-label {
  color: #69e3ca;
  font: 600 12px var(--mono);
}
h2 {
  color: white;
  margin: 8px 0 20px;
  font-size: 21px;
}
.controls,
.flow,
.handoff,
.ticks,
label {
  display: flex;
  align-items: center;
  gap: 10px;
}
.controls {
  flex-wrap: wrap;
  justify-content: space-between;
  margin: 18px 0;
}
button,
select,
.flow div,
.handoff b,
.ticks span {
  border-radius: 8px;
  border: 1px solid #52658c;
  background: #1c2a47;
  padding: 7px 10px;
  color: white;
}
input {
  accent-color: #63d9cb;
  min-width: 0;
  max-width: 45%;
}
.flow div,
.handoff div,
.ticks span {
  flex: 1;
  text-align: center;
  font: 12px/1.7 var(--mono);
  min-width: 0;
}
.flow b,
.handoff b {
  display: block;
  margin-top: 6px;
}
.handoff .bridge {
  flex: 0.62;
  color: #75e6d6;
  align-self: stretch;
  display: flex;
  flex-direction: column;
}
.bridge svg {
  flex: 1;
  min-height: 0;
  height: 0;
  width: 100%;
  margin-top: 6px;
}
.handoff .broken {
  color: #ffc780;
}
.ticks {
  gap: 3px;
  margin: 5px 0;
}
.ticks span {
  padding: 9px 0;
  font-size: clamp(9px, 2.5vw, 13px);
}
.flow .lit,
.handoff .lit,
.ticks .cpu {
  background: #174443;
  border-color: #67e4cc;
  color: #88f4df;
}
.ticks .io {
  color: #ffdb97;
  background: #493521;
  border-color: #eeb769;
}
p {
  margin-top: 14px;
}
strong {
  color: white;
}
@media (max-width: 520px) {
  .flow,
  .handoff {
    gap: 4px;
  }
  .flow div,
  .handoff div,
  .handoff b {
    font-size: 10px;
    padding: 7px 1px;
  }
  .controls {
    gap: 12px;
  }
  .ticks {
    gap: 1px;
  }
  .ticks span {
    letter-spacing: -0.6px;
  }
}
</style>
