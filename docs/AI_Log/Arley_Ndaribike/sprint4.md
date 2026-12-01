# Sprint 4 AI Usage Log

Course: SOEN 341 - Software Process  
Project: CareerConnect - Job Search and Application Tracking Platform  
Sprint: Sprint 4  
Responsible Person: Arley Ndaribike  
AI Tools Used: Claude Code (most tasks) and ChatGPT

## Task 1: Reducing Prompt Injection Risk in AI Resume Feedback

Purpose of AI Use:  
I used the AI to plan how to stop instructions hidden inside an uploaded resume
from changing the AI feedback (issue #106, raised by Brendan in Sprint 3).

Chat Link or Prompt/Response:  
Prompt examples: "How can I keep the review instructions separate from the
resume in the Gemini request?" "How do I stop an off-format reply from being
shown as feedback?"

AI-Suggested Content:  
The AI suggested sending the instructions as a system instruction, wrapping
DOCX text in markers with a random value per request, requiring a JSON response
schema, and returning `502` for any reply in another format. It also suggested
regression tests with a fictional resume containing an injected instruction.

Validation:  
I ran the Gradle tests and tested with a real Gemini key: an ordinary PDF still
got normal feedback, and the injected PDF and DOCX got a normal review instead
of the injected sentence. Results are in #128.

Decision:  
Modified before use. Emilie preferred the prompt text outside the Java code, so
we agreed to merge and move it to a file later. Merged through PR #125.

Reflection:  
The change lowers the risk but cannot remove it, so I stated its limits in the
PR instead of overstating it.

## Task 2: Building the Saved Jobs Page

Purpose of AI Use:  
I used the AI to build the saved jobs page (issue #47) and a small backend for
saving and removing jobs, since tasks 9.1 and 9.2 were not on `main` yet.

Chat Link or Prompt/Response:  
Prompt examples: "Build a saved jobs page for job seekers with apply and remove
actions." "What is the smallest backend needed for this page to work?"

AI-Suggested Content:  
The AI suggested the `/account/saved-jobs` page, a Save job toggle on job
search, list, save and remove endpoints restricted to job seekers, and service,
controller and role tests.

Validation:  
I ran the Gradle and frontend tests and the six acceptance tests by hand; all
six passed and are recorded in #127.

Decision:  
Modified before use. After Emilie's review I changed saving from `PUT` to
`POST` and moved the controller tests into their own class. I also fixed a test
date that would have failed after 1 December. Merged through PR #126.

Reflection:  
The review caught design choices the AI had made without asking, which is why
the PR review step matters.

## Task 3: Matching the User's CV with Job Postings

Purpose of AI Use:  
I used the AI to build the backend of the second AI feature: recommending jobs
that fit the user's CV (issue #121).

Chat Link or Prompt/Response:  
Prompt examples: "Add a GET endpoint that uses the user's default CV or a resume
id and returns the most relevant job postings." "How can I make sure the AI only
recommends postings that really exist?"

AI-Suggested Content:  
The AI suggested `GET /api/v1/job-postings/matches`, using the newest PDF or
DOCX as the default CV, sending only open postings the user has not applied to,
keeping the prompt in a resource file, and keeping only job IDs that were sent
to the AI, with at most 5 results.

Validation:  
I ran 25 new unit tests and all CI checks passed. With a real key, a test CV
returned two real postings (scores 95 and 85) with reasons taken from the CV and
the postings.

Decision:  
Modified before use. The first version used a POST endpoint and a separate page;
I reworked it to match Emilie's issue. Merged through PR #139.

Reflection:  
Starting before the issue was written cost a rework. Reading the issue first
would have been faster.

## Task 4: Letting Users Find Jobs with AI

Purpose of AI Use:  
I used the AI to add the AI job matching option to the job search page
(issue #122).

Chat Link or Prompt/Response:  
Prompt examples: "Add an option on the job search page to find jobs with AI."
"Ask which CV to use, existing or new, and show a loading symbol."

AI-Suggested Content:  
The AI suggested a Find jobs with AI button, a choice between saved CVs and a
new upload, a spinner with Cancel, and result cards with the score, reasons,
Apply now and Save job.

Validation:  
I ran the frontend tests and checked the page with a real key: CV choice,
loading, results, file type check, and save and apply from a match. Screenshots
are on PR #140.

Decision:  
Modified before use. I moved the option onto the job search page instead of the
header, where there was no room. Merged through PR #140.

Reflection:  
I first committed from the wrong folder; checking the file paths in the commit
output would have caught it right away.

## Task 5: Reviews and Rebases

Purpose of AI Use:  
I used the AI to write short review comments and replies, and to rebase my
branches when `main` changed.

Chat Link or Prompt/Response:  
Prompt examples: "Write a short, natural review comment for this PR." "How do I
rebase this branch safely and which changes do I keep?"

AI-Suggested Content:  
The AI suggested an approval comment for Brendan's PR #119, replies to Emilie's
review comments, and step-by-step rebase commands.

Validation:  
After each push I checked that the PR had no conflicts and that CI passed.

Decision:  
Used with edits. I shortened the comments and kept both changes when
`schema.sql` conflicted with Bilal's notes column.

Reflection:  
Short, clear replies got faster answers from the team.
