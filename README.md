# CareerConnect — Job Search and Application Tracking Platform

SOEN 341 · Concordia University · Fall 2026

## Team

- **Section:** FK
- **Team Name:** [Z-coders]
- **Repository:** https://github.com/Sprytte/CareerConnect

| Name | GitHub Username | Initial Responsibilities |
| --- | --- | --- |
| Brendan Kelly | BrendanKelly84213 | [Auth0 management, 1.1, 1.2, 1.3, 3.1, 7.1, 11.2, 14.1, Create account with a role, 10.1] |
| Elyes Jallouli | ElyesJallouli | [4.1, 4.3, 7.2, 5.2, 5.4, 11.4, 13.1, 15.1, 9.2, 9.1] |
| Arley Ndaribike | Arley100 | [Frontend project creation, initial UI, 1.4, 2.1, 3.2, 8.2, 11.3, 14.2, 10.2, 16.1, 16.2, 9.3] |
| Bilal Qadir | bilalqadir2010 | [4.1, 4.2,  8.1, 6.2, 6.1, 5.3, 11.1, 5.5, 13.2, 15.2] |
| Emilie Parent | Sprytte | [Project creation, Backend project creation, Issues creation, 1.1, Code reviews, Backlog management, 4.4, 5.1, allow users to view/download their resumes, 12.1, 12.2, 12.3, GitHub Workflows] |

Responsibilities will be updated as tasks are assigned during each sprint.

## Project Overview

CareerConnect is a web-based job search and application tracking platform designed to help job seekers organize and manage their job search activities in one place.

The platform will allow job seekers to create profiles, upload and manage resumes, search for job opportunities, submit applications, save jobs, and track the status of their applications.

Recruiters will be able to create and manage job postings and interact with applicants through the platform.

The goal of CareerConnect is to centralize the job-search process and make it easier for users to manage their career development activities.

The project board, with the backlog and a view by sprints, can be viewed here: https://github.com/users/Sprytte/projects/1/views/6

## Problem

Job seekers often use several different websites, documents, and tools to search for jobs and track their applications. This can make it difficult to remember where they applied, the current status of each application, and important deadlines.

CareerConnect aims to solve this problem by providing a single platform where users can search for opportunities and keep track of their applications.

## Proposed Solution

CareerConnect will provide a centralized web application where job seekers can:

- Create and manage an account
- Maintain a user profile
- Upload and manage resumes
- Search and filter job opportunities
- Submit job applications
- Track application status
- View application history
- Save favourite jobs
- Receive notifications and reminders

Recruiters will be able to create and manage job postings.

The application will also include at least one Generative AI feature as required by the project specification.

## Sprint 1 Plan

During Sprint 1, the team will focus on establishing the development environment and organizing the project.

The main Sprint 1 activities include:

- Setting up and organizing the GitHub repository
- Creating the GitHub Project board
- Creating user stories and associated tasks
- Assigning issues to team members
- Defining the team workflow and branching strategy
- Defining the pull request and code review process
- Creating the Definition of Ready
- Creating the Definition of Done
- Maintaining meeting minutes
- Maintaining individual AI usage logs
- Implementing and demonstrating at least two basic features

## Proposed Technologies

Our technology choices are currently being discussed and may change as development progresses.

| Component | Technology |
| --- | --- |
| Frontend | [ ReactJS + TypeScript + Vite ] |
| Backend | [ Java SpringBoot ] |
| Database | [ SQLite ] |
| Authentication | [ Auth0 ] |
| Version Control | Git |
| Repository Hosting | GitHub |
| Task Tracking | GitHub Issues / GitHub Projects |
| Documentation | README and repository documentation |

The application will initially be developed and run locally for testing and demonstration.

## Proposed Features

The planned CareerConnect features/user stories are:

- US-1: User registration
- US-2: User login and authentication
- US-3: User profile management
- US-4: Resume upload and management
- US-5: Job posting management
- US-6: Job search and filtering
- US-7: Job application submission
- US-8: Application status tracking
- US-9: Saved jobs and favourites
- US-10: Generative AI resume feedback
- US-11: View and manage created job applications
- US-12: Notifications for job application deadlines
- US-13: Notifications on application status updates
- US-14: Edit or withdraw application
- US-15: Add notes when applying or saving to a job application
- US-16: AI-Assisted Job Search

### As of Sprint 3, US-12 and US-13 have been modified.
US-12: Notifications and reminders.
- Subtasks of the original US-12 and US-13 have been combined here

US-13: Application dashboard

## Sprint 1 Basic Features

For Sprint 1, the team will implement and demonstrate at least two basic features. All other user stories and their associated tasks have been created. 

### Feature 1 — User Registration and Login

Users will be able to create an account and log in to CareerConnect.

**Example User Story:**

> As a job seeker, I want to create an account so that I can access CareerConnect's features.

### Feature 2 — Resume Upload

The second Sprint 1 feature will be selected and implemented by the team.

## User Stories

User stories will be maintained as GitHub Issues.

Sprint 1 requires a minimum of 15 user stories with associated tasks, priorities, labels, assignments, and responsibilities.

- **GitHub Issues:** https://github.com/Sprytte/CareerConnect/issues

AI-generated user stories have been properly reviewed and updated to match the project requirements.

## Team Workflow

Each team member will work on assigned GitHub Issues using separate branches.

A typical workflow will be:

1. Update the local `main` branch.
2. Create a feature branch.
3. Implement the assigned task.
4. Commit the changes.
5. Push the feature branch to GitHub.
6. Create a pull request.
7. Have another team member review the pull request.
8. Merge approved changes into `main`.

## Branching Strategy

The `main` branch will contain the stable version of the project.

Feature development will be completed using separate branches and named after their associated issue such as:

- `feature/user-registration`
- `feature/login`
- `feature/user-profile`
- `feature/resume-upload`

## Definition of Ready

A user story or task is considered ready when:

- A team member has been assigned
- The branch is up to date with main
- Acceptance criteria have been met
- A pull request has been created and approved

## Definition of Done

A task is considered complete when:

- The implementation is complete
- The feature has been tested
- The acceptance criteria are satisfied
- The code has been reviewed
- The pull request has been approved
- The changes have been merged into `main`
- Relevant documentation has been updated

## Definition of Priorities

The following priorities have been defined:

- P0: Crucial functionality, needs to be prioritized first
- P1: Must be done within the sprint
- P2: Not necessary, can be pushed later

## AI Usage

The team will maintain an `AI_Log` directory in the repository.

Each team member will have their own subdirectory containing a Sprint_[NB] PDF documenting their use of Generative AI.

AI-assisted activities will be reviewed and validated before being used in the project.

## Meeting Minutes

Meeting minutes will document:

- Meeting date
- Attendance
- Topics discussed
- Decisions made
- Tasks assigned
- Action items

Meeting minutes will be stored in the project repository.

## CI/CD & Github Workflows

On each PR and subsequent commit to main, two workflows are executed:
- [gradle.yml](https://github.com/Sprytte/CareerConnect/blob/main/.github/workflows/gradle.yml): To ensure that our project is functional, unit tests have been implemented in both the frontend and backend. This Workflow builds npm and runs the test, and then builds the Gradle project and runs the test.
- [codeql.yml](https://github.com/Sprytte/CareerConnect/blob/main/.github/workflows/codeql.yml): To ensure our code has good quality and security, this check will scan all the code in the repository and check both Java and Typescript to make sure it adheres to their standards. A report is then created and all issues are reported [here](https://github.com/Sprytte/CareerConnect/security/code-scanning)

## Current Status

The project is officially completed.

The team has implemented all functionalities initially declared and more. Tests have been created, documentation has been kept up-to-date, and only a few security concerns remain.
