export const origin = import.meta.env.VITE_API_ORIGIN || ''

// Share a pending cold start between the course and Playground. No background timer.
let pending: Promise<number> | undefined
export function checkJvm(): Promise<number> {
  pending ??= fetch(origin + '/api/status', { signal: AbortSignal.timeout(90000), cache: 'no-store' })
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
