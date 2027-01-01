<script setup lang="ts">
import { ref, computed } from 'vue'
import {
  Images,
  ScanLine,
  Scaling,
  Fingerprint,
  HardDrive,
  ChartNoAxesCombined,
  Monitor,
  Server,
  Workflow,
  Radio,
} from '@lucide/vue'
const props = defineProps<{ architecture?: boolean }>()
const stages = [
  [
    Images,
    'Input',
    'Network I/O',
    'Live',
    'Choose generated buffers or send JPG and PNG files. Upload happens once, before either strategy starts.',
  ],
  [
    ScanLine,
    'Inspect',
    'CPU',
    'Live',
    'Java checks image headers, dimensions and end markers without decoding pixels. It prepares one task per input. Full metadata extraction is planned.',
  ],
  [
    Scaling,
    'Resize',
    'CPU',
    'Planned',
    'Decode each image and produce a thumbnail. Increasing workers here will compete for both CPU time and memory.',
  ],
  [
    Fingerprint,
    'Hash',
    'CPU',
    'Live',
    'Each task hashes the original bytes. CPU-heavy and Mixed add a configurable chain of SHA-256 rounds. Both strategies verify the original and computed results.',
  ],
  [
    HardDrive,
    'Store',
    'I/O',
    'Planned',
    'Write derived images to storage. A slow destination can fill a queue even when the CPU is idle. The current run keeps no image archive.',
  ],
  [
    ChartNoAxesCombined,
    'Verify',
    'Comparison',
    'Live',
    'Java compares every task ID and digest in submission order. Inspect the timeline for completion order and compare total times only after verification.',
  ],
] as const
const architecture = [
  [
    Monitor,
    'Browser',
    'Vue 3',
    'Live',
    'Vue sends settings as JSON or images as multipart data. Dropping a file only selects it. Run Java starts the request.',
  ],
  [
    Server,
    'API',
    'Spring Boot',
    'Live',
    'Spring Boot checks the batch, admits up to two runs and launches a child JVM. Only fixed operations and validated inputs cross the process boundary.',
  ],
  [
    Workflow,
    'Worker JVM',
    'Java 25',
    'Live',
    'A Spring-free JVM reads the batch from standard input, executes both strategies and compares results. Lesson runs execute one predefined scenario instead.',
  ],
  [
    Radio,
    'Events',
    'SSE',
    'Live',
    'The API reads worker events from a pipe and streams them to the browser. Verification requires a clean worker exit. Both timelines start at their own time zero.',
  ],
] as const
const nodes = computed(() => (props.architecture ? architecture : stages))
const selected = ref(0)
const node = computed(() => nodes.value[selected.value])
</script>
<template>
  <section
    class="pipeline"
    :aria-label="architecture ? 'Interactive architecture' : 'Interactive pipeline'"
  >
    <div class="heading">
      {{ architecture ? 'Request and response' : 'Image processing stages' }}
      <small>Select a step</small>
    </div>
    <div class="steps">
      <button
        v-for="(s, i) in nodes"
        :key="s[1]"
        @click="selected = i"
        :aria-pressed="i === selected"
        :class="{ future: s[3] === 'Planned' }"
      >
        <component :is="s[0]" :size="22" /><strong>{{ s[1] }}</strong
        ><small>{{ s[3] === 'Live' ? s[2] : s[3] }}</small>
      </button>
    </div>
    <div aria-live="polite">
      <strong>{{ node[1] }} · {{ node[2] }} · {{ node[3] }}</strong>
      <p>{{ node[4] }}</p>
    </div>
  </section>
</template>
<style scoped>
.pipeline {
  background: radial-gradient(ellipse at top right, #253555, transparent 75%), #101727;
  color: #f5f7ff;
  border-radius: 18px;
  padding: clamp(16px, 3vw, 30px);
  margin: 22px 0 32px;
}
.heading,
.steps {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.heading {
  font-weight: 650;
}
.steps {
  margin: 22px 0;
  position: relative;
  isolation: isolate;
}
.steps:before {
  content: '';
  background: #526591;
  position: absolute;
  inset: 50% 0 auto;
  height: 2px;
  z-index: -1;
}
button {
  display: grid;
  place-items: center;
  gap: 6px;
  flex: 1;
  padding: 16px 2px;
  background: #1d2943;
  border: 1px solid #536384;
  border-radius: 12px;
  font-size: 14px;
}
button.future {
  border-style: dashed;
  color: #ffd497;
}
button[aria-pressed='true'],
button:hover {
  border-color: #69e5cf;
  background: #163e43;
  color: #8af4df;
}
small {
  font: 500 11px var(--mono);
  color: #c5d4f0;
}
[aria-live] {
  font-size: 14px;
  line-height: 1.7;
  color: #d3def3;
  min-height: 74px;
}
[aria-live] strong {
  color: #85ead7;
}
@media (max-width: 740px) {
  .steps {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 6px;
  }
  .steps:before {
    display: none;
  }
  .steps:has(button:nth-child(4):last-child) {
    grid-template-columns: 1fr 1fr;
  }
  button {
    font-size: 12px;
  }
  .steps small {
    font-size: 10px;
  }
  .heading {
    flex-wrap: wrap;
  }
}
</style>
