<script setup lang="ts">
import { computed, ref } from 'vue'
import { marked } from 'marked'
import { published } from './course'
import ConceptModel from './ConceptModel.vue'
const props = defineProps<{ level: number; assessment: boolean }>()
const group = computed(() => published[props.level])
const sections = computed(() =>
  group.value.theory.split('<!-- model -->').map((part) => marked.parse(part)),
)
const chapters = computed(() => Array.from(group.value.theory.matchAll(/^## (.+)$/gm), (m) => m[1]))
function jump(i: number) {
  const target =
    i < 0
      ? document.querySelector<HTMLElement>('.model')
      : document.querySelectorAll<HTMLElement>('article h2')[i]
  if (target) {
    target.tabIndex = -1
    target.focus({ preventScroll: true })
    target.scrollIntoView()
  }
}
const answers = ref<number[]>([])
const submitted = ref(false)
function retry() {
  answers.value = []
  submitted.value = false
  window.scrollTo(0, 0)
}
const questions = computed(() => group.value.questions)
const score = computed(
  () => questions.value.filter((q, i) => answers.value[i] === q.correct).length,
)
const complete = computed(() => questions.value.every((_, i) => answers.value[i] !== undefined))
</script>
<template>
  <div class="kicker">Level {{ level }} · {{ group.title }}</div>
  <h1>{{ assessment ? 'Level assessment' : 'Theory' }}</h1>
  <template v-if="!assessment">
    <div class="guide-links">
      <button @click="jump(-1)">Try interactive model ↓</button>
      <RouterLink :to="'/level/' + level + '/assessment'">Level assessment →</RouterLink>
    </div>
    <details>
      <summary>In this chapter</summary>
      <button class="jump" v-for="(title, i) in chapters" :key="title" @click="jump(i)">
        {{ i + 1 }}. {{ title }}
      </button>
    </details>
    <article class="prose" v-html="sections[0]"></article>
    <ConceptModel :level="level" />
    <article class="prose" v-html="sections[1]"></article>
    <div class="lesson-footer">
      <RouterLink :to="'/learn/' + group.lessons[0].slug"
        >Start {{ level }}.1 · {{ group.lessons[0].title }} →</RouterLink
      >
    </div>
  </template>
  <template v-else>
    <p class="intro">
      Choose one answer per question. Check your reasoning and revisit any topic. This self-check
      does not change lesson completion.
    </p>
    <form @submit.prevent="submitted = true">
      <fieldset class="box" v-for="(q, i) in questions" :key="q.question">
        <legend>{{ i + 1 }}. {{ q.question }}</legend>
        <label
          v-for="(o, n) in q.options"
          :key="o"
          class="option"
          :class="{ correct: submitted && n === q.correct }"
        >
          <input
            type="radio"
            :name="'question' + i"
            v-model="answers[i]"
            :value="n"
            :disabled="submitted"
          />{{ o }}
        </label>
        <p v-if="submitted">
          <strong>{{ answers[i] === q.correct ? 'Correct.' : 'Review this one.' }}</strong>
          {{ q.why }} <RouterLink :to="'/learn/' + q.review">Review lesson →</RouterLink>
        </p>
      </fieldset>
      <button type="submit" class="primary" :disabled="!complete" v-if="!submitted">
        Check assessment
      </button>
    </form>
    <div v-if="submitted" class="box">
      <h2 role="status">Score · {{ score }} / {{ questions.length }}</h2>
      <button class="primary" @click="retry">Try again</button>
    </div>
    <div class="lesson-footer flex justify-between">
      <RouterLink :to="'/level/' + level + '/theory'">Review theory</RouterLink>
      <RouterLink v-if="published[level + 1]" :to="'/level/' + (level + 1) + '/theory'"
        >Level {{ level + 1 }} theory →</RouterLink
      >
      <RouterLink v-else to="/">All levels →</RouterLink>
    </div>
  </template>
</template>
<style scoped>
.jump {
  display: block;
  text-align: left;
  margin-top: 12px;
  color: var(--body);
}
.jump:hover {
  color: var(--brand);
}
:deep(article h2),
.model {
  scroll-margin-top: calc(var(--head) + 16px);
}
legend {
  font-weight: 650;
  color: var(--text);
  line-height: 1.5;
}
fieldset {
  min-width: 0;
}
</style>
