import { useEffect, useRef, useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { loginUrl } from '../auth/session'
import SaveJobButton from './SaveJobButton'
import {
  jobMatchTimeoutMs, loadMatchableResumes, requestJobMatches, uploadResume,
} from '../jobMatches/jobMatchesApi'
import { JobMatchError, jobMatchErrorMessage, scoreLabel } from '../jobMatches/jobMatchesView.ts'
import type { JobMatch, JobMatches, SavedResume } from '../jobMatches/jobMatchesView.ts'
import type { SavedJobsControl } from '../savedJobs/useSavedJobs'
import '../styles/SavedJobs.css'
import '../styles/JobMatches.css'

// Task 16.2: "Find jobs with AI" on the job search page. The job seeker picks
// a saved CV or uploads a new one, waits while the AI compares it with the
// open postings, then sees the best matches with the reasons.

type ResumesState =
  | { status: 'loading' }
  | { status: 'ready'; resumes: SavedResume[] }
  | { status: 'error'; message: string; sessionExpired: boolean }

type Stage =
  | { name: 'form'; problem: string | null; sessionExpired?: boolean }
  | { name: 'working'; message: string }
  | { name: 'done'; result: JobMatches }

const NEW_CV = 'new'

function Notice({ title, children, action, error = false }: {
  title: string
  children: ReactNode
  action?: ReactNode
  error?: boolean
}) {
  return (
    <div className="saved-notice" role={error ? 'alert' : 'status'}>
      <span className="saved-notice-mark" aria-hidden="true">{error ? '!' : '✦'}</span>
      <h2>{title}</h2>
      <p>{children}</p>
      {action && <div className="saved-notice-actions">{action}</div>}
    </div>
  )
}

function formatDay(value: string): string | null {
  const date = value ? new Date(value) : null
  if (!date || Number.isNaN(date.getTime())) return null
  return new Intl.DateTimeFormat('en-CA', { month: 'short', day: 'numeric', year: 'numeric' }).format(date)
}

function MatchCard({ match, rank, savedJobs }: { match: JobMatch; rank: number; savedJobs: SavedJobsControl }) {
  const { job } = match
  const deadline = formatDay(job.deadline)
  return (
    <li className="saved-card match-card">
      <div className="match-score" aria-label={`Match score ${match.score} out of 100`}>
        <strong>{match.score}</strong>
        <span>{scoreLabel(match.score)}</span>
      </div>
      <div className="saved-card-main">
        <span className="saved-category">#{rank}{job.category ? ` · ${job.category}` : ''}</span>
        <h3>{job.jobName}</h3>
        <p className="saved-details">{[job.company, job.location, job.salary].filter(Boolean).join(' · ')}</p>
        <h4 className="match-why">Why it matches</h4>
        <ul className="match-reasons">
          {match.reasons.map((reason, index) => <li key={index}>{reason}</li>)}
        </ul>
        {deadline && <p className="saved-dates">Deadline <time dateTime={job.deadline}>{deadline}</time></p>}
      </div>
      <div className="saved-card-actions">
        <Link className="saved-button" to={`/jobs/${job.id}/apply`}>Apply now</Link>
        {savedJobs.status === 'ready' && (
          <SaveJobButton
            jobName={job.jobName}
            saved={savedJobs.isSaved(job.id)}
            pending={savedJobs.pendingId === job.id}
            disabled={savedJobs.pendingId !== null}
            onToggle={() => savedJobs.toggle(job)}
          />
        )}
      </div>
    </li>
  )
}

function Results({ result, savedJobs, onRestart, onClose }: {
  result: JobMatches
  savedJobs: SavedJobsControl
  onRestart: () => void
  onClose: () => void
}) {
  const count = result.matches.length
  return (
    <>
      <div className="saved-results-top">
        <p role="status">
          {count} {count === 1 ? 'match' : 'matches'} for <strong>{result.resumeFileName}</strong> from{' '}
          {result.jobsConsidered} open {result.jobsConsidered === 1 ? 'job' : 'jobs'}
        </p>
        <button className="saved-refresh" type="button" onClick={onRestart}>
          <span aria-hidden="true">↺</span> Try another CV
        </button>
      </div>

      {result.jobsConsidered === 0 ? (
        <Notice title="No open jobs to match yet" action={
          <button className="saved-button" type="button" onClick={onClose}>Back to all jobs</button>
        }>
          There are no open postings you have not applied to. Check back when employers post new jobs.
        </Notice>
      ) : count === 0 ? (
        <Notice title="No strong matches right now" action={
          <button className="saved-button" type="button" onClick={onClose}>Back to all jobs</button>
        }>
          None of the open postings fit this CV well. Try another CV, or browse all jobs yourself.
        </Notice>
      ) : (
        <ul className="saved-list" aria-label="Jobs matched by AI">
          {result.matches.map((match, index) => (
            <MatchCard key={match.job.id} match={match} rank={index + 1} savedJobs={savedJobs} />
          ))}
        </ul>
      )}
      <p className="match-disclaimer">
        Suggestions are generated by AI from your CV and the posting details. Read each posting before you apply.
      </p>
    </>
  )
}

function CvForm({ resumes, problem, sessionExpired, onSubmit }: {
  resumes: SavedResume[]
  problem: string | null
  sessionExpired?: boolean
  onSubmit: (choice: SavedResume | File) => void
}) {
  const [choice, setChoice] = useState<string>(resumes.length > 0 ? String(resumes[0].id) : NEW_CV)
  const [file, setFile] = useState<File | null>(null)
  const [missingFile, setMissingFile] = useState(false)

  function submit(event: FormEvent) {
    event.preventDefault()
    if (choice === NEW_CV) {
      if (!file) {
        setMissingFile(true)
        return
      }
      onSubmit(file)
      return
    }
    const resume = resumes.find((item) => String(item.id) === choice)
    if (resume) onSubmit(resume)
  }

  return (
    <form className="match-form" onSubmit={submit} noValidate>
      <fieldset>
        <legend>Which CV should the AI use?</legend>
        {resumes.map((resume) => (
          <label key={resume.id} className="match-resume">
            <input
              type="radio"
              name="cv"
              value={resume.id}
              checked={choice === String(resume.id)}
              onChange={() => setChoice(String(resume.id))}
            />
            <span>{resume.fileName}</span>
            {formatDay(resume.uploadedAt) && <small>Uploaded {formatDay(resume.uploadedAt)}</small>}
          </label>
        ))}
        <label className="match-resume">
          <input type="radio" name="cv" value={NEW_CV} checked={choice === NEW_CV} onChange={() => setChoice(NEW_CV)} />
          <span>Upload a new CV</span>
          <small>PDF or DOCX, up to 5 MB</small>
        </label>
        {choice === NEW_CV && (
          <div className="match-upload">
            <label htmlFor="ai-cv-file">CV file</label>
            <input
              id="ai-cv-file"
              type="file"
              accept=".pdf,.docx,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document"
              aria-invalid={missingFile}
              onChange={(event) => {
                setFile(event.target.files?.[0] ?? null)
                setMissingFile(false)
              }}
            />
            {missingFile && <p className="match-field-error" role="alert">Choose a PDF or DOCX file to upload.</p>}
            <p className="match-privacy">The new CV is also saved to your Resumes.</p>
          </div>
        )}
      </fieldset>
      {problem && (
        <p className="saved-feedback saved-feedback--error" role="alert">
          {problem}{sessionExpired && <> <a href={loginUrl}>Sign in</a></>}
        </p>
      )}
      <button className="saved-button" type="submit">Find my matches</button>
      <p className="match-privacy">
        Your CV and the open job postings are sent to an AI service to rank the jobs. Nothing is shared with employers.
      </p>
    </form>
  )
}

export default function AiJobFinder({ savedJobs, onClose }: { savedJobs: SavedJobsControl; onClose: () => void }) {
  const [resumes, setResumes] = useState<ResumesState>({ status: 'loading' })
  const [attempt, setAttempt] = useState(0)
  const [stage, setStage] = useState<Stage>({ name: 'form', problem: null })
  const request = useRef<AbortController | null>(null)

  useEffect(() => {
    const controller = new AbortController()
    loadMatchableResumes(controller.signal).then((list) => {
      if (!controller.signal.aborted) setResumes({ status: 'ready', resumes: list })
    }).catch((error) => {
      if (controller.signal.aborted) return
      setResumes({
        status: 'error',
        message: error instanceof JobMatchError ? error.message : 'We could not load your resumes.',
        sessionExpired: error instanceof JobMatchError && error.kind === 'unauthenticated',
      })
    })
    return () => controller.abort()
  }, [attempt])

  useEffect(() => () => request.current?.abort(), [])

  async function start(choice: SavedResume | File) {
    request.current?.abort()
    const controller = new AbortController()
    request.current = controller
    let timedOut = false
    const timer = window.setTimeout(() => { timedOut = true; controller.abort() }, jobMatchTimeoutMs)
    try {
      let resume: SavedResume
      if (choice instanceof File) {
        setStage({ name: 'working', message: `Uploading ${choice.name}…` })
        resume = await uploadResume(choice, controller.signal)
        if (request.current !== controller) return
        setResumes((current) => current.status === 'ready'
          ? { status: 'ready', resumes: [resume, ...current.resumes] }
          : current)
      } else {
        resume = choice
      }
      setStage({ name: 'working', message: `Comparing ${resume.fileName} with the open job postings…` })
      const result = await requestJobMatches(resume, controller.signal)
      if (request.current === controller) setStage({ name: 'done', result })
    } catch (error) {
      if (request.current !== controller) return
      if (controller.signal.aborted && !timedOut) {
        setStage({ name: 'form', problem: null })
        return
      }
      setStage({
        name: 'form',
        problem: timedOut ? 'The AI service took too long to respond. Please try again.' : jobMatchErrorMessage(error),
        sessionExpired: error instanceof JobMatchError && error.kind === 'unauthenticated',
      })
    } finally {
      window.clearTimeout(timer)
    }
  }

  function cancel() {
    const controller = request.current
    request.current = null
    controller?.abort()
    setStage({ name: 'form', problem: null })
  }

  let body: ReactNode
  if (resumes.status === 'loading') {
    body = <Notice title="Loading your resumes">Getting your saved CVs…</Notice>
  } else if (resumes.status === 'error') {
    body = <Notice title="We couldn’t load your resumes" error action={resumes.sessionExpired
      ? <a className="saved-button" href={loginUrl}>Sign in</a>
      : <button className="saved-button" type="button" onClick={() => {
        setResumes({ status: 'loading' })
        setAttempt((value) => value + 1)
      }}>Try again</button>}>
      {resumes.message}
    </Notice>
  } else if (stage.name === 'working') {
    body = (
      <div className="match-loading" role="status" aria-live="polite">
        <span className="match-spinner" aria-hidden="true" />
        <div>
          <h2>Finding jobs that fit your CV</h2>
          <p>{stage.message} This can take up to a minute.</p>
        </div>
        <button className="saved-button saved-button--plain" type="button" onClick={cancel}>Cancel</button>
      </div>
    )
  } else if (stage.name === 'done') {
    body = <Results result={stage.result} savedJobs={savedJobs}
      onRestart={() => setStage({ name: 'form', problem: null })} onClose={onClose} />
  } else {
    body = <CvForm resumes={resumes.resumes} problem={stage.problem} sessionExpired={stage.sessionExpired} onSubmit={start} />
  }

  return (
    <section className="ai-finder" aria-labelledby="ai-finder-title">
      <div className="ai-finder-top">
        <div>
          <p className="section-kicker">AI JOB MATCHING</p>
          <h2 id="ai-finder-title">Find jobs with AI</h2>
          <p>The AI reads your CV and picks the open postings that suit you best, with the reasons.</p>
        </div>
        <button className="saved-button saved-button--plain" type="button" onClick={onClose}>
          Back to all jobs
        </button>
      </div>
      {body}
    </section>
  )
}
