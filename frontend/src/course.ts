import fundamentals from '../../content/levels/00-execution-fundamentals/level.json'
import memory from '../../content/levels/02-java-memory-model/level.json'
import classic from '../../content/levels/01-classic-threads/level.json'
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
const experimentFiles = import.meta.glob(
  '../../backend/lab-experiments/src/main/java/dev/threadlab/experiments/*.java',
  { eager: true, query: '?raw', import: 'default' },
) as Record<string, string>
const sources: Record<string, string> = {
  Execution: execution,
  Workloads: workloads,
  ...Object.fromEntries(
    Object.entries(experimentFiles).map(([file, text]) => [
      file.split('/').pop()!.replace('.java', ''),
      text,
    ]),
  ),
}
const probes: Record<string, string> = {
  DaemonThreads: 'ShutdownProbe',
  Deadlocks: 'LockProbe',
  ProducerConsumer: 'BoundedBuffer',
  WorkerPool: 'TeachingPool',
  PoolShutdown: 'TeachingPool',
}
const manifests = [
  { ...fundamentals, folder: '00-execution-fundamentals' },
  { ...classic, folder: '01-classic-threads' },
  { ...memory, folder: '02-java-memory-model' },
]

export const lessons = manifests.flatMap((level, levelIndex) =>
  level.lessons.map((lesson, i) => {
    const source = sources[lesson.source]
    const lines = source.split('\n')
    const start = lines.findIndex(
      (line) => line.includes(' static ') && line.includes(' ' + lesson.method + '('),
    )
    const end = lines.findIndex((line, n) => n > start && line === '    }')
    const excerpt = lines
      .slice(start, end + 1)
      .map((line) => line.slice(4))
      .join('\n')
    return {
      ...lesson,
      code: levelIndex === 2 || lesson.source === 'Workloads' ? source : excerpt,
      probe: probes[lesson.source],
      probeCode:
        probes[lesson.source] === 'TeachingPool'
          ? sources.TeachingPool + '\n' + sources.BoundedBuffer
          : sources[probes[lesson.source]],
      predictions:
        'predictions' in lesson && Array.isArray(lesson.predictions)
          ? lesson.predictions
          : undefined,
      expected:
        'expected' in lesson && typeof lesson.expected === 'number' ? lesson.expected : undefined,
      level: levelIndex,
      number: levelIndex + '.' + (i + 1),
      text: texts['../../content/levels/' + level.folder + '/' + lesson.slug + '.md'],
    }
  }),
)

type Question = {
  question: string
  options: string[]
  correct: number
  why: string
  review: string
}
const assessments = import.meta.glob('../../content/levels/*/assessment.json', {
  eager: true,
  import: 'default',
}) as Record<string, Question[]>
export const published = manifests.map((level, i) => ({
  title: level.title,
  theory: texts['../../content/levels/' + level.folder + '/theory.md'],
  questions: assessments['../../content/levels/' + level.folder + '/assessment.json'],
  lessons: lessons.filter((lesson) => lesson.level === i),
}))

export const levels = [
  ...published.map((level) => level.title),
  'Executors & Coordination',
  'Fork/Join',
  'Async Concurrency',
  'Modern Concurrency',
  'Production Scenarios',
  'JVM & Performance',
  'Distributed Concurrency',
  'Java Concurrency in Frameworks',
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
  function count(level: number) {
    return published[level].lessons.filter((item) => completed.value.includes(item.slug)).length
  }
  return { completed, dark, toggle, theme, count }
})
