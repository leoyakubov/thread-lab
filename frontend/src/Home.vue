<script setup lang="ts">
import { ArrowRight, Play, CircleCheck, ChevronRight, Clock3 } from '@lucide/vue'
import Pipeline from './Pipeline.vue'
import { lessons, published, useProgress, repo } from './course'
defineProps<{ resume: number }>()
const progress = useProgress()
</script>

<template>
  <section class="hero">
    <div>
      <div class="kicker">Interactive Java lab</div>
      <h1>Java concurrency,<br /><em>thread by thread.</em></h1>
      <p>
        Run the same batch of images sequentially and on a thread pool. See where Java spends time
        and check that every file produces the same result.
      </p>
      <div class="flex flex-wrap gap-3">
        <RouterLink
          :to="resume < 0 ? '/level/0/theory' : '/learn/' + lessons[resume].slug"
          class="primary"
          >{{ resume < 0 ? 'Start learning' : 'Continue learning' }} <ArrowRight :size="17"
        /></RouterLink>
        <RouterLink to="/playground" class="secondary"
          ><Play :size="15" />Try Playground</RouterLink
        >
      </div>
    </div>
    <svg
      class="machine"
      viewBox="0 0 540 400"
      role="img"
      aria-label="Layered JVM with three thread paths"
    >
      <defs>
        <pattern id="dots" width="17" height="17" patternUnits="userSpaceOnUse">
          <circle cx="7" cy="7" r="1.2" fill="#7775ce" opacity=".26" />
        </pattern>
        <linearGradient id="top" x2=".8" y2="1">
          <stop stop-color="#a69aff" />
          <stop offset=".5" stop-color="#7366fc" />
          <stop offset="1" stop-color="#4c47de" />
        </linearGradient>
        <linearGradient id="edge">
          <stop stop-color="#7371fa" />
          <stop offset=".5" stop-color="#453cd5" />
          <stop offset=".51" stop-color="#302cae" />
          <stop offset="1" stop-color="#534cdf" />
        </linearGradient>
        <linearGradient id="silver">
          <stop stop-color="#fefeff" />
          <stop offset="1" stop-color="#d9ddff" />
        </linearGradient>
        <linearGradient id="wall">
          <stop stop-color="#e9ebff" />
          <stop offset=".5" stop-color="#bfc2f7" />
          <stop offset=".51" stop-color="#888bd7" />
          <stop offset="1" stop-color="#c9ccff" />
        </linearGradient>
        <filter id="blur" x="-50%" y="-100%" width="200%" height="300%">
          <feGaussianBlur stdDeviation="16" />
        </filter>
        <path
          id="face"
          d="M148 125 Q135 117 149 109 L256 49 Q270 41 284 49 L391 109 Q405 117 392 125 L284 186 Q270 194 256 186Z"
        />
        <path id="side" d="M142 117v23q0 6 8 11l106 60q14 8 28 0l106-60q8-5 8-11v-23Z" />
        <path id="wire" d="M-3 155h52q10 0 21 7l62 36q10 6 20 6h34" />
      </defs>
      <rect width="540" height="400" fill="url(#dots)" />
      <ellipse
        cx="270"
        cy="301"
        rx="136"
        ry="45"
        fill="#4a43db"
        opacity=".22"
        filter="url(#blur)"
      />
      <g fill="none" stroke-linecap="round" stroke-width="2.6">
        <path d="M20 98h53q10 0 20 6l64 37h42M346 257h56q14 0 25 7l61 36h54" stroke="#9089ff" />
        <use href="#wire" stroke="#21bca7" />
        <use href="#wire" transform="translate(540 385) rotate(180)" stroke="#25bfa8" />
        <path
          d="M122 338h40l68-40M320 104l66-38h51M163 257h-51l-43 25H8M365 136h80l37-22h48"
          stroke="#f4a74f"
        />
      </g>
      <g v-for="(dy, i) in [126, 63, 0]" :key="dy" :transform="'translate(0 ' + dy + ')'">
        <use href="#side" :fill="i === 2 ? 'url(#edge)' : 'url(#wall)'" />
        <use
          href="#face"
          :fill="i === 2 ? 'url(#top)' : 'url(#silver)'"
          stroke="#fff"
          stroke-width="1.5"
        />
        <g transform="matrix(1 .56 0 1 161 143)">
          <rect width="46" height="5" rx="2.5" fill="#3430a1" opacity=".42" />
          <rect width="29" height="5" rx="2.5" :fill="['#fbb357', '#11beb2', '#acaaff'][i]" />
        </g>
        <circle
          v-for="j in [0, 1, 2]"
          :key="j"
          :cx="348 + j * 10"
          :cy="158 - j * 5.6"
          r="2.7"
          :fill="j === 0 ? '#3431be' : 'white'"
        />
      </g>
      <g
        transform="matrix(1 .56 -1 .56 270 117)"
        stroke="#fff"
        stroke-width="9"
        stroke-linecap="round"
        fill="none"
      >
        <path d="M-44-31h13C-2-31 2 31 31 31h13M-44 0h88M-44 31h13C-2 31 2-31 31-31h13" />
      </g>
      <g
        v-for="([x, y, c], i) in [
          [60, 158, '#22baa8'],
          [465, 277, '#8479fa'],
          [122, 338, '#efa553'],
          [435, 66, '#efa553'],
          [481, 194, '#22baa8'],
          [75, 98, '#8479fa'],
        ]"
        :key="i"
      >
        <circle :cx="x" :cy="y" r="13" :fill="String(c)" opacity=".14" />
        <circle :cx="x" :cy="y" r="6" :fill="String(c)" stroke="white" stroke-width="2" />
      </g>
    </svg>
  </section>
  <section class="prose">
    <div class="kicker">About the project</div>
    <h2>Why can adding threads slow a program down?</h2>
    <p>
      ThreadLab is a Java concurrency course built around a batch media processor. A worker waiting
      for a file leaves time for another task. A worker computing an image fingerprint competes for
      CPU time. Adding more workers can hide a wait or create a queue.
    </p>
    <p>
      Our goal is to see where that trade-off changes. Predict what will happen, change one setting
      and use the JVM timeline to explain the result. Check correctness first. A fast run that loses
      a file is a failed run.
    </p>
    <h2>Why image processing?</h2>
    <p>
      One photo can involve network transfer, CPU work and storage. Explore the stages below. Today
      you can upload JPG or PNG images and compare SHA-256 results. Dashed stages show future work.
    </p>
    <Pipeline />
    <div class="guide-links">
      <RouterLink to="/project">The Project · architecture and evolution →</RouterLink
      ><a :href="repo + '#roadmap'">Roadmap ↗</a>
    </div>
    <h2>Learn by experimenting</h2>
    <p>
      Start each level with an interactive model. Then inspect the Java code, run the demo and test
      your explanation. Follow the same batch from a single thread to shared queues and safe
      publication.
    </p>
  </section>
  <section v-for="(level, i) in published" :key="level.title" class="course-block mb-8">
    <div class="flex items-center justify-between gap-4">
      <div>
        <div class="kicker">Level {{ i }}</div>
        <h2>{{ level.title }}</h2>
      </div>
      <span>{{ progress.count(i) }} / {{ level.lessons.length }} complete</span>
    </div>
    <div class="guide-links">
      <RouterLink :to="'/level/' + i + '/theory'">Read level theory →</RouterLink
      ><RouterLink :to="'/level/' + i + '/assessment'">Level assessment →</RouterLink>
    </div>
    <div class="course-list">
      <RouterLink v-for="item in level.lessons" :key="item.slug" :to="'/learn/' + item.slug">
        <span>{{ item.number }}</span
        ><strong>{{ item.title }}</strong>
        <CircleCheck v-if="progress.completed.includes(item.slug)" color="#18ac93" :size="18" />
        <small class="ml-auto flex items-center gap-2"
          ><Clock3 :size="14" />{{ item.minutes }} min</small
        ><ChevronRight :size="18" />
      </RouterLink>
    </div>
  </section>
  <section class="prose">
    <h2>Technology and contributions</h2>
    <p>
      Java 25 runs the experiments. Spring Boot streams events to a Vue 3 and TypeScript interface.
      Maven and JUnit check the Java modules. Cloudflare Pages serves the site and Render hosts the
      API.
    </p>
    <p>
      To contribute, <a :href="repo + '#quick-start'">run ThreadLab locally</a> and share a
      reproducible example, a lesson correction or a test on <a :href="repo">GitHub ↗</a>.
    </p>
  </section>
</template>
