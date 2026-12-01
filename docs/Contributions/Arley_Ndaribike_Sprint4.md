# Sprint 4 Individual Contribution Log

**Name:** Arley Ndaribike  
**GitHub:** [Arley100](https://github.com/Arley100)  
**Course:** SOEN 341  
**Project:** [CareerConnect](https://github.com/Sprytte/CareerConnect)  
**Sprint:** 4

## Estimated time spent

The hours below are retrospective estimates of my active work, reconstructed from work sessions and repository activity. They are approximate rather than an exact timesheet.

| Activity | Estimated time | Related work |
| --- | ---: | --- |
| AI job matching backend (match the user's CV with job postings) | 9 hours | [Issue #121](https://github.com/Sprytte/CareerConnect/issues/121), [PR #139](https://github.com/Sprytte/CareerConnect/pull/139) |
| AI job matching frontend ("Find jobs with AI" on job search) | 6 hours | [Issue #122](https://github.com/Sprytte/CareerConnect/issues/122), [PR #140](https://github.com/Sprytte/CareerConnect/pull/140) |
| Saved jobs page, with save and remove endpoints | 6 hours | [Issue #47](https://github.com/Sprytte/CareerConnect/issues/47), [PR #126](https://github.com/Sprytte/CareerConnect/pull/126) |
| Reducing prompt injection risk in AI resume feedback | 5 hours | [Issue #106](https://github.com/Sprytte/CareerConnect/issues/106), [PR #125](https://github.com/Sprytte/CareerConnect/pull/125) |
| Testing, acceptance tests, rebases, reviews and review follow-ups | 4 hours | [Issue #127](https://github.com/Sprytte/CareerConnect/issues/127), [Issue #128](https://github.com/Sprytte/CareerConnect/issues/128), [Issue #141](https://github.com/Sprytte/CareerConnect/issues/141), PR #119 review |
| **Total** | **30 hours** | **Approximate total** |

## AI job matching (US-16, second AI feature)

For [US-16 "AI-Assisted Job Search" (#120)](https://github.com/Sprytte/CareerConnect/issues/120), I built the second required AI feature: the platform recommends open job postings that fit a job seeker's resume and explains why.

**Backend, [Issue #121](https://github.com/Sprytte/CareerConnect/issues/121) (task 16.1).** I added `GET /api/v1/job-postings/matches` in a new `JobMatchingManagement` package. It is for job seekers only, and takes an optional `resumeId`; without it, the user's default CV (their most recently uploaded PDF or DOCX) is used. The service sends Gemini the resume, the titles of jobs the user saved or applied to, and the valid postings only: not archived, deadline not passed, and not already applied to. It returns up to 5 postings, best first, each with a score out of 100 and one to three reasons. To keep the AI output tied to real data, the server keeps only job IDs it actually sent, drops repeats and entries without reasons, limits scores to 0-100, and rejects any reply that is not the expected JSON with a `502`. If no posting is open, the AI is not called at all. The prompt lives in `src/main/resources/prompts/job-matching.txt` and is sent as a system instruction, with the resume and postings in marked blocks treated as data. I also shared the saved-resume checks from AI resume feedback through `ResumeFeedbackService.loadSavedResume`, so both AI features read resumes the same way.

**Frontend, [Issue #122](https://github.com/Sprytte/CareerConnect/issues/122) (task 16.2).** On the job search page, job seekers get a **Find jobs with AI** option. They choose one of their saved CVs or upload a new one (saved to their Resumes through the existing upload), see a loading spinner with **Cancel**, and then the matched postings with the score, the reasons, **Apply now** and **Save job**. Wrong file types are refused before upload, and there are clear messages for no matches, no open jobs, AI not configured, timeouts and expired sessions. Recruiters do not see the option, and signed-out visitors get a sign-in link.

I documented the endpoint in `docs/API.md` and wrote the AI feature validation (purpose, inputs, prompt, expected output, validation, limitations, privacy, failure handling and test inputs) in `docs/Sprint4-Issue121-Handoff.md`.

**Evidence:** [Issue #120](https://github.com/Sprytte/CareerConnect/issues/120), [merged PR #139](https://github.com/Sprytte/CareerConnect/pull/139), [merged PR #140](https://github.com/Sprytte/CareerConnect/pull/140), [acceptance tests #141](https://github.com/Sprytte/CareerConnect/issues/141), handoff notes in `docs/Sprint4-Issue121-Handoff.md` and `docs/Sprint4-Issue122-Handoff.md`.

## Saved jobs page

For [Issue #47](https://github.com/Sprytte/CareerConnect/issues/47) (task 9.3), I built the `/account/saved-jobs` page, linked from the header for job seekers and from job search. It lists the user's saved jobs, most recently saved first, with **Apply now** for open postings, "Applications closed" for archived or expired ones, and **Remove**. Open postings on job search got a **Save job** toggle.

Tasks 9.1 and 9.2 (save and remove) were not on `main` yet, so I added a small backend in `SavedJobManagement` so the page would work end to end: list, save and remove endpoints under `/api/v1/account/saved-jobs`, restricted to job seekers, with archived postings refused and a `saved_jobs` table created on startup.

**Evidence:** [Issue #47](https://github.com/Sprytte/CareerConnect/issues/47), [merged PR #126](https://github.com/Sprytte/CareerConnect/pull/126), [acceptance tests #127](https://github.com/Sprytte/CareerConnect/issues/127), handoff notes in `docs/Sprint4-Issue47-Handoff.md`.

## Reducing prompt injection risk in AI resume feedback

For [Issue #106](https://github.com/Sprytte/CareerConnect/issues/106), which I opened in Sprint 3 after Brendan raised the risk in review, I changed how the resume feedback request is sent to Gemini. The instructions now go in Gemini's system instruction and only the resume goes in the user content. DOCX text is wrapped in markers with a new random value per request, and the reply must match a JSON response schema. A reply in any other format is no longer shown as feedback but returns a `502`, so text injected into a resume cannot replace the review.

**Evidence:** [Issue #106](https://github.com/Sprytte/CareerConnect/issues/106), [merged PR #125](https://github.com/Sprytte/CareerConnect/pull/125), [acceptance tests #128](https://github.com/Sprytte/CareerConnect/issues/128), handoff notes in `docs/Sprint4-Issue106-Handoff.md`.

## Testing

- Added `JobMatchServiceTest` (10), `GeminiJobMatchGeneratorTest` (11) and `JobMatchControllerTest` (4) for AI job matching. They cover the default CV, valid postings only, made-up or closed job IDs from the AI, score limits, off-format replies, injected instructions in a resume or posting, provider errors and role checks. The Gemini tests use a local stand-in server, so they run in CI without an API key.
- Added `tests/jobMatchesView.test.ts` (9 tests) for reading the matches reply, the saved CV list and the error messages on the frontend.
- Added prompt injection tests to `GeminiResumeFeedbackGeneratorTest` (from 9 to 15 tests): instructions kept out of PDF and DOCX requests, a new marker per request, and off-format replies rejected.
- Added `SavedJobServiceTest`, `SavedJobControllerTest`, `SavedJobRepositoryTest` and the integration test `SavedJobRoleTest` for saved jobs.
- Ran the Gradle test suite and the frontend tests on each branch before pushing.
- Ran the acceptance tests with a real Gemini key and fictional resumes, and posted the results with screenshots: all 6 passed for saved jobs ([#127](https://github.com/Sprytte/CareerConnect/issues/127)); prompt injection on PDF and DOCX resumes ([#128](https://github.com/Sprytte/CareerConnect/issues/128)); AI job matching ([#141](https://github.com/Sprytte/CareerConnect/issues/141)), where four tests passed (three by hand, plus the unit test run) and the other four are covered by the unit tests above but were not checked by hand.

## Review and collaboration

- Reviewed and approved Brendan's [PR #119](https://github.com/Sprytte/CareerConnect/pull/119).
- Answered Emilie's review comments on PR #126: changed saving a job from `PUT` to `POST`, moved the controller tests into their own class, explained why closed postings stay in the saved list, and left the abstract service split as a follow-up.
- Discussed Emilie's comment on PR #125 that the prompt text belongs outside the Java code; we agreed to merge and move it to a file later, and the new job matching feature already keeps its prompt in a resource file.
- Rebased PRs #125 and #126 onto `main`, and resolved a `schema.sql` conflict with Bilal's application `notes` column by keeping both changes.
- Added screenshots of the frontend to my PRs, as the team asked.

All four assigned Sprint 4 issues (#47, #106, #121 and #122) were completed and merged through PRs #126, #125, #139 and #140, which completes US-16 (#120).
