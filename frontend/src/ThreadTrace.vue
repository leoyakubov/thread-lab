<script setup lang="ts">
// Discrete observations, in order. Lane assignment comes from the JVM thread IDs.
const props = defineProps<{
  trace: { threadId: number }[]
  labels: string[]
  startIndex: number
  cursor: number
}>()
function isWorker(i: number) {
  return props.trace[i].threadId !== props.trace[0].threadId
}
</script>
<template>
  <div
    :style="{ gridTemplateColumns: '1.15fr repeat(' + labels.length + ',1fr)' }"
    class="trace-tracks"
  >
    <div class="trace-lane">Caller</div>
    <div class="trace-lane worker">Worker</div>
    <div
      v-for="(label, i) in labels"
      :key="i"
      class="trace-node"
      :class="{ 'trace-active': cursor === i, seen: cursor >= i, worker: isWorker(i) }"
      :style="{ gridColumn: i + 2, gridRow: isWorker(i) ? 2 : 1 }"
    >
      {{ label }}
    </div>
    <div class="rail"></div>
    <div class="rail lower" :style="{ gridColumn: startIndex + 2 + '/-1' }"></div>
    <div
      class="fork"
      :style="{ gridColumn: startIndex + 2 }"
      :class="{ lit: cursor > startIndex }"
    ></div>
  </div>
</template>
<style scoped>
.trace-tracks {
  display: grid;
  isolation: isolate;
  grid-template-rows: repeat(2, 56px);
  align-items: center;
  padding: 8px var(--pad);
  background: radial-gradient(#ffffff13 1px, transparent 1px) 0 0/14px 14px;
  font: 500 clamp(10px, 1.5vw, 13px) var(--mono);
  color: #bdc8e6;
}
.trace-lane {
  grid-column: 1;
  grid-row: 1;
  color: #bebaff;
}
.trace-lane.worker {
  grid-row: 2;
  color: #54e0be;
}
.trace-node {
  justify-self: center;
  border: 1px solid #4e5977;
  background: #1d2843;
  border-radius: 7px;
  padding: 6px clamp(2px, 0.7vw, 11px);
}
.rail {
  grid-column: 2/-1;
  grid-row: 1;
  height: 2px;
  background: #757ec088;
  z-index: -1;
}
.lower {
  grid-row: 2;
  background: #49ceb580;
}
.fork {
  grid-row: 1/3;
  justify-self: center;
  width: 2px;
  height: 56px;
  background: #576887;
  z-index: -1;
}
.fork.lit {
  background: #54e0be;
}
.seen {
  background: #bdb9ff;
  color: #171634;
  border-color: transparent;
}
.seen.worker {
  background: #54e0be;
}
.trace-active {
  box-shadow:
    0 0 0 4px #ffffff30,
    0 0 22px #9b9eff55;
}
@media (max-width: 480px) {
  .trace-tracks {
    font-size: 10px;
  }
}
</style>
