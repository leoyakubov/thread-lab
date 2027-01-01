<script setup lang="ts">
import { ref, computed } from 'vue'
import { lab } from './course'
const tasks = ref(8),
  workers = ref(4),
  delay = ref(100)
const waves = computed(() => Math.ceil(tasks.value / workers.value))
</script>

<template>
  <div class="eyebrow">Browser simulation</div>
  <h1>Playground</h1>
  <p class="intro">Adjust the batch to see how workers overlap independent waits.</p>
  <section class="box sliders">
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
  </section>
  <section class="box">
    <h2>Estimated waiting time</h2>
    <p>Sequential · {{ tasks * delay }} ms</p>
    <div class="bar"></div>
    <p>Fixed pool · {{ waves * delay }} ms</p>
    <div class="bar" :style="{ width: (waves / tasks) * 100 + '%', background: '#13b89d' }"></div>
    <p>
      {{ tasks }} tasks fit into {{ waves }} {{ waves === 1 ? 'wave' : 'waves' }} of up to
      {{ workers }} workers. Each wave takes {{ delay }} ms.
    </p>
  </section>
  <div class="prose">
    <p>This model excludes CPU work, startup and scheduling. Run the real CLI to compare.</p>
    <pre>java -jar backend/lab-runner/target/thread-lab.jar {{ tasks }} {{ workers }} {{ delay }}</pre>
    <a :href="lab" target="_blank" rel="noopener">Open the Java lab ↗</a>
  </div>
</template>
