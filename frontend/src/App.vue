<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import {
  BookOpen,
  FlaskConical,
  Moon,
  Sun,
  ArrowUpRight,
  ChevronDown,
  ChevronRight,
  ChevronLeft,
  Clock3,
  Check,
  CircleCheck,
  Circle,
  CodeXml,
  ListChecks,
  Menu,
  X,
  Brain,
  Layers,
} from '@lucide/vue'
import { marked } from 'marked'
import hljs from 'highlight.js/lib/core'
import java from 'highlight.js/lib/languages/java'
import { levels, published, lessons, useProgress, repo, lab } from './course'
import ClassicDemo from './ClassicDemo.vue'
import SleepAndJoinDemo from './SleepAndJoinDemo.vue'
import RunDemo from './RunDemo.vue'
import Home from './Home.vue'
import Timeline from './Timeline.vue'
import Playground from './Playground.vue'
hljs.registerLanguage('java', java)
const route = useRoute()
const progress = useProgress()
const menu = ref(false)
const opened = ref(0)
const choice = ref(-1)
const checked = ref(false)
const tabs = [
  { name: 'Overview', icon: BookOpen, slug: '' },
  { name: 'Code', icon: CodeXml, slug: 'code' },
  { name: 'Practice', icon: ListChecks, slug: 'practice' },
  { name: 'Quiz', icon: Brain, slug: 'quiz' },
]
const home = computed(() => route.path === '/')
const playground = computed(() => route.path === '/playground')
const index = computed(() =>
  Math.max(
    0,
    lessons.findIndex((l) => l.slug === route.params.slug),
  ),
)
const lesson = computed(() => lessons[index.value])
const group = computed(() => published[lesson.value.level])
const completed = computed(() => progress.count(lesson.value.level))
const live = computed(() => lesson.value.level > 0)
const resume = ref(lessons.findIndex((l) => l.slug === localStorage.getItem('last-lesson')))
const done = computed(() => progress.completed.includes(lesson.value.slug))
const tab = computed(() => tabs.find((t) => t.slug === route.params.tab)?.slug || '')
const source = computed(() => hljs.highlight(lesson.value.code, { language: 'java' }).value)
const probeSource = computed(() =>
  lesson.value.probeCode ? hljs.highlight(lesson.value.probeCode, { language: 'java' }).value : '',
)
const path = (i: number, section = '') =>
  '/learn/' + lessons[i].slug + (section ? '/' + section : '')
watch(
  () => route.path,
  () => {
    menu.value = false
    choice.value = -1
    checked.value = false
    if (route.params.slug) {
      resume.value = index.value
      localStorage.setItem('last-lesson', lesson.value.slug)
      opened.value = lesson.value.level
    }
    document.title =
      (home.value ? 'Java Concurrency' : playground.value ? 'Playground' : lesson.value.title) +
      ' · ThreadLab'
  },
  { immediate: true },
)
</script>

<template>
  <div
    class="shell"
    :class="{ night: progress.dark, wide: home || playground }"
    @keydown.esc="menu = false"
  >
    <header class="flex items-center">
      <button
        v-if="!home && !playground"
        class="hamburger"
        :aria-expanded="menu"
        aria-label="Course menu"
        @click="menu = !menu"
      >
        <X v-if="menu" /><Menu v-else />
      </button>
      <RouterLink to="/" class="logo flex items-center gap-2.5"
        ><img src="/thread.svg" width="33" alt="" />ThreadLab</RouterLink
      >
      <nav class="flex items-center">
        <RouterLink class="home-link" to="/" :class="{ active: home }">Home</RouterLink>
        <RouterLink :to="path(Math.max(0, resume))" :class="{ active: !home && !playground }"
          ><BookOpen :size="18" />Learn</RouterLink
        >
        <RouterLink to="/playground" :class="{ active: playground }"
          ><FlaskConical :size="18" />Playground</RouterLink
        >
      </nav>
      <a class="git ml-auto flex items-center gap-1" :href="repo" target="_blank" rel="noopener"
        >GitHub <ArrowUpRight :size="16"
      /></a>
      <button class="theme" aria-label="Toggle color theme" @click="progress.theme">
        <Sun v-if="progress.dark" :size="19" /><Moon v-else :size="19" />
      </button>
    </header>
    <button v-if="menu" class="scrim" aria-label="Close course menu" @click="menu = false"></button>
    <aside v-if="!home && !playground" :class="{ open: menu }">
      <div class="side-top">
        <h2>Learning path</h2>
        <div class="flex items-center justify-between">
          <span>Level {{ lesson.level }} progress</span
          ><strong>{{ completed }} / {{ group.lessons.length }}</strong>
        </div>
        <div class="progress">
          <div :style="{ width: (completed / group.lessons.length) * 100 + '%' }"></div>
        </div>
      </div>
      <div v-for="(level, i) in levels" :key="level" class="level">
        <button
          class="level-btn flex items-center gap-3 w-full"
          :aria-expanded="opened === i"
          @click="opened = opened === i ? -1 : i"
        >
          <span class="num">{{ i }}</span
          >{{ level }}
          <ChevronDown class="ml-auto shrink-0" v-if="opened === i" :size="16" /><ChevronRight
            class="ml-auto shrink-0"
            v-else
            :size="16"
          />
        </button>
        <template v-if="opened === i">
          <div v-if="published[i]" class="lesson-list">
            <RouterLink
              v-for="l in published[i].lessons"
              :key="l.slug"
              :to="'/learn/' + l.slug"
              :class="{ current: lesson.slug === l.slug && !playground }"
              @click="menu = false"
            >
              <CircleCheck v-if="progress.completed.includes(l.slug)" :size="15" class="success" />
              <span v-else-if="lesson.slug === l.slug && !playground" class="dot"></span>
              <Circle v-else :size="14" />
              {{ l.title }}
            </RouterLink>
          </div>
          <div v-else class="planned">
            Lessons in development.
            <a :href="repo + '#curriculum'" target="_blank" rel="noopener">See syllabus ↗</a>
          </div>
        </template>
      </div>
    </aside>
    <main>
      <div class="page" :key="route.path">
        <Home v-if="home" :resume="resume" />
        <Playground v-else-if="playground" />
        <template v-else>
          <div class="meta flex items-center gap-2">
            <span>Level {{ lesson.level }}</span
            ><ChevronRight :size="14" />Lesson {{ lesson.number }}
            <span class="duration flex items-center gap-1.5"
              ><Clock3 :size="14" />{{ lesson.minutes }} min</span
            >
            <button
              class="complete ml-auto"
              :class="{ done }"
              @click="progress.toggle(lesson.slug)"
              :aria-pressed="done"
            >
              <CircleCheck :size="16" />{{ done ? 'Completed' : 'Mark complete' }}
            </button>
          </div>
          <h1>{{ lesson.title }}</h1>
          <p class="intro">{{ lesson.intro }}</p>
          <div class="tabs flex">
            <RouterLink
              v-for="t in tabs"
              :key="t.name"
              :class="{ active: t.slug === tab }"
              :to="path(index, t.slug)"
            >
              <component :is="t.icon" :size="17" />{{ t.name }}
            </RouterLink>
          </div>
          <template v-if="!tab">
            <SleepAndJoinDemo
              v-if="lesson.slug === 'sleep-and-join'"
              :prediction="lesson.prediction"
              :answer="lesson.answer"
            />
            <ClassicDemo
              :memory="lesson.level === 2"
              v-else-if="lesson.predictions && lesson.expected !== undefined"
              :slug="lesson.slug"
              :prediction="lesson.prediction"
              :choices="lesson.predictions"
              :expected="lesson.expected"
              :answer="lesson.answer"
            />
            <RunDemo
              v-else-if="live"
              :lifecycle="lesson.slug === 'thread-lifecycle'"
              :prediction="lesson.prediction"
              :answer="lesson.answer"
            />
            <Timeline v-else-if="index === 0" />
            <article class="prose" v-html="marked.parse(lesson.text)"></article>
            <div class="box" v-if="index > 0 && !live">
              <h2 class="flex items-center gap-2"><Layers :size="20" /> Explore the concept</h2>
              <p>{{ lesson.practice }}</p>
              <RouterLink v-if="index === 2 || index === 4" to="/playground"
                >Open Playground →</RouterLink
              >
              <a v-else :href="lab" target="_blank" rel="noopener">Open Java lab ↗</a>
            </div>
          </template>
          <section class="prose" v-else-if="tab === 'code'">
            <h2>{{ lesson.source }}.java</h2>
            <pre><code v-html="source"></code></pre>
            <p v-if="live">
              <a
                :href="
                  repo +
                  '/blob/main/backend/lab-experiments/src/main/java/dev/threadlab/experiments/' +
                  lesson.source +
                  '.java'
                "
                target="_blank"
                rel="noopener"
                >View full source on GitHub ↗</a
              >
            </p>
            <template v-if="lesson.probe">
              <h2>
                {{
                  lesson.probe === 'TeachingPool'
                    ? 'TeachingPool.java and BoundedBuffer.java'
                    : (lesson.probe === 'BoundedBuffer' ? '' : 'Child JVM · ') +
                      lesson.probe +
                      '.java'
                }}
              </h2>
              <pre><code v-html="probeSource"></code></pre>
            </template>
            <RouterLink :to="live ? path(index) : '/playground'">Run in Live Demo →</RouterLink>
            <h2>Predict the outcome</h2>
            <p>{{ lesson.prediction }}</p>
            <details>
              <summary>Reveal explanation</summary>
              {{ lesson.answer }}
            </details>
          </section>
          <section v-else-if="tab === 'practice'" class="prose">
            <h2>Try it yourself</h2>
            <p>{{ lesson.practice }}</p>
            <template v-if="live">
              <RouterLink :to="path(index)">Open Live Demo →</RouterLink>
              <p>
                Run from the repository root with JDK 25{{
                  lesson.predictions ? ' in a POSIX shell or WSL' : ''
                }}.
              </p>
              <pre v-if="lesson.predictions"><code>./mvnw -pl backend/lab-experiments -am compile
java -cp backend/lab-experiments/target/classes:backend/lab-workloads/target/classes dev.threadlab.experiments.ClassicLabs {{ lesson.slug }}</code></pre>
              <pre
                v-else
              ><code>java backend/lab-experiments/src/main/java/dev/threadlab/experiments/{{ lesson.source }}.java</code></pre>
            </template>
            <p v-else>
              <a :href="lab" target="_blank" rel="noopener">Local Java lab ↗</a> ·
              <RouterLink to="/playground">Browser playground →</RouterLink>
            </p>
            <h2>Interview question</h2>
            <p>{{ lesson.interview }}</p>
            <details>
              <summary>Show sample answer</summary>
              {{ lesson.response }}
            </details>
          </section>
          <section v-else class="box">
            <h2>{{ lesson.question }}</h2>
            <label
              v-for="(o, n) in lesson.options"
              :key="o"
              class="option"
              :class="{ correct: checked && n === lesson.correct }"
            >
              <input type="radio" name="choice" v-model="choice" :value="n" :disabled="checked" />{{
                o
              }}
            </label>
            <button
              class="primary"
              :disabled="choice < 0"
              @click="checked ? ((checked = false), (choice = -1)) : (checked = true)"
            >
              {{ checked ? 'Try again' : 'Check answer' }}
            </button>
            <p role="status" v-if="checked">
              <strong>{{ choice === lesson.correct ? 'Correct.' : 'Not quite.' }}</strong>
              {{ lesson.why }}
            </p>
          </section>
          <section
            v-if="
              lesson.level > 0 &&
              lesson.slug === group.lessons.at(-1)?.slug &&
              completed === group.lessons.length
            "
            class="box"
          >
            <h2>Level {{ lesson.level }} complete</h2>
            <template v-if="lesson.level === 2">
              <p>
                All nine lessons are complete. How does a worker see the task data prepared before
                submission?
              </p>
              <details>
                <summary>Check your reasoning</summary>
                The producer releases the queue monitor. The worker acquires the same monitor before
                taking the task. Program order connects that handoff to the task body. Next, compare
                this pool with the JDK executors in Level 3.
              </details>
            </template>
            <template v-else>
              <p>
                All 12 lessons are marked complete. Can you explain why the queue needs a loop even
                with one consumer?
              </p>
              <details>
                <summary>Check your reasoning</summary>
                A wait can return without a matching notification. Recheck the queue under the
                monitor before removing an item. In Level 2 you will explore how writes become
                visible across threads.
              </details></template
            >
          </section>
          <div class="lesson-footer flex items-center">
            <RouterLink v-if="index" :to="path(index - 1)"
              ><ChevronLeft :size="16" /> Previous lesson</RouterLink
            >
            <button
              v-if="!done && index === lessons.length - 1"
              class="ml-auto primary"
              @click="progress.toggle(lesson.slug)"
            >
              <Check :size="16" />Mark complete
            </button>
            <RouterLink v-if="index + 1 < lessons.length" class="ml-auto" :to="path(index + 1)"
              >Next lesson <ChevronRight :size="16"
            /></RouterLink>
          </div>
        </template>
      </div>
    </main>
    <footer class="site-footer">
      <RouterLink to="/" class="flex items-center gap-2"
        ><img src="/thread.svg" width="24" alt="" />ThreadLab</RouterLink
      >
      <RouterLink :to="path(Math.max(0, resume))">Learn</RouterLink>
      <RouterLink to="/playground">Playground</RouterLink>
      <a :href="repo + '#roadmap'" target="_blank" rel="noopener">Roadmap</a>
      <a :href="repo" target="_blank" rel="noopener">GitHub ↗</a>
    </footer>
  </div>
</template>
