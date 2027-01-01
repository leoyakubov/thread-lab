import level from '../../content/levels/00-execution-fundamentals/level.json'
import { defineStore } from 'pinia'
import { ref } from 'vue'
import execution from '../../backend/lab-core/src/main/java/dev/threadlab/core/Execution.java?raw'
import workloads from '../../backend/lab-workloads/src/main/java/dev/threadlab/workloads/Workloads.java?raw'

const texts = import.meta.glob('../../content/levels/*/*.md', {
  eager: true,
  query: '?raw',
  import: 'default',
}) as Record<string, string>

export const repo = 'https://github.com/leoyakubov/thread-lab'
export const lab = repo + '/blob/main/docs/experiments/00-execution-fundamentals.md'
export const lessons = level.lessons.map((lesson, i) => {
  const source = lesson.source === 'Workloads' ? workloads : execution
  const start = source.split('\n').findIndex((line) => line.includes(' ' + lesson.method + '('))
  const lines = source.split('\n')
  const end = lines.findIndex((line, n) => n > start && line === '    }')
  const code = lines
    .slice(start, end + 1)
    .map((line) => line.slice(4))
    .join('\n')
  return {
    ...lesson,
    code,
    number: '0.' + (i + 1),
    text: texts['../../content/levels/00-execution-fundamentals/' + lesson.slug + '.md'],
  }
})

export const levels = [
  level.title,
  'Classic Threads',
  'Java Memory Model',
  'Executors & Coordination',
  'Fork/Join',
  'Async Concurrency',
  'Modern Concurrency',
  'Production Scenarios',
  'JVM & Performance',
  'Distributed Concurrency',
]

export const useProgress = defineStore('progress', () => {
  const completed = ref(
    lessons.filter((l) => localStorage.getItem(l.slug) === 'done').map((l) => l.slug),
  )
  const dark = ref(localStorage.getItem('theme') === 'dark')
  function toggle(slug: string) {
    if (completed.value.includes(slug)) {
      completed.value = completed.value.filter((id) => id !== slug)
      localStorage.removeItem(slug)
    } else {
      completed.value.push(slug)
      localStorage.setItem(slug, 'done')
    }
  }
  function theme() {
    dark.value = !dark.value
    localStorage.setItem('theme', dark.value ? 'dark' : 'light')
  }
  return { completed, dark, toggle, theme }
})
