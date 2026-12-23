# Requirements: Invigi

Project board: https://github.com/rowidaabdallah/automated-exam-surveillance/projects

Invigi monitors an examination hall with AI: cameras stream to a detection service,
the backend turns detections into alerts, and a Proctor reviews those alerts in the
web interface.

## 1. Roles

- **Admin**: sets up the system. Creates user accounts and roles, classrooms,
  cameras and their stream URLs, and camera-to-classroom assignments; protects
  exam data and recordings and reads the activity log.
- **Proctor**: runs the examination. Picks a classroom, starts and ends the exam
  session, watches the live streams, reviews and classifies the alerts, and
  downloads the report after the exam.
- **AI Detection Service** (system role, not a person): the Python service that
  analyses the camera streams and posts detections to the backend with its own API
  key. It has no login and only one permission: submit detections.

## 2. User stories

IDs map one to one to the GitHub Issues: `US-01` is Issue #1, `US-21` is Issue #21.
The story text and the priority come from the Issue, and every Issue carries its
MoSCoW label.

- US-01 As an Admin, I want to log in to the system, so that I can securely access administrative features. [Must]
- US-02 As a Proctor, I want to log in to the system using my registered credentials, so that I can access examination monitoring features. [Must]
- US-03 As an Admin, I want to create, view, update, and deactivate user accounts, so that I can manage system users and their access. [Must]
- US-04 As an Admin, I want the system to assign permissions based on user roles, so that each user can access only the features they are authorized to use. [Must]
- US-05 As a system user, I want to log out of my account, so that I can securely end my session. [Should]
- US-06 As an Admin, I want to create, view, update, and delete classroom records, so that I can organize examination halls in the system. [Must]
- US-07 As an Admin, I want to register and configure cameras with their corresponding classroom stream URLs, so that the system can access the correct camera streams during examinations. [Must]
- US-08 As an Admin, I want to assign registered cameras to specific classrooms, so that Proctors can access the correct camera streams when monitoring an examination. [Must]
- US-09 As a Proctor, I want to view available examination classrooms, so that I can select the classroom I am responsible for monitoring. [Must]
- US-10 As a Proctor, I want to start and end an examination session for a selected classroom, so that the system can organize and record the monitoring process. [Must]
- US-11 As a Proctor, I want to view live video streams from the cameras assigned to my selected classroom, so that I can monitor the examination in real time. [Must]
- US-12 As a Proctor, I want the system to detect prohibited objects such as mobile phones in camera streams, so that I can review potential violations during the examination. [Must]
- US-13 As a Proctor, I want the system to analyze head and body movement patterns, so that I can review potentially suspicious behaviors during the examination. [Should]
- US-14 As a Proctor, I want to receive real-time alerts when the AI system detects potentially suspicious activities or prohibited objects, so that I can review them immediately. [Must]
- US-15 As a Proctor, I want to review and classify generated alerts, so that I can distinguish confirmed violations from false alarms and cases requiring further review. [Must]
- US-16 As a Proctor, I want the system to save short video clips around detected incidents, so that I can review visual evidence related to potential violations. [Should]
- US-17 As a Proctor, I want to view live examination statistics, so that I can monitor the number and types of detected alerts during the examination. [Could]
- US-18 As a Proctor, I want to generate and download a PDF report after an examination, so that I can document the examination results and review recorded incidents. [Should]
- US-19 As an Admin, I want examination data and video recordings to be protected, so that only authorized users can access sensitive examination information. [Must]
- US-20 As a Proctor, I want the system to notify me when a camera or AI service fails, so that I can identify monitoring problems during an examination. [Should]
- US-21 As an Admin, I want important system activities to be recorded, so that I can track administrative operations and review system activity when needed. [Should]

## 3. Acceptance criteria

Top 5 stories: the ones the Lab 10 demo runs end to end. The Proctor logs in
(US-01), starts an exam session (US-10), watches the streams (US-11), receives an
alert (US-14) and classifies it (US-15). The scenarios below are the ones in the
Issues; every other Issue has its scenarios in its own Issue description.

### US-01 Admin Login

```gherkin
Feature: Admin Login

  Scenario: Successful Admin login
    Given the Admin has a registered account
    When the Admin enters valid email and password
    And clicks the Login button
    Then the system should authenticate the Admin
    And redirect the Admin to the Admin Dashboard

  Scenario: Login with invalid credentials
    Given the Admin is on the Login page
    When the Admin enters an incorrect email or password
    And clicks the Login button
    Then the system should display an error message
    And deny access

  Scenario: Login with empty fields
    Given the Admin is on the Login page
    When the Admin leaves the email or password field empty
    And clicks the Login button
    Then the system should display validation messages
    And prevent the login process

  Scenario: Unauthenticated access
    Given the user is not authenticated
    When the user attempts to access an Admin page
    Then the system should redirect the user to the Login page
    And deny access to the requested page
```

### US-10 Manage Exam Sessions

```gherkin
Feature: Manage Exam Sessions

  Scenario: Start an examination session
    Given the Proctor is authenticated
    And a classroom has configured cameras
    And no active exam session exists for that classroom
    When the Proctor starts the examination
    Then the system should create a new exam session
    And set its status to Active
    And record the session start time

  Scenario: Prevent starting an exam without cameras
    Given the selected classroom has no configured cameras
    When the Proctor attempts to start an examination
    Then the system should prevent starting the session
    And display an appropriate message

  Scenario: Prevent duplicate active sessions
    Given an active exam session already exists for a classroom
    When the Proctor attempts to start another session for the same classroom
    Then the system should reject the request
    And display an active session message

  Scenario: End an active examination
    Given an examination session is active
    When the Proctor clicks the End Exam button
    And confirms the action
    Then the system should change the session status to Completed
    And record the session end time

  Scenario: Cancel ending an examination
    Given an examination session is active
    When the Proctor clicks End Exam
    And cancels the confirmation
    Then the system should keep the session active
```

### US-11 Live Camera Monitoring

```gherkin
Feature: Live Camera Monitoring

  Scenario: Display live camera streams
    Given an examination session is active
    And the classroom has available camera streams
    When the Proctor opens the Live Monitoring page
    Then the system should display the assigned camera streams

  Scenario: Display multiple camera streams
    Given multiple cameras are assigned to the selected classroom
    And their streams are available
    When the Proctor opens the Live Monitoring page
    Then the system should display the available camera feeds

  Scenario: Handle unavailable camera stream
    Given an examination session is active
    And a camera stream becomes unavailable
    When the system detects the stream failure
    Then the system should display a camera connection error
    And notify the Proctor

  Scenario: Stop monitoring after exam completion
    Given an examination session is completed
    When the Proctor returns to the monitoring page
    Then the system should stop the active monitoring process
```

### US-14 Generate Real-Time Alerts

```gherkin
Feature: Real-Time Alerts

  Scenario: Generate an alert after object detection
    Given an examination session is active
    When the AI system detects a prohibited object
    Then the system should create an alert
    And include the detection type
    And include the camera information
    And include the detection timestamp

  Scenario: Generate an alert after suspicious movement detection
    Given an examination session is active
    When the movement analysis service detects a configured suspicious pattern
    Then the system should generate an alert
    And associate it with the corresponding camera

  Scenario: Notify Proctor in real time
    Given a new alert has been generated
    And the Proctor is viewing the monitoring dashboard
    When the alert is received through WebSockets
    Then the system should display a notification
    And update the alerts list without refreshing the page

  Scenario: Display alert details
    Given an alert has been generated
    When the Proctor opens the alert
    Then the system should display its type
    And show its timestamp and associated camera
    And display its review status

  Scenario: Handle notification connection failure
    Given an alert has been generated
    When the WebSocket connection is unavailable
    Then the system should preserve the alert
    And make it available when the connection is restored
```

### US-15 Review and Classify Alerts

```gherkin
Feature: Review and Classify Alerts

  Scenario: Confirm a potential violation
    Given an alert exists with Pending status
    When the Proctor reviews the alert
    And marks it as Confirmed Violation
    Then the system should update its status
    And record the Proctor's decision
    And save the review timestamp

  Scenario: Reject a false alarm
    Given an alert exists with Pending status
    When the Proctor reviews the alert
    And marks it as False Alarm
    Then the system should update its status
    And record the Proctor's decision

  Scenario: Mark an alert for further review
    Given an alert exists with Pending status
    When the Proctor marks it as Needs Review
    Then the system should update its review status

  Scenario: Prevent unauthorized alert review
    Given a user does not have Proctor permissions
    When the user attempts to classify an alert
    Then the system should deny the operation

  Scenario: View reviewed alerts
    Given alerts have been reviewed
    When the Proctor opens the alerts list
    Then the system should display their updated statuses
```

## 4. Non-functional requirements

- NFR-01 (Performance) When the AI service posts a detection for an active session,
  the alert appears on an open Proctor dashboard in under 2 s, with 4 cameras
  streaming at 1080p and 25 fps for that classroom. [Must]
- NFR-02 (Performance) With 4 cameras at 1080p streaming to one active session, the
  AI service analyses at least 2 frames per second per camera, so an object visible
  for 1 s produces a detection. [Should]
- NFR-03 (Security) Passwords are stored as bcrypt hashes with cost 12 or higher,
  and camera stream credentials are encrypted at rest: no credential appears in
  plain text in the database, the code or the logs. [Must]
- NFR-04 (Security) A request for an exam recording or an incident clip is served
  only to ROLE_ADMIN or ROLE_PROCTOR and returns 403 for every other caller; every
  granted access is written to the activity log within 1 s. [Must]
- NFR-05 (Usability) A Proctor who has never used the system completes "start the
  exam, see an alert, classify it" in under 3 minutes without training, and
  classifying one pending alert takes at most 2 clicks. [Should]
- NFR-06 (Availability) The Proctor dashboard and alert delivery are available 99%
  of the time during exam windows (07:00 to 18:00 on exam days), measured monthly. [Should]
- NFR-07 (Reliability) A disconnected camera or an unavailable AI service is
  detected and shown to the Proctor within 10 s, and the incident records already
  stored are preserved. [Should]

## 5. MVP scope

Must stories in the MVP: US-01, US-02, US-03, US-04, US-06, US-07, US-08, US-09,
US-10, US-11, US-12, US-14, US-15, US-19.

Must NFRs in the MVP: NFR-01, NFR-03, NFR-04.

Reason: these stories are the smallest set that still gives a working product. An
Admin creates the accounts, classrooms and cameras; a Proctor picks a classroom,
starts the session, watches the live streams while the AI service flags phones and
suspicious behaviour, and reviews and classifies each alert; and exam data and
recordings are readable only by the two roles that need them. That is also the
Lab 10 demo path: US-01, then US-10, US-11, US-14 and US-15.

Outside the MVP, in the backlog: US-05, US-13, US-16, US-18, US-20 and US-21
(Should), and US-17 (Could).
