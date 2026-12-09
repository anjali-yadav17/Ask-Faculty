# AskFaculty — second quality audit and implementation report

Audit date: 2026-12-01  
Workspace: `C:/Users/mdmeh/AndroidStudioProjects/AskFaculty2`

## Summary

This was an independent review of the current project, including the previous accepted changes. I re-read the app routes, screen implementations, repositories, ViewModels, Room definitions, Supabase models/client, manifest, Gradle configuration, notification migration, and setup guide. The current debug build succeeds.

This review did **not** connect to or modify a live Supabase project. Existing tables, column types, triggers, RLS policies, storage buckets, Auth configuration, and Edge Functions therefore remain unverified. No credentials were printed or changed.

## New issues found and fixed in this pass

| Severity | Finding | Root cause and fix | Verification |
|---|---|---|---|
| High | Chat back navigation returned to the faculty profile regardless of where the conversation was opened. A student opening chat from Chats or a notification could land on the wrong screen. | Added an explicit chat return destination. Chat launched from the student list and notifications now returns to the Chats tab; chat launched from a faculty profile returns to that profile. Faculty dashboard tab selection is held at the host and restored after opening a conversation. System Back and in-screen Back use the same destination. | Debug compile passed. No scripted navigation interaction was run. |
| Medium | Session restoration on Supabase refresh failure routed users to dashboards without starting doubt observation. The restored UI could therefore show no current doubts until another reload. | Session recovery now starts doubt observation for students and approved faculty, clears observation for pending faculty, and resets the faculty dashboard tab when restoring an approved session. | Debug compile passed; live-session behavior requires a configured backend/account. |
| Medium | A few theme elements bypassed the color scheme (selected doubt filter text and About/Change Password icons). | Replaced fixed foreground/icon colors with Material color-scheme roles. | IDE inspections and debug build passed. |
| Medium | Some doubt ViewModel and faculty-directory fallback catches could swallow coroutine cancellation. | Cancellation is now rethrown before handling ordinary network/query failures. | IDE inspections and debug build passed. |
| Low | The setup guide said CI/environment variables were already read by Gradle, but the build actually reads root `local.properties`. | Corrected the guide with the exact property names, public-key fallback, and CI setup requirement. | Reviewed against current `app/build.gradle.kts`. |
| Low | System Back could leave Ask Doubt while attachment upload/submission was still active. | Disabled the route-level BackHandler during submission, matching the screen's existing guarded back control. | Final `assembleDebug testDebugUnitTest` passed. The UI interaction was not manually exercised. |

## Current feature and screen inventory

### Authentication and routing

Routes in `MainActivity.kt` include splash, welcome, student login/registration, faculty login/registration, faculty pending approval, student/faculty password reset request, password recovery, student dashboard, faculty dashboard, faculty profile, chat conversations, doubt details, notifications, settings, notification settings, password change, About, Help/Support, department, academic details, and personal information.

The app checks profile role after student login and faculty login, and pending faculty are routed away from the approved faculty dashboard. Faculty signup validates form fields; with no session it explains the email-confirmation step, while an immediate session must resolve to a matching faculty profile and pending faculty application before Android signs out and reports success. If provisioning cannot be verified, it warns that the Auth account may exist and advises against submitting again. Faculty login depends on the `faculty-login` Supabase Edge Function. Account-row creation still depends on server-side Auth provisioning not present in the Android repository.

Password reset uses `com.example.askfaculty://login-callback`; recovery-link delivery and callback behavior still require verification in Supabase with a real test account.

### Student dashboard

Tabs: Home, Faculty, Chats, Doubts, Profile. The faculty directory filters approved faculty by name, department, or subject. A faculty profile offers Chat and Ask Doubt. Doubt submission sends the selected faculty ID, question, subject, and optional private attachment path. My Doubts opens details and supports reading a signed attachment URL.

### Faculty dashboard

Tabs: Home, Doubts, Chats, Profile. The doubt details flow displays student identity, status, response, and attachment, and updates response/status through the repository. Access to actual assigned records depends on Supabase policies and the configured `faculty_id`.

### Other screens and components inventoried

Auth: `WelcomeScreen`, `StudentLoginScreen`, `FacultyLoginScreen`, `StudentRegisterScreen`, `FacultyRegisterScreen`, `ForgotPasswordScreen`.

Student/common: `FacultyDirectoryScreen`, `FacultyProfileScreen`, `AskDoubtScreen`, `MyDoubtsScreen`, `StudentDoubtDetailsScreen`, `ChatScreen`, `ChatConversationScreen`, `NotificationsScreen`, `PersonalInformationScreen`, `DepartmentScreen`, `AcademicDetailsScreen`, `SettingsScreen`, `NotificationSettingsScreen`, `ChangePasswordScreen`, `HelpSupportScreen`, and `AboutScreen`.

Faculty: `FacultyDashboardScreen`, faculty doubt list/details and faculty profile/settings content.

Data: `AuthRepository`, `ChatRepository`, `NotificationRepository`, `FacultyDoubtRepository`; the three corresponding ViewModels and factories; Room `AskFacultyDatabase`/`FacultyDoubtDao`; Supabase client and serialized models for profiles, applications, faculty, doubts, conversations, messages, and notifications.

## Remaining findings and limits

### High — live authorization is unverified

**Affected:** Supabase Auth provisioning, profiles/faculty applications, `faculty_doubts`, conversations/messages, storage, notification table and policies.

**Root cause:** No safe read-only connection to the target Supabase project was available. Client-side checks do not replace RLS. The Android source cannot prove that the existing project creates correct profile/application rows or restricts access to the authenticated owner/assigned faculty.

**Reproduction/verification:** In a non-production project, use separate student, pending faculty, approved faculty, and unrelated faculty accounts. Attempt cross-account profile reads, doubt reads/updates, conversation/message reads, notification reads, and storage downloads.

**Proposed fix:** Inspect the actual schema and policies first, then compare with [SUPABASE_SETUP_GUIDE.md](SUPABASE_SETUP_GUIDE.md). Apply only reviewed, schema-matched policies and provisioning logic. The local migration adds the assignment and in-app notification support, but it was not executed.

**Test cases:** Student can read only their own doubts; assigned faculty can read/update only assigned doubt response/status; pending/unassigned faculty cannot; participants alone can access a conversation; storage access follows object ownership; notification owner alone can read/update/delete their notifications.

### High — faculty registration and approval depend on backend provisioning

**Affected:** `AuthRepository.signUpFaculty`, faculty login route, `profiles`, `faculty_applications`, `faculty-login` Edge Function.

**Root cause:** Android sends faculty metadata and verifies the resulting role/status, but does not create the profile/application rows itself. The Edge Function implementation is absent from the workspace. A schema trigger and unique employee-ID rule have not been verified.

**Reproduction:** Register a faculty test user with email confirmation both enabled and disabled; inspect the Auth user and application/profile rows; attempt login before and after approval.

**Proposed fix:** Confirm or create server-side provisioning and a unique normalized employee ID rule based on the real schema. Configure the Edge Function to validate employee ID/password and return Auth tokens without embedding service credentials in the app.

**Test cases:** Faculty signup creates exactly one faculty application with pending status; it never creates a student profile; duplicate email/employee ID is rejected; pending login cannot enter faculty features; approved login succeeds.

### Medium — Room is not an offline-first cache or retry queue

**Affected:** `AskFacultyDatabase`, `FacultyDoubtDao`, `FacultyDoubtRepository`, `FacultyDoubtViewModel`.

**Root cause:** Room tables/DAO and local flows exist, but current doubt create/read/update flows use Supabase. There is no durable queued-write/outbox, sync worker, conflict policy, or retry state. No destructive migration is needed because there is no current migration sequence.

**User impact/reproduction:** Disable connectivity and submit/load a doubt. Cloud operations fail and are not automatically retried after connectivity returns.

**Proposed fix:** If offline support is required, define the desired behavior, persist pending operations locally, add a non-destructive schema migration and WorkManager-backed synchronization, and reconcile server/local IDs and conflicts.

**Test cases:** Offline creation survives process death, retry is idempotent, failed uploads resume, server changes reconcile, and account switching does not expose another user's cached rows.

### Medium — remote push notifications are not implemented

**Affected:** Android notification feature and backend deployment.

**Root cause:** Current notifications are database-backed inbox rows and Realtime updates. There is no FCM SDK/token registration/server delivery implementation. The notification preference currently filters doubt-update rows in the inbox; it does not disable server-side generation.

**Proposed fix:** If push is required, add FCM device registration/revocation, notification channels/runtime permission handling, and a server-side sender using secrets stored only in Supabase/FCM server configuration. Keep inbox and push semantics distinct.

**Test cases:** A recipient receives a push while backgrounded; another user's token receives nothing; token revocation stops delivery; denied notification permission leaves the in-app inbox functional.

### Medium — profile/account coverage remains intentionally limited

**Affected:** Student and faculty profile screens/settings.

**Implemented in this pass:** Student and faculty can update the existing `profiles.full_name` field. Faculty can open Edit Personal Information from the faculty dashboard. Help and Support now includes a contact action driven by optional `SUPPORT_EMAIL` in root `local.properties`; an unset value is reported clearly instead of using an invented address. The FAQ screen scrolls on smaller displays.

**Still absent:** Profile photo editing, account deletion, editable faculty department/subjects, and student registration/course edits. These require a verified schema and update authorization; no fields or permissions were invented. Faculty now has Help and Support and personal-name editing, but does not get all student-only academic profile routes.

**Test cases:** Update each role’s display name and verify it is used on later screens and after relaunch; test a missing support destination and a configured email app; verify profile update policies reject changes to role/approval fields.

### Low — unused demo composables removed

**Affected:** Legacy `FacultyScreen`, `DoubtsScreen`, their hardcoded sample data, and the empty chat click callback in `MainActivity.kt`.

**Fix:** Reference search showed no route using these composables. Removed the dead demo block while retaining the shared live `DoubtItem` component used by the active dashboard. This prevents sample records/no-op controls from being mistaken for production features.

**Test cases:** Build and test active routes; static reference search confirms the removed composables and demo data have no remaining usages.

### Low — chat conversation list performs repeated queries

**Affected:** `ChatRepository.getUserConversations`.

**Root cause:** For each conversation, the repository separately loads the other profile and last message, with additional fallback queries. This creates N+1 network round-trips and can make large conversation lists slow.

**Proposed fix:** Add an authorized view/RPC or a compact backend query only after inspecting the live schema and RLS; alternatively batch profile/message loading within existing safe client constraints.

**Test cases:** Compare request count and load latency for 1, 20, and 100 conversations; verify names, last message ordering, and participant isolation.

### Remaining UX/integration checks

- Attachment opening relies on private-bucket signed URLs and a compatible Android viewer. The app checks upload format/size in code, but actual bucket limits and policies are not verified.
- Notification navigation now resolves doubt/chat IDs and reports unavailable records. Realtime delivery depends on publication membership and correct policies.
- The notification migration can only be validated against the live column types/constraints by a DBA. It is local and was not run.
- MainActivity still contains some deprecated icon API warnings. They do not prevent compilation.
- The connected Android emulator currently displays the faculty dashboard. No scripted student/faculty end-to-end interactions, picker exercise, or theme-switch visual comparison were run in this pass.

## Files changed during this second audit

This second-pass list remains in the preceding section. The final remaining implementation pass additionally changes:

- `app/src/main/java/com/example/askfaculty/data/validation/AskFacultyValidation.kt` — shared validation, signup gate/outcome, attachment metadata rules, notification filters/reducer, and chat return policy.
- `app/src/main/java/com/example/askfaculty/ui/screens/auth/FacultyRegisterScreen.kt` and `data/remote/AuthRepository.kt` — validation and verification of immediate-session faculty provisioning; confirmation-required result handling.
- `app/src/main/java/com/example/askfaculty/ui/screens/AskDoubtScreen.kt` and `data/repository/FacultyDoubtRepository.kt` — picker-time MIME/size checks, sampled image preview, and shared upload validation.
- `app/src/main/java/com/example/askfaculty/data/viewmodel/NotificationViewModel.kt` and `ui/screens/NotificationsScreen.kt` — reducer-based read/delete/clear state and action serialization.
- `app/src/main/java/com/example/askfaculty/ui/theme/Theme.kt` and doubt status screens — semantic dark/light status colors.
- `app/src/main/java/com/example/askfaculty/ui/screens/PersonalInformationScreen.kt`, `FacultyDashboardScreen.kt`, `HelpSupportScreen.kt`, `MainActivity.kt` — faculty name editing and configurable support contact.
- `app/build.gradle.kts` — optional `SUPPORT_EMAIL` BuildConfig field.
- `app/src/test/java/com/example/askfaculty/AskFacultyRulesTest.kt` — focused rule tests.
- `SUPABASE_SETUP_GUIDE.md` and this report — current setup and verification state.

The prior implementation pass also changed authentication, doubt assignment/upload, notifications, chat identity, theme colors, and the local notification migration. Those files were re-read during this audit; no live backend changes were performed.

## Verification performed

- `assembleDebug testDebugUnitTest` — **BUILD SUCCESSFUL** after the final Android code edit (47 actionable tasks, 9 executed); the debug APK packaged successfully.
- Unit tests — **7 passed, 0 failed, 0 skipped** across `AskFacultyRulesTest` (6 tests covering registration, faculty gating/session results, notification filtering/reducer, attachment validation, theme restoration, and chat return destinations) and the existing `ExampleUnitTest` (1 template test). Confirmed from Gradle XML results.
- `lintDebug` — **BUILD SUCCESSFUL**. SARIF reports advisory warnings for plugin/dependency versions, a redundant activity label, unused resources, KTX suggestions, and newer library versions; lint did not fail.
- IDE inspections of focused changed source files found no errors. Kotlin compilation emitted deprecated icon API warnings only.
- A connected Android emulator displayed the faculty dashboard. No scripted end-to-end taps, student workflow, picker exercise, or visual theme comparison was run.
- Supabase migration, RLS, Auth, Realtime, and Storage workflows were **not executed**. No live backend data or configuration was accessed or modified.

## Supabase schema and setup status

The code-derived table/column inventory and exact Android setup instructions are in [SUPABASE_SETUP_GUIDE.md](SUPABASE_SETUP_GUIDE.md). In brief, the client expects profiles, faculty applications, approved faculty, faculty doubts, conversations, messages, and the migration's app notifications. These remain **code assumptions**, not verified live schema. The only prepared migration in the workspace is `supabase/migrations/202612010001_assignment_notifications.sql`. No general application-table RLS SQL, storage policy SQL, Edge Function source, or FCM backend is present. Do not treat those as configured until they are adapted to and tested against the selected Supabase project.
