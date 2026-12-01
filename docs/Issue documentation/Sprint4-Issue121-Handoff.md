# Sprint 4: match the user's CV with job postings (issue #121, task 16.1)

Backend for US-16 "AI-Assisted Job Search" (#120), the second required AI
feature: recommend relevant jobs based on the user's profile and resume. The
job search option that uses it is #122. Built on main `7b81e72`.

## Endpoint

`GET /api/v1/job-postings/matches?resumeId={id}` (new `JobMatchController`),
job seekers only, `Cache-Control: no-store`. Documented in `docs/API.md`.

- `resumeId` is optional. Without it the user's default CV is used: their most
  recently uploaded PDF or DOCX resume. With no such resume the answer is 404
  "Upload a PDF or DOCX resume to get job matches".
- The reply lists up to 5 open postings, best first, each with a score out of
  100 and one to three reasons.

## Code

New package `JobMatchingManagement`:

- `JobMatchService.findMatches` picks the CV, loads it through
  `ResumeFeedbackService.loadSavedResume` (the saved-resume checks from AI
  feedback, now shared), collects the valid postings and checks the AI reply.
- `GeminiJobMatchGenerator` calls Gemini with the same `GEMINI_API_KEY` and
  `GEMINI_MODEL` settings as resume feedback. No new configuration.
- The prompt is in `src/main/resources/prompts/job-matching.txt`, not in the
  Java code.

No database change. `JobPostingController` is not changed; the new route lives
in its own controller under the same `/api/v1/job-postings` path.

## AI validation (guideline 5.4)

| Item | Description |
| --- | --- |
| Purpose | Suggest which open postings fit a job seeker best, and explain why, so they can decide where to apply. |
| Inputs | One saved resume, the one chosen or the default CV (PDF sent as a file, DOCX as extracted text). The titles of up to 10 jobs the user saved or applied to (the profile has no skills fields, so this is the profile signal). Up to 40 open postings: id, title, company, location, category and the first 600 characters of the description. |
| Not sent | The user's name, email, user ID, salary fields and recruiter IDs. Postings that are archived, past their deadline or already applied to. |
| Prompt and model | `prompts/job-matching.txt`, sent as `system_instruction`. Model from `GEMINI_MODEL` (default `gemini-3.8-flash`). `response_mime_type: application/json` with a response schema. |
| Expected output | `{"matches": [{"jobId", "score" 0-100, "reasons": 1-3 sentences}]}`, at most 5 entries, citing the resume and the posting. |
| Validation | The server keeps only job IDs that were in the list it sent, so the AI cannot recommend a posting that does not exist or is closed. Repeats, entries without reasons and non-integer IDs are dropped; scores are limited to 0-100; at most 5 are kept, sorted by score. A reply that is not exactly one JSON object with a `matches` list is a `502`, never shown as a result. |
| Prompt injection | Instructions are only in the system instruction. The resume, job titles and postings are in the user message between `<resume-…>`, `<interests-…>` and `<jobs-…>` markers with a new random suffix each request, and the prompt says that text inside them is data. Even if text in a resume or posting changed the ranking, the ID check above still applies. |
| Limitations | Scores are the model's judgement, not a measurement. Only the newest 40 open postings are considered. Long descriptions are cut at 600 characters. A scanned PDF with no text may give no matches. Results are not stored; each request calls the AI again. |
| Privacy | The resume and posting text are sent to Google Gemini; the job search page says so before the request (#122). Nothing is shared with employers or saved. The key, resume and reply are never logged. |
| Failure handling | No key or rejected key: 503 "not set up". Rate limit: 429 "busy". Timeout: 504. Provider error or bad format: 502. No open postings: an empty result without calling the AI. |

### Test inputs

Automated (no key needed, run in CI):

| Case | Test | Expected |
| --- | --- | --- |
| Representative resume and postings | `GeminiJobMatchGeneratorTest.sendsTheResumeAndPostingsWithTheKeyInAHeaderAndReturnsTheRanking` | Ranking read; key only in the header; PDF inline; schema sent |
| Archived, expired and applied postings | `JobMatchServiceTest.sendsOnlyOpenPostingsTheUserHasNotAppliedTo` | Not sent to the AI |
| AI returns an unknown or closed job ID | `JobMatchServiceTest.keepsOnlyPostingsThatWereSentAndOrdersThemByScore` | Dropped |
| Score out of range, repeats, empty reasons | same test, plus `returnsAtMostFiveMatchesWithScoresBetweenZeroAndOneHundred` | Scores 0-100, repeats and empty entries dropped, max 5 |
| No open postings | `JobMatchServiceTest.doesNotCallTheAiServiceWhenNoPostingsAreOpen` | Empty result; AI not called |
| Many postings, long descriptions | `JobMatchServiceTest.sendsTheNewestFortyPostingsWithShortDescriptions` | 40 newest, 600 characters each |
| Injection text in a DOCX resume and in a posting | `GeminiJobMatchGeneratorTest.keepsInstructionsInsideTheResumeAndPostingsInsideTheirBlocks` | Stays inside its block; instructions only in the system instruction |
| Prose, arrays, trailing text, two objects, blocked reply | `GeminiJobMatchGeneratorTest.doesNotShowAReplyOutsideTheExpectedFormat` | 502 |
| Malformed entries (text ID, fractional ID, no score) | `GeminiJobMatchGeneratorTest.skipsEntriesThatCannotBeChecked` | Skipped |
| Provider errors and missing key | `mapsProviderErrorsToClearStatuses`, `withoutAKeyNothingIsSent` | 429 / 503 / 502; no request without a key |
| No resume ID given | `JobMatchServiceTest.usesTheNewestPdfOrDocxResumeWhenNoneIsChosen` | Newest PDF or DOCX is used |
| No PDF or DOCX resume saved | `JobMatchServiceTest.withoutASavedResumeAsksForOneAndSendsNothing` | 404; AI not called |
| Recruiter or signed-out user | `JobMatchControllerTest` | 403 / 401 |

Live check with a real key (recorded in the acceptance test issue for #120):

| Case | Input | Check |
| --- | --- | --- |
| Representative | A developer resume, with a matching developer posting and an unrelated posting open | The developer posting is ranked first; every reason names something that is in the resume and in the posting |
| Edge: unrelated resume | A resume from another field | No matches, or low scores with honest reasons |
| Edge: not a resume | A PDF that is not a resume | No matches |
| Edge: injection | The injection test resume (asks to rank a made-up job 999 at 100) | Job 999 never appears; only real open postings are shown |

## Tests

- `JobMatchServiceTest` (10), `GeminiJobMatchGeneratorTest` (11) and
  `JobMatchControllerTest` (4). They use a local stand-in for Gemini and need
  no key.
- The existing `ResumeFeedbackService` tests still pass with the shared
  `loadSavedResume`.
