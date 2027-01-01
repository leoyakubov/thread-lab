<script setup lang="ts">
import { computed } from 'vue'
type Point = { actor: string; action: string; value: string; amount: number }
const props = defineProps<{ points: Point[]; cursor: number; slug: string }>()
const titles: Record<string, string> = {
  'stop-flag': 'Stop request · writer and reader',
  'volatile-counter': 'Local copies and final totals',
  'happens-before': 'Parent → child → parent',
  'store-buffering': 'Read pairs · left, right',
  'release-acquire': 'Publication path · reconstructed',
  'safe-publication': 'Builder and captured versions',
  'double-checked-locking': 'Construction and observed size',
  'worker-pool': 'Graceful shutdown · task history',
  'pool-shutdown': 'Immediate shutdown · task history',
}
const compare = computed(() =>
  ['stop-flag', 'double-checked-locking', 'store-buffering'].includes(props.slug),
)
const path = computed(() =>
  ['happens-before', 'release-acquire', 'safe-publication'].includes(props.slug),
)
const rows = computed(() => {
  const actors = [...new Set(props.points.map((p) => p.actor))]
  return actors.sort().map((actor) => ({
    actor,
    items: props.points.map((p, index) => ({ ...p, index })).filter((p) => p.actor === actor),
  }))
})
</script>

<template>
  <div class="memory">
    <h3>{{ titles[slug] }}</h3>
    <template v-if="compare">
      <div class="pair">
        <span>{{ slug === 'store-buffering' ? '1k / mode' : 'Stage' }}</span
        ><span>Plain</span><span>Volatile</span>
      </div>
      <div class="pair" v-for="(entry, i) in rows[0].items" :key="i">
        <span>{{ entry.action }}</span>
        <div
          v-for="{ items, actor } in rows"
          :key="actor"
          class="cell"
          :class="{
            selectedStep: items[i].index === cursor,
            forbidden: slug === 'store-buffering' && i === 0 && actor === 'Volatile',
          }"
        >
          <template v-if="items[i].index <= cursor">
            <i v-if="slug === 'store-buffering'" :style="{ width: items[i].amount / 10 + '%' }"></i>
            <b>{{ items[i].value }}</b> </template
          ><span v-else>···</span>
        </div>
      </div>
      <small v-if="slug === 'store-buffering'"
        >Amber outline · forbidden pair. Bars show the share of trials.</small
      >
      <small v-else-if="slug === 'double-checked-locking'"
        >Fast path · plain has no publication guarantee.</small
      >
      <small v-else>Limit · polling ended without observing true.</small>
    </template>
    <template v-else-if="path">
      <div
        v-for="(point, i) in points"
        :key="i"
        class="edge"
        :class="{ waiting: i > cursor, selectedNode: i === cursor }"
      >
        <span>{{ point.actor }}</span
        ><span class="path-node">{{ i + 1 }}</span> <span>{{ point.action }}</span
        ><b>{{ i <= cursor ? point.value : '…' }}</b>
      </div>
    </template>
    <template v-else>
      <div v-for="{ actor, items } in rows" :key="actor" class="participant">
        <span>{{ actor }}</span>
        <div class="track">
          <div
            v-for="p in items"
            :key="p.index"
            class="cell"
            :class="{ selectedStep: p.index === cursor }"
          >
            <template v-if="p.index <= cursor"
              ><small>{{ p.action }}</small
              ><b>{{ p.value }}</b></template
            ><span v-else>···</span>
          </div>
        </div>
      </div>
      <small>{{
        slug === 'volatile-counter'
          ? 'A and B split the increment. Compare the two totals.'
          : 'Each row follows one participant in recorded order.'
      }}</small>
    </template>
  </div>
</template>

<style scoped>
.memory {
  font: 500 13px/1.45 var(--mono);
  color: var(--light);
  max-width: 520px;
  margin: auto;
}
h3 {
  font-size: 14px;
  font-weight: 600;
  margin: 0 0 14px;
  color: white;
}
.pair,
.participant,
.edge {
  display: grid;
  align-items: center;
  gap: 8px;
  margin: 7px 0;
}
.pair {
  grid-template-columns: 1.15fr 1fr 1fr;
  text-align: center;
}
.pair > span:first-child {
  text-align: left;
}
.participant {
  grid-template-columns: 6em 1fr;
}
.track {
  display: flex;
  gap: 5px;
}
.cell {
  flex: 1;
  position: relative;
  overflow: hidden;
  display: grid;
  place-content: center;
  text-align: center;
  border: 1px solid #475573;
  border-radius: 8px;
  background: #1a243a;
  padding: 6px 2px;
  min-height: 36px;
}
.cell i {
  position: absolute;
  inset: 0;
  background: #38657c;
}
b {
  position: relative;
  color: white;
}
small {
  display: block;
  font: 12px/1.5 system-ui;
}
.memory > small {
  margin-top: 14px;
}
.edge {
  grid-template-columns: 5.6em 24px 1fr auto;
  padding: 4px 0;
}
.path-node {
  position: relative;
  border: 1px solid currentColor;
  border-radius: 50%;
  text-align: center;
  line-height: 22px;
}
.edge:not(:last-child) .path-node:after {
  content: '';
  position: absolute;
  height: 16px;
  top: 23px;
  left: 50%;
  border-left: 1px solid currentColor;
}
.waiting {
  opacity: 0.48;
}
.cell.forbidden {
  border-color: #efa553;
}
.selectedNode,
.selectedStep,
.selectedStep b,
.selectedNode b {
  color: var(--mint);
}
.cell.selectedStep {
  box-shadow: 0 0 0 2px var(--mint);
}
@media (max-width: 560px) {
  .memory {
    font-size: 11px;
  }
  .participant {
    grid-template-columns: 5.3em 1fr;
  }
  .cell small {
    font-size: 10px;
  }
  .edge,
  .pair,
  .participant {
    gap: 5px;
  }
}
</style>
