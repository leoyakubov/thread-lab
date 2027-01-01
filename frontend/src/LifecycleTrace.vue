<script setup lang="ts">
import { CircleDashed, Play, LockKeyhole, Pause, Timer, Flag } from '@lucide/vue'

defineProps<{ states: string[]; cursor: number }>()
defineEmits<{ select: [index: number] }>()
const icons = [CircleDashed, Play, LockKeyhole, Pause, Timer, Flag]
const calls = ['new Thread', 'run()', 'synchronized', 'await()', 'await(10s)', 'return']
</script>

<template>
  <div class="samples" aria-label="JVM snapshots in observation order">
    <button
      v-for="(state, i) in states"
      :key="state"
      :aria-pressed="cursor === i"
      :class="{ visited: i < cursor }"
      @click="$emit('select', i)"
    >
      <span><component :is="icons[i]" :size="16" />{{ String(i + 1).padStart(2, '0') }}</span>
      <strong>{{ state }}</strong>
      <small>{{ calls[i] }}</small>
    </button>
  </div>
</template>

<style scoped>
.samples {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  padding: 4px var(--pad) 20px;
}
button {
  background: #182239;
  border: 1px solid #384563;
  padding: 13px;
  color: #c1cde7;
  border-radius: 10px;
  text-align: left;
  font: 500 clamp(11px, 1.5vw, 14px) var(--mono);
}
span {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 11px;
  color: #97a9cb;
  margin-bottom: 12px;
}
small {
  display: block;
  color: #afbcd8;
  margin-top: 5px;
  font-size: 12px;
}
button.visited span {
  color: #65e3c5;
}
button:hover {
  border-color: #aba5ff;
}
button[aria-pressed='true'] {
  color: white;
  border-color: #9d96ff;
  background: linear-gradient(120deg, #423e86, #2a315b);
  box-shadow: 0 0 0 2px #8c86ff33;
}
button[aria-pressed='true'] span,
button[aria-pressed='true'] small {
  color: #e4e2ff;
}
@media (max-width: 600px) {
  .samples {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 7px;
  }
  button {
    padding: 9px;
  }
  span {
    margin-bottom: 6px;
  }
}
</style>
