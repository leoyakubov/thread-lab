import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

const read = (path) => readFileSync(new URL(path, import.meta.url), 'utf8')
const content = '../../content/levels/00-execution-fundamentals/'
const { lessons } = JSON.parse(read(content + 'level.json'))

test('Level 0 has five distinct lesson routes', () => {
  assert.equal(lessons.length, 5)
  assert.equal(new Set(lessons.map((l) => l.slug)).size, lessons.length)
})

for (const lesson of lessons) {
  test(lesson.title, () => {
    const md = read(content + lesson.slug + '.md')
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
    const module = { Execution: 'core', Workloads: 'workloads' }[lesson.source]
    const source = read(
      '../../backend/lab-' +
        module +
        '/src/main/java/dev/threadlab/' +
        module +
        '/' +
        lesson.source +
        '.java',
    )
    assert.ok(source.includes(' ' + lesson.method + '('), 'Missing Java example')
  })
}
