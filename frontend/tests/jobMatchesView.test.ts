import { describe, it } from 'node:test'
import assert from 'node:assert/strict'

import {
  jobMatchErrorFor,
  jobMatchErrorMessage,
  parseJobMatches,
  parseSavedResumes,
  scoreLabel,
} from '../src/jobMatches/jobMatchesView.ts'

const job = (id: number, jobName = `Role ${id}`) => ({
  id, userId: 'recruiter|one', jobName, company: 'Acme', description: 'Java APIs', location: 'Montreal',
  category: 'Software', salary: '$70k', dateCreated: '2026-11-01T09:00:00', deadline: '2026-12-31T23:59:00', archived: false,
})

describe('parseJobMatches', () => {
  it('reads the documented reply, best score first', () => {
    const result = parseJobMatches({
      resumeFileName: 'resume.pdf',
      jobsConsidered: 4,
      matches: [
        { job: job(2), score: 61, reasons: ['You list SQL.'] },
        { job: job(1), score: 88, reasons: ['You build Spring Boot APIs.', 'You use Java.'] },
      ],
    })
    assert.equal(result?.resumeFileName, 'resume.pdf')
    assert.equal(result?.jobsConsidered, 4)
    assert.deepEqual(result?.matches.map((match) => match.job.id), [1, 2])
    assert.deepEqual(result?.matches[0].reasons, ['You build Spring Boot APIs.', 'You use Java.'])
  })

  it('drops matches without a posting, a score or reasons, and repeated postings', () => {
    const result = parseJobMatches({
      jobsConsidered: 3,
      matches: [
        { job: null, score: 90, reasons: ['Deleted posting'] },
        { job: { id: 'x', jobName: 'Bad id' }, score: 90, reasons: ['Bad id'] },
        { job: job(1), reasons: ['No score'] },
        { job: job(2), score: 70, reasons: [] },
        { job: job(3), score: 80, reasons: ['  ', 4, 'You use Java.'] },
        { job: job(3), score: 50, reasons: ['Repeat'] },
      ],
    }, 'cv.docx')
    assert.equal(result?.resumeFileName, 'cv.docx')
    assert.deepEqual(result?.matches.map((match) => [match.job.id, match.score, match.reasons]), [[3, 80, ['You use Java.']]])
  })

  it('keeps scores between 0 and 100', () => {
    const result = parseJobMatches({ matches: [
      { job: job(1), score: 140, reasons: ['a'] },
      { job: job(2), score: -5, reasons: ['b'] },
    ] })
    assert.deepEqual(result?.matches.map((match) => match.score), [100, 0])
  })

  it('accepts an empty list', () => {
    assert.deepEqual(parseJobMatches({ resumeFileName: 'r.pdf', jobsConsidered: 0, matches: [] })?.matches, [])
  })

  it('rejects replies that are not the documented shape', () => {
    for (const reply of [null, 'text', [], {}, { matches: {} }, { summary: 'Great fit' }]) {
      assert.equal(parseJobMatches(reply), null)
    }
  })
})

describe('parseSavedResumes', () => {
  it('keeps PDF and DOCX resumes, newest first', () => {
    const resumes = parseSavedResumes([
      { id: 1, fileName: 'old.pdf', uploadedAt: '2026-10-01T10:00:00' },
      { id: 2, fileName: 'notes.txt', uploadedAt: '2026-11-02T10:00:00' },
      { id: 3, fileName: 'new.DOCX', uploadedAt: '2026-11-03T10:00:00' },
      { id: -1, fileName: 'bad.pdf' },
      null,
    ])
    assert.deepEqual(resumes.map((resume) => resume.id), [3, 1])
  })

  it('returns an empty list for anything else', () => {
    assert.deepEqual(parseSavedResumes({ id: 1 }), [])
  })
})

describe('messages', () => {
  it('labels scores', () => {
    assert.equal(scoreLabel(90), 'Strong match')
    assert.equal(scoreLabel(60), 'Good match')
    assert.equal(scoreLabel(20), 'Possible match')
  })

  it('maps each status to a message the user can act on', () => {
    assert.equal(jobMatchErrorFor(401).kind, 'unauthenticated')
    assert.equal(jobMatchErrorFor(403).kind, 'forbidden')
    assert.equal(jobMatchErrorFor(404).kind, 'not-found')
    assert.equal(jobMatchErrorFor(422).kind, 'unreadable')
    assert.equal(jobMatchErrorFor(429).kind, 'busy')
    assert.equal(jobMatchErrorFor(503).kind, 'not-configured')
    assert.equal(jobMatchErrorFor(504).kind, 'timeout')
    assert.equal(jobMatchErrorFor(502).kind, 'failed')
    assert.match(jobMatchErrorMessage(new Error('x')), /Something went wrong/)
  })
})
