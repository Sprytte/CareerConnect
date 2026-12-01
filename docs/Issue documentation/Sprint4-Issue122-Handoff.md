# Sprint 4: allow the user to let AI find jobs for them (issue #122, task 16.2)

Frontend for US-16 "AI-Assisted Job Search" (#120). Uses the endpoint from
#121 (`GET /api/v1/job-postings/matches`), so this branch is built on top of
the #121 branch.

## Interface

- **New option on the job search page**: signed-in job seekers see
  "Not sure where to start? Let AI compare your CV with the open jobs" with a
  **Find jobs with AI** button above the results. Signed-out visitors see a
  sign-in link instead; recruiters see nothing.
- **Which CV**: the panel lists the user's saved PDF and DOCX resumes, newest
  first and preselected, plus **Upload a new CV**. A new CV goes through the
  existing resume upload (`POST /api/v1/resumes`), so it is also saved to
  Resumes, and is then used for the match. With no saved CV, the upload
  option is preselected.
- **Loading symbol**: a spinner with "Finding jobs that fit your CV" while the
  CV uploads and the AI works, with **Cancel**. The page stops waiting after
  90 seconds.
- **Returned postings**: up to 5 matches, best first, each with a score out
  of 100 and a label (Strong, Good or Possible match), the reasons, **Apply
  now** and **Save job**. **Try another CV** goes back to the choice, and
  **Back to all jobs** returns to the normal search. The search filters are
  hidden while the AI panel is open, since they do not apply to it.

## Error handling

| Situation | What the user sees |
| --- | --- |
| Wrong file type, empty or over 5 MB | "Choose a PDF or DOCX file." (or the size message), before uploading |
| Upload option without a file | "Choose a PDF or DOCX file to upload." |
| No open jobs / no fitting jobs | "No open jobs to match yet" / "No strong matches right now" |
| AI key missing (503) | "AI job matching is not set up on this server yet" |
| AI busy (429), timeout (504) | Wait and try again messages |
| Unexpected AI reply (502) or network error | "could not suggest jobs this time" / connection message |
| Session expired (401) | Message with a sign-in link |

## Files

- `src/components/AiJobFinder.tsx`: the panel (CV choice, loading, results).
- `src/jobMatches/jobMatchesApi.ts`: resume list, new CV upload, match request.
- `src/jobMatches/jobMatchesView.ts`: reading the reply, score labels, error
  messages (pure functions).
- `src/components/SearchJobs.tsx`: the option and switching to the panel.
- `src/styles/JobMatches.css`.

## Tests

`tests/jobMatchesView.test.ts` (9 tests, `npm test`): reading the reply,
dropping malformed or repeated matches, score limits, the saved CV list and
the error messages.
