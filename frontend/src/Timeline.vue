<script setup lang="ts">
import { computed, ref, onUnmounted } from 'vue'
import { Play, Pause, RotateCcw, StepForward, Cpu, ChevronDown } from '@lucide/vue'

const time = ref(56)
const speed = ref(1)
const running = ref(false)
const colors = ['#8e9aff', '#36dbba', '#ffb65f']
const names = ['main', 'worker-1', 'worker-2']
const starts = [0, 16, 31]
const ends = [100, 87, 74]
const y = [30, 96, 162]
const ticks = [0, 20, 40, 60, 80, 100]
const labels = computed(() =>
  starts.map((start, i) => {
    if (time.value < start) return 'New'
    if (time.value >= ends[i]) return 'Done'
    if (i === 0 && time.value >= 34 && time.value < 87) return 'Waiting'
    return 'Running'
  }),
)
let frame = 0
function stop() {
  cancelAnimationFrame(frame)
  running.value = false
}
function seek(n: number) {
  stop()
  time.value = Math.min(100, n)
}
function play() {
  if (running.value) return stop()
  if (time.value >= 100) time.value = 0
  let prev = performance.now()
  running.value = true
  function tick(now: number) {
    time.value = Math.min(100, time.value + ((now - prev) / 100) * speed.value)
    prev = now
    if (time.value < 100) frame = requestAnimationFrame(tick)
    else stop()
  }
  frame = requestAnimationFrame(tick)
}
onUnmounted(stop)
</script>

<template>
  <section class="timeline" aria-label="Illustrative thread timeline">
    <div class="sim-title flex items-center gap-2">
      <Cpu :size="17" /> JVM Process
      <span class="ml-auto flex items-center gap-2"><i></i> Simulation</span>
    </div>
    <div class="diagram">
      <div class="names">
        <div v-for="(name, i) in names" :key="name" :style="{ color: colors[i] }">
          <b>{{ name }}</b
          ><small>{{ labels[i] }}</small>
        </div>
      </div>
      <div class="tracks">
        <svg viewBox="0 0 700 192" preserveAspectRatio="none" aria-hidden="true">
          <path
            v-for="x in ticks"
            :key="x"
            :d="'M' + x * 7 + ' 0v192'"
            stroke="#ffffff18"
            stroke-dasharray="3 5"
          />
          <path v-for="n in y" :key="n" :d="'M0 ' + n + 'h700'" stroke="#ffffff13" stroke-width="2" />
          <g v-for="i in [1, 2]" :key="i" fill="none" :stroke="colors[i]">
            <path
              :d="
                'M' +
                (starts[i] * 7 - 55) +
                ' 30 C' +
                (starts[i] * 7 - 20) +
                ' 30 ' +
                (starts[i] * 7 - 36) +
                ' ' +
                y[i] +
                ' ' +
                starts[i] * 7 +
                ' ' +
                y[i]
              "
              stroke-width="2.5"
            />
            <path
              :d="
                'M' +
                ends[i] * 7 +
                ' ' +
                y[i] +
                ' C' +
                (ends[i] * 7 + 40) +
                ' ' +
                y[i] +
                ' ' +
                (ends[i] * 7 + 10) +
                ' 30 ' +
                (ends[i] * 7 + 55) +
                ' 30'
              "
              stroke-width="2"
              stroke-dasharray="5 5"
              opacity=".65"
            />
          </g>
          <g v-for="(n, i) in y" :key="i" :stroke="colors[i]" stroke-linecap="round">
            <path
              :d="i ? 'M' + starts[i] * 7 + ' ' + n + 'H' + ends[i] * 7 : 'M0 30H238 M609 30H700'"
              stroke-width="4"
            />
            <path v-if="!i" d="M238 30H609" stroke-dasharray="4 7" stroke-width="2.5" />
          </g>
        </svg>
        <template v-for="(n, i) in y" :key="i">
          <span
            v-for="x in [starts[i], ends[i]]"
            :key="x"
            class="node"
            :style="{ left: x + '%', top: n / 1.92 + '%', color: colors[i] }"
          ></span>
          <span
            v-if="time >= starts[i] && time <= ends[i]"
            class="node now"
            :style="{ left: time + '%', top: n / 1.92 + '%', color: colors[i] }"
          ></span>
        </template>
        <div class="cursor-line" :style="{ left: time + '%' }"></div>
        <span v-for="t in ticks" :key="t" class="tick" :style="{ left: t + '%' }">{{ t }}</span>
        <input
          aria-label="Timeline position"
          type="range"
          min="0"
          max="100"
          :value="time"
          @input="seek(+($event.target as HTMLInputElement).value)"
        />
      </div>
    </div>
    <div class="controls flex items-center gap-2">
      <button class="play" @click="play">
        <Pause v-if="running" :size="15" fill="currentColor" /><Play
          v-else
          :size="15"
          fill="currentColor"
        />{{ running ? 'Pause' : time >= 100 ? 'Replay' : 'Play' }}
      </button>
      <button aria-label="Step forward" title="Step forward" @click="seek(time + 5)">
        <StepForward :size="18" />
      </button>
      <button aria-label="Reset" title="Reset" @click="seek(0)"><RotateCcw :size="16" /></button>
      <span title="Illustrative time, slowed for playback" class="readout"
        >{{ Math.round(time) }} / 100 ms</span
      >
      <label class="relative ml-auto">
        <select v-model.number="speed" aria-label="Playback speed">
          <option v-for="s in [0.5, 1, 2, 4]" :key="s" :value="s">{{ s }}×</option></select
        ><ChevronDown :size="14" class="absolute right-2 top-2 pointer-events-none" />
      </label>
    </div>
  </section>
</template>
