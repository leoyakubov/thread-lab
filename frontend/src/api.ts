export const origin = import.meta.env.VITE_API_ORIGIN || ''

// Share a pending cold start between the course and Playground. No background timer.
let pending: Promise<number> | undefined
export function checkJvm(): Promise<number> {
  pending ??= fetch(origin + '/api/status', {
    signal: AbortSignal.timeout(90000),
    cache: 'no-store',
  })
    .then(async (response) => {
      if (!response.ok) throw new Error('JVM is unavailable')
      const status = await response.json()
      if (typeof status.java !== 'number') throw new Error('Invalid JVM response')
      return status.java
    })
    .finally(() => {
      pending = undefined
    })
  return pending
}

export class InvalidBatchError extends Error {}
export class BusyError extends Error {}

// Spring emits a single JSON data line per SSE event. Chunks may split a line anywhere.
export async function* streamRun(path: string, body: object, signal: AbortSignal) {
  const response = await fetch(origin + path, {
    method: 'POST',
    headers: body instanceof FormData ? undefined : { 'Content-Type': 'application/json' },
    body: body instanceof FormData ? body : JSON.stringify(body),
    signal,
  })
  if (body instanceof FormData && [400, 413, 415].includes(response.status))
    throw new InvalidBatchError()
  if (response.status === 429) throw new BusyError()
  if (
    !response.ok ||
    !response.body ||
    !response.headers.get('content-type')?.includes('text/event-stream')
  )
    throw Error()
  const reader = response.body.pipeThrough(new TextDecoderStream()).getReader()
  try {
    let buffer = ''
    while (true) {
      const { value, done } = await reader.read()
      if (done) throw Error()
      buffer += value
      const lines = buffer.split('\n')
      buffer = lines.pop()!
      for (const line of lines) {
        if (!line.startsWith('data:')) continue
        yield JSON.parse(line.slice(5))
      }
    }
  } finally {
    reader.releaseLock()
  }
}
