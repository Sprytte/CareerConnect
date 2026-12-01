// Explicit .ts extensions let Node run this module directly in the unit tests.
import type { Job } from '../jobs/jobApi.ts'

// Task 16.2: reading the AI job matches reply and the saved-resume list.
// Pure functions, so the rules can be checked without a browser.

export type JobMatch = {
  job: Job
  score: number // 0 to 100, checked by the backend.
  reasons: string[]
}

export type JobMatches = {
  resumeFileName: string
  jobsConsidered: number
  matches: JobMatch[]
}

export type SavedResume = { id: number; fileName: string; uploadedAt: string }

export type JobMatchErrorKind =
  | 'unauthenticated' | 'forbidden' | 'not-found' | 'unreadable' | 'busy'
  | 'not-configured' | 'not-available' | 'timeout' | 'failed'

export class JobMatchError extends Error {
  readonly kind: JobMatchErrorKind

  constructor(kind: JobMatchErrorKind, message: string) {
    super(message)
    this.name = 'JobMatchError'
    this.kind = kind
  }
}

const record = (value: unknown): Record<string, unknown> | null =>
  typeof value === 'object' && value !== null && !Array.isArray(value) ? value as Record<string, unknown> : null

const isId = (value: unknown): value is number =>
  typeof value === 'number' && Number.isSafeInteger(value) && value > 0

function parseJob(value: unknown): Job | null {
  const job = record(value)
  if (!job || !isId(job.id) || typeof job.jobName !== 'string' || !job.jobName.trim()) return null
  const text = (field: string) => (typeof job[field] === 'string' ? job[field] as string : '')
  return {
    id: job.id,
    userId: text('userId'),
    jobName: job.jobName,
    company: text('company'),
    description: text('description'),
    location: text('location'),
    category: text('category'),
    salary: text('salary'),
    dateCreated: text('dateCreated'),
    deadline: text('deadline'),
    archived: job.archived === true,
  }
}

function parseMatch(value: unknown): JobMatch | null {
  const match = record(value)
  const job = match ? parseJob(match.job) : null
  if (!match || !job || typeof match.score !== 'number' || !Number.isFinite(match.score)) return null
  const reasons = Array.isArray(match.reasons)
    ? match.reasons.filter((reason): reason is string => typeof reason === 'string' && reason.trim() !== '')
    : []
  if (reasons.length === 0) return null
  return { job, score: Math.round(Math.min(100, Math.max(0, match.score))), reasons }
}

/** Returns null when the reply is not the documented shape. */
export function parseJobMatches(value: unknown, fallbackName = 'your resume'): JobMatches | null {
  const reply = record(value)
  if (!reply || !Array.isArray(reply.matches)) return null
  const seen = new Set<number>()
  const matches: JobMatch[] = []
  for (const item of reply.matches) {
    const match = parseMatch(item)
    if (match && !seen.has(match.job.id)) {
      seen.add(match.job.id)
      matches.push(match)
    }
  }
  return {
    resumeFileName: typeof reply.resumeFileName === 'string' && reply.resumeFileName.trim()
      ? reply.resumeFileName : fallbackName,
    jobsConsidered: typeof reply.jobsConsidered === 'number' && reply.jobsConsidered >= 0
      ? Math.floor(reply.jobsConsidered) : 0,
    matches: matches.sort((a, b) => b.score - a.score),
  }
}

/** Only PDF and DOCX resumes can be matched; newest first. */
export function parseSavedResumes(value: unknown): SavedResume[] {
  if (!Array.isArray(value)) return []
  return value
    .map(record)
    .filter((item): item is Record<string, unknown> => item !== null)
    .filter((item) => isId(item.id) && typeof item.fileName === 'string' && /\.(pdf|docx)$/i.test(item.fileName))
    .map((item) => ({
      id: item.id as number,
      fileName: item.fileName as string,
      uploadedAt: typeof item.uploadedAt === 'string' ? item.uploadedAt : '',
    }))
    .sort((a, b) => b.uploadedAt.localeCompare(a.uploadedAt))
}

export function scoreLabel(score: number): string {
  if (score >= 75) return 'Strong match'
  if (score >= 50) return 'Good match'
  return 'Possible match'
}

export function jobMatchErrorFor(status: number): JobMatchError {
  switch (status) {
    case 401: return new JobMatchError('unauthenticated', 'Your session has expired. Sign in again to get job matches.')
    case 403: return new JobMatchError('forbidden', 'Job matches are available to job seeker accounts only.')
    case 404: return new JobMatchError('not-found', 'That resume could not be found. Refresh the page and pick another one.')
    case 400:
    case 413:
    case 415:
    case 422: return new JobMatchError('unreadable', 'We could not read that resume. Upload a PDF or DOCX file with selectable text and try again.')
    case 429: return new JobMatchError('busy', 'The AI service is busy right now. Wait a minute and try again.')
    case 503: return new JobMatchError('not-configured', 'AI job matching is not set up on this server yet. Please try again later.')
    case 504: return new JobMatchError('timeout', 'The AI service took too long to respond. Please try again.')
    case 405: return new JobMatchError('not-available', 'AI job matching is not available yet. Please check back soon.')
    default: return new JobMatchError('failed', 'The AI service could not suggest jobs this time. Please try again.')
  }
}

export function jobMatchErrorMessage(error: unknown): string {
  return error instanceof JobMatchError
    ? error.message
    : 'Something went wrong while finding job matches. Please try again.'
}
