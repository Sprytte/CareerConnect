# CareerContact API

HTTP endpoints currently implemented by the CareerContact Spring Boot backend.

## Local configuration

```text
Backend:  http://localhost:8080
Frontend: http://localhost:3000
```

These values are configured in
`CareerContactAPI/src/main/resources/application.properties` and
`CareerContactAPI/src/main/resources/application.yml`.

## Authentication flow

Authentication uses Auth0 through Spring Security OAuth2/OIDC:

1. Open `GET /oauth2/authorization/okta` in a browser.
2. Complete authentication with Auth0.
3. Spring Security handles `GET /login/oauth2/code/okta`.
4. The backend processes `GET /api/v1/cc/security/redirect`.
5. The backend creates the local user if necessary. Accounts without a role are
   redirected to `/onboarding/role`; existing accounts continue to the frontend
   root or `/admin`.

Auth0 still owns the sign-in and sign-up screens. The frontend exposes a single
**Sign in** link; new users choose Auth0's sign-up option on the hosted page.
The role is chosen immediately after the identity is authenticated, so the same
onboarding flow works for email/password and social accounts.

The login flow is browser-based rather than a JSON API. The post-login response
sets these cookies:

| Cookie | Value |
| --- | --- |
| `id_token` | OIDC ID token |
| `isAuthenticated` | `true` |
| `accessPermission` | User role/authority information |
| `picture` | Profile picture URL |
| `userId` | Auth0 subject identifier |

## Authentication endpoints

### Start login

**Request**

```http
GET /oauth2/authorization/okta
```

**Purpose**

Starts the Auth0 login flow. Open this URL in a browser.

**Returns**

An HTTP redirect to Auth0. This endpoint does not return application JSON.

### OAuth callback

**Request**

```http
GET /login/oauth2/code/okta
```

**Purpose**

Receives the Auth0 callback and is processed internally by Spring Security.

**Returns**

The application continues to
`GET /api/v1/cc/security/redirect`. The frontend should not call this route
directly. It does not return application JSON.

### Complete login

**Request**

```http
GET /api/v1/cc/security/redirect
```

**Purpose**

Completes application-specific login processing and creates a local user if
the authenticated Auth0 user does not already exist.

**Returns**

An HTTP redirect to `http://localhost:3000/` or
`http://localhost:3000/admin`. The response also sets the authentication
cookies listed above. It does not return application JSON.

If there is no authenticated principal, the request redirects to
`/oauth2/authorization/okta`.

### Logout

**Request**

```http
POST /api/v1/careercontact/logout
```

For a browser session, include credentials:

```js
await fetch("http://localhost:8080/api/v1/careercontact/logout", {
  method: "POST",
  credentials: "include"
});
```

**Purpose**

Clears authentication cookies and initiates Auth0 logout.

**Body**

None.

**Returns**

`200 OK` with an empty response body. This endpoint does not return JSON.

### Get the current session user

**Request**

```http
GET /api/v1/cc/security/me
```

For a browser session, include credentials:

```js
const response = await fetch("http://localhost:8080/api/v1/cc/security/me", {
  credentials: "include"
});
```

**Purpose**

Returns the user associated with the currently authenticated server session.
The endpoint does not require a `userId` path parameter. After profile integration
(PR #64), name, contact email, and picture come from the persisted database
profile so old login claims do not overwrite saved changes.

**Body**

None.

**Returns**

`200 OK` with a `UserResponseModel` JSON object:

| Field | Type | Description |
| --- | --- | --- |
| `userId` | string | Auth0 user identifier. |
| `email` | string | User email address. |
| `name` | string | User display name. |
| `pictureUrl` | string | Profile picture URL. |
| `role` | string or null | `JOB_SEEKER`, `RECRUITER`, or null until onboarding is complete. |
| `permissions` | string[] | Permissions granted by the selected role; empty before a role is chosen. |

`401 Unauthorized` if there is no authenticated server session.

### Get a persisted user profile

**Request**

```http
GET /api/v1/users/{userId}
```

**Purpose**

Returns the profile stored in the local CareerContact database for `userId`.
The authenticated subject must match `userId`: no session returns 401 and a
different account returns 403. `/me` reads the same persisted profile values.

**Body**

None.

**Returns**

`200 OK` with a `UserResponseModel` JSON object:

| Field | Type | Description |
| --- | --- | --- |
| `userId` | string | Local user identifier, matching the Auth0 subject. |
| `name` | string | Saved display name. |
| `email` | string | Saved email address. |
| `pictureUrl` | string | Saved profile picture URL, if present. |
| `role` | string or null | `JOB_SEEKER`, `RECRUITER`, or null until onboarding is complete. |
| `permissions` | string[] | Permissions granted by the selected role; empty before a role is chosen. |

`404 Not Found` if no local user exists with the supplied `userId`.

### Choose the account role

```http
PUT /api/v1/users/{userId}/role
Content-Type: application/json

{"role":"JOB_SEEKER"}
```

**Purpose**

Sets the role for a newly created account. The authenticated subject must match
`userId`. A role can be selected only once; repeating the same role is
idempotent, while switching to the other role returns `409 Conflict`. The
frontend calls this from `/onboarding/role` immediately after the first
successful Auth0 sign-in.

**Body**

| Field | Type | Required | Description |
| --- | --- | --- | --- |
| `role` | string | Yes | `JOB_SEEKER` or `RECRUITER` (common spellings such as `job seeker` are also accepted). |

**Returns**

`200 OK` with the updated `UserResponseModel`, including `role` and
`permissions`.

Errors: `400` for an invalid role, `401` without a session, `403` for a
different account, `409` when the role has already been set to the other value,
and `404` if no local profile exists.

Current permissions returned with a role:

| Role | Permissions |
| --- | --- |
| `JOB_SEEKER` | `jobs:read`, `applications:manage`, `resumes:manage` |
| `RECRUITER` | `jobs:read`, `job-postings:manage`, `applicants:read` |

The role-specific server routes enforce the same values: recruiter-only job
posting management returns `403` for job seekers, while applications and resume
management return `403` for recruiters. Job search remains available to both.

### Update a persisted user profile

**Request**

```http
PUT /api/v1/users/{userId}
Content-Type: application/json
```

For a browser session, include credentials:

```js
const currentUser = await fetch("http://localhost:8080/api/v1/cc/security/me", {
  credentials: "include"
}).then(async response => {
  if (!response.ok) {
    throw new Error(`Failed to fetch current user: ${response.status}`);
  }
  return response.json();
});

const updatedUser = await fetch(
  `http://localhost:8080/api/v1/users/${encodeURIComponent(currentUser.userId)}`,
  {
    method: "PUT",
    headers: {
      "Content-Type": "application/json"
    },
    credentials: "include",
    body: JSON.stringify({
      name: "Updated Name",
      email: "updated@example.com"
    })
  }
).then(async response => {
  if (!response.ok) {
    throw new Error(`Failed to update user: ${response.status} ${await response.text()}`);
  }
  return response.json();
});
```

**Purpose**

Updates the locally persisted name and contact email for the authenticated
account. This does not change the provider-managed sign-in email. No session
returns 401 and a different account returns 403.

**Body**

A `UserUpdateRequestModel` JSON object:

| Field | Type | Required | Description |
| --- | --- | --- | --- |
| `name` | string | Yes | New display name. Must not be blank. |
| `email` | string | Yes | New email address. Must not be blank. |
| `password` | string | No | Rejected here. Use the separate password endpoint below. |

**Returns**

`200 OK` with the updated `UserResponseModel` JSON object described above.

`400 Bad Request` if name/email is invalid or a password field is supplied.
`409 Conflict` if the contact email is already in use.

`404 Not Found` if no local user exists with the supplied `userId`.

### Change the authenticated account password

```http
PUT /api/v1/users/{userId}/password
Content-Type: application/json

{"password":"a-new-password-meeting-the-provider-policy"}
```

Requires the matching signed-in OIDC subject. This endpoint supports primary
Auth0 database identities (`auth0|...`); external-provider identities return
409 and must use that provider's password settings. The server enforces a
15-character minimum, uses the existing Auth0 Management API credentials,
checks the upstream response, and returns 204 only after confirmation. The
current local session is invalidated on success. The password is never stored
in the local database or returned in the response.

Errors: 400 for length/provider-policy rejection, 401 without a session, 403
for a different account, 409 for external-provider accounts, and 502 for an
unavailable/misconfigured upstream service or invalid confirmation. Upstream
response bodies and credentials are not exposed. Live tenant permissions and
password policy still need to be checked with a disposable test account.

## User and account endpoints

### Get user information

**Request**

```http
GET /api/v1/cc/security/user-info/{userId}
```

**Purpose**

Retrieves the Auth0 profile associated with `userId`.

**Body**

None.

**Returns**

`200 OK` with a `UserInfoResponseModel` JSON object:

| Field | Type | Description |
| --- | --- | --- |
| `userId` | string | Auth0 user identifier. |
| `email` | string | User email address. |
| `name` | string | User display name. |
| `picture` | string | Profile picture URL. |
| `user_metadata` | object | Auth0 metadata as string key/value pairs. |

### Update user information

**Request**

```http
PATCH /api/v1/cc/security/user-info/{userId}
Content-Type: application/json
```

**Purpose**

The current implementation forwards only **name** to Auth0 for the specified
`userId`. It does not forward email or implement password changes.

Local Google sign-in testing on October 8 confirmed that Auth0 rejects name
updates with HTTP 400 and `operation_not_supported` under the current connection
sync policy. The local API maps that error into empty profile fields and still
returns 201. Successful name persistence remains unverified until this is fixed.

**Body**

A `UserRequestModel` JSON object:

| Field | Type | Description |
| --- | --- | --- |
| `userId` | string | User identifier. |
| `name` | string | Updated display name. |
| `email` | string | Accepted by the request model but ignored by the current update service. |
| `pictureUrl` | string | Accepted by the request model but ignored by the current update service. |

**Returns**

`201 Created` with the updated `UserInfoResponseModel` JSON object described
above. The current service can also return null or incomplete profile data
after an Auth0 failure while the controller still returns 201. Consumers must
not treat the status code alone as confirmation of a saved update. The account
interface now uses the persisted `/api/v1/users` routes and separate password
endpoint instead. Legacy user-info reads, writes, and account deletion require
matching ownership; employee administration requires the verified Admin claim.

### Delete a user account

**Request**

```http
DELETE /api/v1/cc/security/deleteAccount/users/{userId}
```

**Purpose**

Deletes the Auth0 user account associated with `userId`.

**Body**

None.

**Returns**

`200 OK` with an empty response body, or `500 Internal Server Error` if the
Auth0 deletion fails. This endpoint does not return JSON.

## Job posting endpoints

### Create a job posting

**Request**

```http
POST /api/v1/job-postings/
Content-Type: application/json
```

**Purpose**

Creates a job posting for the currently authenticated recruiter. The
authenticated user's Auth0 subject is used as the owner; it is not
provided in the request body.

**Body**

The body is of the form of JobPostingRequestModel:

```json
{
   String userId;
   String jobName;
   String company;
   String description;
   String location;
   String category;
   String salary;
   LocalDateTime deadline;
}
```

**Returns**

`201 Created` with a `JobPostingResponseModel` JSON object:

| Field | Type | Description |
| --- | --- | --- |
| `id` | integer | Created job posting ID. |
| `userId` | string | Auth0 subject of the applicant. |
| `jobName` | integer | Name of the job title. |
| `comapny` | string | Company recruiting for the job. |
| `description` | string | In-depth description of the job, expected applicant, work conditions, etc. |
| `location` | string | Address of the office or 'remote'. |
| `category` | string | Whether the position is full-time/part-time/contract/internship. |
| `salary` | string | Salary of the employee. Can be hourly or yearly or a range. |
| `dateCreated` | string | Creation timestamp in ISO-8601 format. |
| `deadline` | string | Specified deadline timestamp in ISO-8601 format. |

Possible errors:

| Status | Description |
| --- | --- |
| `400 Bad Request` | The user hasn't filled out all of the fields properly. |
| `401 Unauthorized` | No authenticated browser session was supplied. |

### Apply to a job posting

**Request**

```http
POST /api/v1/job-postings/{jobId}/apply
Content-Type: application/json
```

For a browser session, include credentials:

```js
const response = await fetch(
  "http://localhost:8080/api/v1/job-postings/1/apply",
  {
    method: "POST",
    credentials: "include",
    headers: {
      "Content-Type": "application/json",
      "Accept": "application/json"
    },
    body: JSON.stringify({})
  }
);
```

**Purpose**

Creates a job application for the currently authenticated user. The
authenticated user's Auth0 subject is used as the applicant; it is not
provided in the request body.

**Body**

The body is optional. To apply with a specific resume, provide its ID:

```json
{
  "resumeId": 1
}
```

If `resumeId` is omitted, the user's most recently uploaded resume is used.
The user must have at least one resume, and a user can only apply with a
resume that belongs to them.

**Returns**

`201 Created` with a `JobApplicationResponseModel` JSON object:

| Field | Type | Description |
| --- | --- | --- |
| `id` | integer | Created application ID. |
| `jobPostingId` | integer | ID of the job posting. |
| `userId` | string | Auth0 subject of the applicant. |
| `resumeId` | integer | Resume submitted with the application. |
| `status` | string | Initial application status, `Applied` (older records may contain `SUBMITTED`). |
| `appliedAt` | string | Application timestamp in ISO-8601 format. |

Possible errors:

| Status | Description |
| --- | --- |
| `400 Bad Request` | The user has no resume and no resume can be selected. |
| `400 Bad Request` | The deadline for the job posting has passed. |
| `401 Unauthorized` | No authenticated browser session was supplied. |
| `403 Forbidden` | The selected resume belongs to another user. |
| `404 Not Found` | The job posting or selected resume does not exist. |
| `409 Conflict` | The user has already applied to the job posting. |

## Job-seeker application list

```http
GET /api/v1/account/applications
```

Requires an authenticated OIDC session. The server derives the account from
that session and returns all of its applications ordered by applied time and
ID descending. There is no caller-selected user ID. A second account's records
are excluded at the repository query. No session returns 401. The response is
not cached (`Cache-Control: no-store`). An empty account returns `[]`.

Each object has integer `id`, string `jobTitle`, string `company`, nullable
string `status`, and nullable date-only `appliedOn` (`YYYY-MM-DD`). For editing
and withdrawal (issue #54) it also has integer `resumeId` (the resume currently
attached), nullable `deadline` (the posting deadline as a local ISO date-time)
and boolean `modifiable`, which is `true` only while the posting still exists
and its deadline has not passed. The edit and withdraw endpoints below apply
the same rule again on every request. Posting details
are fetched in one batch. A deleted posting retains its application record with
neutral missing-posting labels. Legacy `SUBMITTED`, `Offer`, and `Reject` map to
`Applied`, `Offered`, and `Rejected`. Unknown statuses stay unknown and display
neutrally in the interface. Status writes remain a separate recruiter workflow.

### Edit an application

```http
PUT /api/v1/account/applications/{applicationId}
Content-Type: application/json
```

The authenticated applicant can change the resume attached to the application
before the job posting deadline:

```json
{
  "resumeId": 2
}
```

The resume must belong to the authenticated user. The endpoint returns the
updated application summary. It returns `401 Unauthorized` without a session,
`403 Forbidden` for another user's application or resume, `404 Not Found` when
the application, posting, or resume does not exist, and `400 Bad Request` when
the resume is missing or the posting deadline has passed.

### Withdraw an application

```http
DELETE /api/v1/account/applications/{applicationId}
```

Only the applicant can withdraw the application, and withdrawal is allowed
before the job posting deadline. The endpoint returns `204 No Content`.

## Saved jobs endpoints

All saved-jobs endpoints require an authenticated OIDC session of a job seeker
account and derive the account from it; there is no caller-selected user ID.
No session returns `401 Unauthorized`; a recruiter account, or an account that
has not chosen a role, returns `403 Forbidden`.

### List saved jobs

```http
GET /api/v1/account/saved-jobs
```

Returns `200 OK` with the signed-in user's saved jobs, most recently saved
first, and `Cache-Control: no-store`. An account with nothing saved returns
`[]`. Each object has integer `jobId`, `savedAt` (local ISO date-time) and
`job`, a `JobPostingResponseModel` as returned by the job posting endpoints.
`job` is `null` when the posting was deleted after it was saved, so the entry
can still be shown and removed. A posting archived after it was saved stays in
the list with `job.archived` set to `true`. Boolean `open` is `true` while the
posting still accepts applications: it exists, is not archived and its
deadline has not passed (the same rule as applying).

### Save a job

```http
POST /api/v1/account/saved-jobs/{jobId}
```

No body. Returns `200 OK` with the saved-job object described above. Saving a
job that is already saved keeps the original entry and also returns 200.
Returns `404 Not Found` when the job posting does not exist and
`400 Bad Request` when it is archived.

### Remove a saved job

```http
DELETE /api/v1/account/saved-jobs/{jobId}
```

Returns `204 No Content`, including when the job was not in the saved list, so
nothing was deleted.

## Application endpoints

### Update an applicant's status

**Request**

```http
PUT /api/v1/account/job-postings/{jobId}/applications
Content-Type: application/json
```

The authenticated user must own the job posting. Identify the application in
the request body and provide one of the allowed statuses:

```json
{
  "applicationId": 1,
  "status": "Interview",
  "interviewTimeSlot": null
}
```

`Offer` and `Reject` are also valid statuses. The endpoint returns the updated
application. It returns `401 Unauthorized` without an authenticated user,
`403 Forbidden` when the user does not own the job posting, `404 Not Found`
when the job posting or application does not exist, and `400 Bad Request` for
a missing or invalid status/application ID.

When updating to `Interview`, `interviewTimeSlot` is a required field and
should contain a datetime string of when the recruiter wishes to hold the
interview.


## Resume endpoints

All resume endpoints require an authenticated browser session. Include
`credentials: "include"` when calling them from the frontend. The server
derives the owner from the authenticated user's OIDC subject; clients do not
send a `userId` path parameter. Resume download, update, and delete requests
also verify that the requested resume belongs to the authenticated user.

### Upload a resume

**Request**

```http
POST /api/v1/resumes
Content-Type: multipart/form-data
```

The multipart request must contain a `file` part. PDF and DOCX files up to
5 MB are supported.

**Returns**

`201 Created` with a `ResumeResponseModel` JSON object, or `401 Unauthorized`
without an authenticated session.

### List the current user's resumes

**Request**

```http
GET /api/v1/resumes
```

**Returns**

`200 OK` with an array of `ResumeResponseModel` objects, or `401 Unauthorized`
without an authenticated session. The list is scoped to the current user.

### Update a resume filename

**Request**

```http
PUT /api/v1/resumes/{resumeId}
Content-Type: text/plain
```

The request body is the new filename, including its extension. The file
contents are not changed.

**Returns**

`200 OK` with the updated `ResumeResponseModel`, `400 Bad Request` for a blank
filename, `401 Unauthorized` without an authenticated session, `403 Forbidden`
when the resume belongs to another user, or `404 Not Found` when the resume
does not exist.

### Download a resume

**Request**

```http
GET /api/v1/resumes/{resumeId}/download
```

**Returns**

`200 OK` with the resume file, `401 Unauthorized` without an authenticated
session, `403 Forbidden` when the resume belongs to another user, or
`404 Not Found` when the resume or stored file does not exist.

### Delete a resume

**Request**

```http
DELETE /api/v1/resumes/{resumeId}
```

**Returns**

`204 No Content` when the resume is deleted, `401 Unauthorized` without an
authenticated session, `403 Forbidden` when the resume belongs to another
user, or `404 Not Found` when the resume does not exist.

## AI resume feedback endpoints

### Request feedback on a resume file

**Request**

```http
POST /api/v1/resumes/feedback
Content-Type: multipart/form-data
```

The multipart request must contain a `file` part with a PDF or DOCX resume up
to 5 MB. Like the other `/api/v1/resumes/**` routes it requires an
authenticated browser session (`credentials: "include"`).

**Purpose**

Sends the resume to the configured Generative AI service (Google Gemini) and
returns structured feedback. A PDF is sent to the model as a document; for a
DOCX file the text is extracted on the server and sent as plain text. The file
is processed in memory: it is not stored and is not added to the user's saved
resumes. The call can take up to a minute.

**Prompt handling**

The resume is treated as untrusted input. The review instructions are sent in
the request's system instruction and the user content holds only the resume;
DOCX text is wrapped in markers that change on every request. The model must
reply with a JSON object matching `summary`, `strengths` and `improvements`.
A reply in any other format, for example one that follows instructions hidden
in the resume, is not returned as feedback: the endpoint answers
`502 Bad Gateway` instead.

**Configuration**

| Environment variable | Required | Description |
| --- | --- | --- |
| `GEMINI_API_KEY` | Yes | Gemini API key. Never commit it. Without it the endpoint returns 503. |
| `GEMINI_MODEL` | No | Model ID. Defaults to `gemini-3.8-flash`. |

**Returns**

`200 OK` with a `ResumeFeedbackResponseModel` JSON object and
`Cache-Control: no-store`:

| Field | Type | Description |
| --- | --- | --- |
| `fileName` | string | Name of the reviewed file. |
| `summary` | string | Two or three sentences on the overall impression. |
| `strengths` | string[] | What the resume already does well. May be empty. |
| `improvements` | string[] | Specific suggested changes. May be empty. |

Possible errors:

| Status | Description |
| --- | --- |
| `400 Bad Request` | Missing, empty, oversized, unsupported or invalid file. |
| `401 Unauthorized` | No authenticated browser session was supplied. |
| `422 Unprocessable Entity` | The DOCX file contains no readable text. |
| `429 Too Many Requests` | The AI service is rate limiting requests. |
| `502 Bad Gateway` | The AI service failed or returned no usable feedback. |
| `503 Service Unavailable` | The API key is missing or was rejected. |
| `504 Gateway Timeout` | The AI service did not answer in time. |

### Request feedback on a saved resume

**Request**

```http
POST /api/v1/resumes/{resumeId}/feedback
```

The account-scoped form
`POST /api/v1/account/resumes/{resumeId}/feedback` is also supported. Both
routes require an authenticated job seeker session and return the same
response shape as the file-upload route above.

**Purpose**

Reads the resume stored for the authenticated user, sends it to the configured
Generative AI service and returns structured feedback. The client sends no file
and no `userId`; the server resolves both the owner and the stored file from the
session and `resumeId`. This endpoint does not create, change or delete the
resume.

**Returns**

`200 OK` with a `ResumeFeedbackResponseModel` JSON object and
`Cache-Control: no-store`.

Possible errors:

| Status | Description |
| --- | --- |
| `400 Bad Request` | The resume ID is missing/invalid, or the stored file is empty, oversized, unsupported or invalid. |
| `401 Unauthorized` | No authenticated browser session was supplied. |
| `403 Forbidden` | The resume belongs to another user, or the account is not a job seeker. |
| `404 Not Found` | The resume row or its stored file does not exist. |
| `422 Unprocessable Entity` | The stored DOCX file contains no readable text. |
| `429 Too Many Requests` | The AI service is rate limiting requests. |
| `502 Bad Gateway` | The AI service failed or returned no usable feedback. |
| `503 Service Unavailable` | The API key is missing or was rejected. |
| `504 Gateway Timeout` | The AI service did not answer in time. |


## Notification endpoints

### Get user notifications

**Request**

```http
GET /api/v1/notifications
```

**Purpose**

Retrieves the unread notifications associated with `userId`.

**Body**

None

**Returns**

`200 OK` with a List of `UserInfoResponseModel` JSON objects:

| Field | Type | Description |
| --- | --- | --- |
| `id` | integer | id of the notification |
| `userId` | string | Auth0 user identifier. |
| `jobName` | string | Name of the associated job. |
| `jobPostingId` | integer | Id of the associated job. |
| `notificationType` | string | Type of notification being sent (used for the display message). |
| `date_sent` | timestamp | Time the notification was created. |
|  `read` | boolean | Whether or not the notification has been read |

### Marking notifications as read

**Request**

```http
PUT /api/v1/notifications
```

**Purpose**

Updates all current unread notifications of the user to mark them as `read`.

**Body**

None

**Returns**

`201 CREATED`

## AI job matching endpoint

### Get job postings matched to the user's CV

GET /api/v1/job-postings/matches
GET /api/v1/job-postings/matches?resumeId={resumeId}
```

Requires an authenticated job seeker session. `resumeId` is optional: without
it the user's default CV is used, which is their most recently uploaded PDF or
DOCX resume.

**Purpose**

Task 16.1: finds the open job postings that best fit the user's CV. The server
loads the resume with the same checks as saved-resume feedback, collects the
open postings (not archived, deadline in the future, not already applied to;
newest 40), and sends both to the configured Generative AI service together
with the titles of jobs the user saved or applied to. If no posting is open,
nothing is sent and the list is empty. Nothing is stored.

**Prompt handling**

The instructions are in `src/main/resources/prompts/job-matching.txt` and are
sent as the system instruction. The resume, job titles and postings go in the
user message, each between markers with a new random suffix per request, and
are treated as data. The reply must be one JSON object of the form
`{"matches": [{"jobId", "score", "reasons"}]}`. The server keeps only postings
that were sent, drops repeats and entries without reasons, limits scores to
0-100 and returns at most 5 matches, best first. Any other reply is a `502`.

**Returns**

`200 OK` with `Cache-Control: no-store`:

```json
{
  "resumeFileName": "resume.pdf",
  "jobsConsidered": 12,
  "matches": [
    {
      "job": { "id": 10, "jobName": "Frontend Developer", "company": "Maple Labs", "...": "..." },
      "score": 80,
      "reasons": ["Your resume shows React projects, and this posting asks for React interfaces."]
    }
  ]
}
```

`job` has the same fields as a job posting response. `matches` can be empty.

Possible errors:

| Status | Description |
| --- | --- |
| `400 Bad Request` | `resumeId` is invalid, or the stored file is empty, oversized, unsupported or invalid. |
| `401 Unauthorized` | No authenticated browser session was supplied. |
| `403 Forbidden` | The resume belongs to another user, or the account is not a job seeker. |
| `404 Not Found` | The resume or its stored file does not exist, or no `resumeId` was given and the user has no PDF or DOCX resume. |
| `422 Unprocessable Entity` | The stored DOCX file contains no readable text. |
| `429 Too Many Requests` | The AI service is rate limiting requests. |
| `502 Bad Gateway` | The AI service failed or returned matches in an unexpected format. |
| `503 Service Unavailable` | The API key is missing or was rejected. |
| `504 Gateway Timeout` | The AI service did not answer in time. |

## Current security behavior

The routes and authentication infrastructure are configured in:

```text
CareerContactAPI/src/main/java/com/example/careercontactapi/security/SecurityConfig.java
CareerContactAPI/src/main/java/com/example/careercontactapi/security/SecurityController.java
CareerContactAPI/src/main/java/com/example/careercontactapi/security/service/Auth0LoginService.java
```

`SecurityConfig` uses `.anyRequest().permitAll()` for routes without a more
specific rule. The `GET /api/v1/cc/security/me` endpoint and all
`/api/v1/resumes/**` endpoints explicitly require an authenticated session.
Resume controller and service checks scope list/upload operations to the
authenticated subject and ensure users can only download or delete their own
resumes. Other custom API endpoints may still be reachable without an
authenticated session unless another configuration or deployment layer
restricts them. The job-application and job-seeker application-list endpoints
also enforce authentication and derive the applicant account from the current
session rather than accepting a caller-supplied user ID.

Public job-posting reads are intentional. JWT validation alone does not require
authentication on every route, so each endpoint's authorization rules should be
read independently rather than treating successful JWT configuration as proof
that all routes are protected.

If Spring Security rejects a request as unauthenticated, its configured JSON
error response has this field:

| Field | Type | Description |
| --- | --- | --- |
| `message` | string | Authentication error message. |

The endpoint behavior documented here is based on the current source code.
