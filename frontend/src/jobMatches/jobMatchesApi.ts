import { backendUrl } from '../constants'
import { resumeFileProblem } from '../resumeFeedback/resumeFeedbackApi'
import {
  JobMatchError, jobMatchErrorFor, parseJobMatches, parseSavedResumes,
} from './jobMatchesView.ts'
import type { JobMatches, SavedResume } from './jobMatchesView.ts'

// Task 16.2: the browser asks the backend (Task 16.1) to match a saved CV
// with the open job postings. The backend loads the CV and owns the AI key;
// the browser only sends the resume ID.

export const jobMatchTimeoutMs = 90_000

export async function loadMatchableResumes(signal: AbortSignal): Promise<SavedResume[]> {
  const response = await fetch(`${backendUrl}/api/v1/resumes`, {
    credentials: 'include', headers: { Accept: 'application/json' }, cache: 'no-store', signal,
  })
  if (!response.ok || response.redirected) throw jobMatchErrorFor(response.redirected ? 401 : response.status)
  return parseSavedResumes(await response.json().catch(() => null))
}

/** Saves a new CV with the existing resume upload, so it can be matched. */
export async function uploadResume(file: File, signal: AbortSignal): Promise<SavedResume> {
  const problem = resumeFileProblem(file)
  if (problem) throw new JobMatchError('unreadable', problem)
  const body = new FormData()
  body.append('file', file)
  let response: Response
  try {
    response = await fetch(`${backendUrl}/api/v1/resumes`, {
      method: 'POST', credentials: 'include', headers: { Accept: 'application/json' }, body, signal,
    })
  } catch (error) {
    if (signal.aborted) throw error
    throw new JobMatchError('failed', 'We could not reach CareerConnect. Check your connection and try again.')
  }
  if (!response.ok || response.redirected) {
    if (response.status === 401 || response.redirected) throw jobMatchErrorFor(401)
    throw new JobMatchError('failed', 'Your resume could not be uploaded. Check the file and try again.')
  }
  const [saved] = parseSavedResumes([await response.json().catch(() => null)])
  if (!saved) throw new JobMatchError('failed', 'Your resume was uploaded, but we could not read the reply. Pick it from your saved resumes.')
  return saved
}

export async function requestJobMatches(resume: SavedResume, signal: AbortSignal): Promise<JobMatches> {
  let response: Response
  try {
    response = await fetch(`${backendUrl}/api/v1/job-postings/matches?resumeId=${resume.id}`, {
      credentials: 'include',
      headers: { Accept: 'application/json' },
      cache: 'no-store',
      signal,
    })
  } catch (error) {
    if (signal.aborted) throw error
    throw new JobMatchError('failed', 'We could not reach CareerConnect. Check your connection and try again.')
  }
  if (!response.ok || response.redirected) throw jobMatchErrorFor(response.redirected ? 401 : response.status)

  const matches = parseJobMatches(await response.json().catch(() => null), resume.fileName)
  if (!matches) {
    throw new JobMatchError('failed', 'The AI service returned matches we could not read. Please try again.')
  }
  return matches
}
