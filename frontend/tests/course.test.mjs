import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

const read = (path) => readFileSync(new URL(path, import.meta.url), 'utf8')
const [base, classic, memory] = [
  '00-execution-fundamentals',
  '01-classic-threads',
  '02-java-memory-model',
].map((folder) => {
  const content = '../../content/levels/' + folder + '/'
  return JSON.parse(read(content + 'level.json')).lessons.map((lesson) => ({ ...lesson, content }))
})
const lessons = [...base, ...classic, ...memory]

test('Lesson routes are unique across levels', () => {
  assert.equal(memory.length, 9)
  assert.equal(base.length, 5)
  assert.equal(classic.length, 12)
  assert.equal(classic[0].slug, 'run-vs-start')
  assert.equal(classic[1].slug, 'thread-lifecycle')
  assert.equal(classic[2].slug, 'sleep-and-join')
  assert.equal(new Set(lessons.map((l) => l.slug)).size, lessons.length)
})

for (const lesson of lessons) {
  test(lesson.title, () => {
    const md = read(lesson.content + lesson.slug + '.md')
    assert.match(md, /^## Common mistake$/m)
    assert.match(md, /^## Takeaway$/m)
    for (const key of [
      'intro',
      'prediction',
      'answer',
      'practice',
      'question',
      'why',
      'interview',
      'response',
    ]) {
      assert.ok(lesson[key]?.trim(), 'Missing ' + key)
    }
    assert.ok(lesson.options[lesson.correct])
    assert.ok(lesson.options.length >= 2)
    assert.equal(new Set(lesson.options).size, lesson.options.length)
    const module = !base.includes(lesson)
      ? 'experiments'
      : { Execution: 'core', Workloads: 'workloads' }[lesson.source]
    if (memory.includes(lesson) || classic.indexOf(lesson) >= 3) {
      assert.ok(lesson.predictions[lesson.expected])
      assert.equal(new Set(lesson.predictions).size, 3)
      const registry = read(
        '../../backend/lab-experiments/src/main/java/dev/threadlab/experiments/ClassicLabs.java',
      )
      assert.ok(registry.includes('"' + lesson.slug + '", ' + lesson.source + '::run'))
    }
    const source = read(
      '../../backend/lab-' +
        module +
        '/src/main/java/dev/threadlab/' +
        module +
        '/' +
        lesson.source +
        '.java',
    )
    assert.ok(
      source
        .split('\n')
        .some((line) => line.includes(' static ') && line.includes(' ' + lesson.method + '(')),
      'Missing Java example',
    )
  })
}

for (const level of [base, classic, memory]) {
  test('Level guide and assessment for ' + level[0].content, () => {
    const directory = level[0].content
    const theory = read(directory + 'theory.md')
    assert.equal(theory.split('<!-- model -->').length, 2)
    assert.match(theory, /^## How This Applies to Our Project$/m)
    assert.match(theory, /^## Interview questions$/m)
    assert.match(theory, /^```java$/m)
    const questions = JSON.parse(read(directory + 'assessment.json'))
    assert.ok(questions.length >= 5)
    assert.equal(new Set(questions.map((q) => q.question)).size, questions.length)
    for (const q of questions) {
      assert.ok(q.question.trim() && q.why.trim())
      assert.ok(q.options.length >= 2 && q.options[q.correct])
      assert.equal(new Set(q.options).size, q.options.length)
      assert.ok(level.some((l) => l.slug === q.review))
    }
  })
}
