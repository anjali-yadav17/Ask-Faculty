# AskFaculty Supabase setup guide

## Scope and verification status

This guide is based on the Android client's actual table/column references and Kotlin serialization models. This workspace has no safe read-only connection to the linked Supabase project, so the live schema, existing triggers, RLS policies, storage buckets, and Auth settings have **not** been verified. No live backend commands were run. Do not apply the migration until its preflight checks pass and you have reviewed existing triggers/policies and backed up the database.

The additive migration is [202612010001_assignment_notifications.sql](supabase/migrations/202612010001_assignment_notifications.sql). It adds a doubt assignment column, in-app notification storage, owner policies, notification triggers, and Realtime publication membership. It deliberately aborts if client-required columns are absent. It does not create Auth/profile/faculty tables and does not change existing records except setting no old assignments; old rows remain unassigned.

## Code-required schema inventory

The Android client currently queries/serializes:

- `profiles`: `id` UUID (Auth user ID), `full_name`, `email`, `role`, `approval_status`, `registration_number`, `department`, `course`.
- `faculty_applications`: `user_id` UUID, `employee_id`, `department`, `subjects`, `approval_status`. The app fetches one row by user_id.
- `approved_faculty`: read as a view/table with faculty user id (the client accepts `user_id` or `id`), `full_name`, `department`, `subjects`, `email`. Fallback reads approved faculty from profiles.
- `faculty_doubts`: `id` bigint, `student_id` UUID, `student_name`, `faculty_id` UUID (required by new Android submission), `subject`, `question`, `status`, `response`, `attachment_url`, `created_at`.
- `conversations`: `id` bigint, `student_id` UUID, `faculty_id` UUID, `created_at`, `last_message_at`.
- `messages`: `id` bigint, `conversation_id` bigint, `sender_id` UUID, `content`, `created_at`, `read_at`.
- New `app_notifications`: created by the migration with `id`, `user_id`, `event_type`, `title`, `body`, optional related IDs, `created_at`, `read_at`.

These names and types are derived from client code, not from live database inspection. Compare each to the project before migrating. `faculty-login` is an Edge Function called by the app; its source/configuration is not in this repository and its deployment cannot be verified here.

## 1. Open and inspect the project

1. Open Supabase Dashboard and select the exact AskFaculty project (verify project URL/ref against your deployment record).
2. In **Database → Tables**, inspect the tables/views listed above. Use the SQL Editor read-only query below to inventory columns and types:
   ```sql
   select table_schema, table_name, column_name, data_type, is_nullable, column_default
   from information_schema.columns
   where table_schema in ('public','storage')
   order by table_schema, table_name, ordinal_position;
   ```
   Expected result: inventory of the live schema. Compare against the code-required schema inventory before using the migration.
3. Inspect foreign keys and indexes:
   ```sql
   select tc.table_name, kcu.column_name, ccu.table_name as foreign_table, ccu.column_name as foreign_column
   from information_schema.table_constraints tc
   join information_schema.key_column_usage kcu on tc.constraint_name=kcu.constraint_name and tc.constraint_schema=kcu.constraint_schema
   join information_schema.constraint_column_usage ccu on ccu.constraint_name=tc.constraint_name and ccu.constraint_schema=tc.constraint_schema
   where tc.constraint_type='FOREIGN KEY' and tc.table_schema='public'
   order by tc.table_name, kcu.column_name;
   ```
4. Inspect RLS policies and triggers before applying anything:
   ```sql
   select schemaname, tablename, policyname, cmd, roles, qual, with_check from pg_policies where schemaname='public' order by tablename, policyname;
   select event_object_table, trigger_name, action_timing, event_manipulation, action_statement
   from information_schema.triggers where trigger_schema='public' order by event_object_table, trigger_name;
   ```
   Check Auth → **Triggers** as well. Preserve existing triggers; resolve overlap before migration. Never paste secret key values into a client or this guide.

## 2. Required Auth and profile behavior

The client creates Auth users with metadata:
- Student: `full_name`, `registration_number`, `department`, `course`. Its profile role must be `student`.
- Faculty: `full_name`, `employee_id`, `department`, `subjects`, and role/user_type `faculty`. Faculty profile/application status must start as `pending`.

The app does not insert profile or faculty application rows itself. The project therefore needs a trusted Auth database trigger or equivalent server-side provisioning. Inspect the existing `auth.users` trigger first. If absent, create a server-side function/trigger that:
- inserts one `profiles` row keyed by `new.id`, copies email and validated metadata, sets role explicitly to student/faculty, and sets faculty approval status to pending;
- for faculty only, inserts `faculty_applications(user_id, employee_id, department, subjects, approval_status='pending')`;
- rejects/handles duplicate employee IDs without elevating role or overwriting an unrelated user;
- is idempotent on Auth retries and has a restricted search_path.
Do not install a second trigger until you have confirmed no existing provisioning trigger does this. The actual schema may have extra non-null columns, so write/adapt the function to the live table definition first. Add a unique constraint/index on normalized employee ID only after checking and resolving existing duplicates. The Android app never turns a faculty signup into a student; authentication route checks profile role and pending status before opening the faculty dashboard.

Auth → Settings:
1. Enable the intended email/password provider and decide whether email confirmations are required.
2. Set the confirmation/password reset redirect URL to `com.example.askfaculty://login-callback`; verify the app manifest's matching deep-link filter.
3. Confirm email templates and reset URL behavior with a non-production account.
4. `faculty-login` must authenticate the employee ID/password pair and return valid Supabase access/refresh tokens. Keep its service role secret on the server only. Configure deployment and secrets in Edge Functions settings; do not put service role keys in Android BuildConfig.
5. For faculty signup with email confirmation enabled, Android receives no session and instructs the user to confirm email and sign in later. For immediate-session signup, Android verifies that `profiles.id/role` and `faculty_applications.user_id/employee_id/approval_status` identify the submitted pending faculty application, then signs out. If verification fails, Android warns that the Auth account may already exist and tells the user not to submit again until an administrator checks provisioning. This verification does not replace a trusted Auth trigger/server provisioning function.

## 3. Apply the prepared migrations

After inspecting current structure and taking a database backup:
1. Open **SQL Editor → New query**.
2. Open [supabase/migrations/202612010001_assignment_notifications.sql](supabase/migrations/202612010001_assignment_notifications.sql), review it against the live tables, then paste and run it.
3. Also open and run [supabase/migrations/202612010002_conversation_participant_profiles.sql](supabase/migrations/202612010002_conversation_participant_profiles.sql). It creates the security-definer RPC `public.get_conversation_participant_profiles()` so chat participants can resolve each other's `id`, `full_name`, `role`, and `department` from `public.profiles` without exposing `email`/`registration_number` or loosening `profiles` RLS.
4. Expected: transactions commit, `faculty_doubts.faculty_id` exists, `app_notifications` exists with RLS enabled, notification triggers exist, Realtime includes `app_notifications`, and `get_conversation_participant_profiles()` is executable by `authenticated`.
5. Verify:
   ```sql
   select column_name, data_type from information_schema.columns
   where table_schema='public' and table_name in ('faculty_doubts','app_notifications')
   order by table_name, ordinal_position;
   select tablename, policyname, cmd from pg_policies where schemaname='public' and tablename='app_notifications';
   select pubname, schemaname, tablename from pg_publication_tables
   where pubname='supabase_realtime' and schemaname='public' and tablename='app_notifications';
   select routine_name from information_schema.routines
   where routine_schema='public' and routine_name='get_conversation_participant_profiles';
   ```
If either migration aborts, do not remove its checks. Resolve the mismatch based on actual schema and revise the migration intentionally.

## 4. RLS authorization requirements

The migration creates notification owner-only select/update/delete policies. Its notification triggers insert rows using a fixed empty search_path and a security-definer function. Verify function owner/privileges per your Supabase security policy.

For all other tables, apply policies matching actual foreign keys and product rules:
- profiles: a user can select/update their own row; role and approval_status changes must be admin-only.
- faculty_applications: applicant can read own application; only an admin/server role can approve/reject or change employee ID/user_id.
- faculty_doubts: authenticated student may insert only when student_id = auth.uid(), faculty_id identifies an approved faculty, and role is student; student may read only own doubts. Faculty may read/update only rows assigned to auth.uid(); faculty may change response/status only. Do not grant broad authenticated update access.
- conversations/messages: only either participant may select; sender_id must equal auth.uid() and conversation participation must be validated on insert. Do not permit the client to change conversation participants.
- approved_faculty: expose only approved faculty fields through a view with appropriate security-invoker/definer behavior for your Postgres version; never expose application-only personal data.

These are authorization requirements, not a claim that current live policies meet them. Test with separate student, pending faculty, approved faculty, and admin accounts. The app's client-side checks are defense in depth; RLS is the security boundary.

## 5. Storage setup

The Android client uses Android's `OpenDocument` picker for JPG, PNG, WEBP, or PDF files up to 10 MiB. It checks the selected URI's MIME type and declared size before accepting it, retains the URI permission where supported, shows a sampled image thumbnail or document name, and uploads the URI as a stream. It uploads to a private bucket named `doubt-attachments`, under `<student-auth-uuid>/<random-uuid>.<ext>`. It stores the object path in `faculty_doubts.attachment_url` only after upload success and requests a 10-minute signed URL to open it. PDFs show a filename preview. Do not make this bucket public. Upload progress/failure is shown in the doubt form. A failed doubt insert can leave an unreferenced object for later administrative cleanup; the app does not risk deleting an object when the database outcome may be ambiguous.

Dashboard → **Storage → New bucket**:
- Name: `doubt-attachments`
- Public bucket: off
- Allowed MIME types: `image/jpeg,image/png,image/webp,application/pdf`
- File size limit: 10 MiB

Storage policies (adapt only after confirming project requirements) should allow authenticated upload/select only when the first folder segment equals the caller UUID. For faculty download, allow select only if an assigned doubt references the requested object path and `faculty_id=auth.uid()`. Students may select only their own prefix. Avoid broad `authenticated` bucket read policies. Verify using student A, student B, assigned faculty, and unrelated faculty accounts.

## 6. Notifications and push distinction

The app's inbox is in-app database notifications with Realtime updates. The migration generates recipient notifications for doubt assignment (assigned faculty), doubt response/status changes (owning student), chat messages (other conversation participant), and faculty application status changes (applicant). Read/unread state, mark-all-read, delete, clear, and navigation are Android inbox actions scoped to the signed-in user's ID and must also be protected by RLS. The local Doubt Updates preference filters those two doubt event types in the inbox; it does not disable database trigger generation and is not a server-side preference.

This is **not remote push notification delivery**. There is no FCM Android SDK/service/token registration or server sender in this project. Push requires Firebase app registration and `google-services.json`, the Firebase Messaging dependency, a notification channel and Android 13+ runtime permission flow, device-token registration/revocation, and a server-side Supabase Edge Function or trusted sender holding FCM credentials. Do not put FCM service credentials in the APK. None of that push delivery is implemented or configured here.

## 7. Android client configuration

The current `app/build.gradle.kts` reads values from the root project `local.properties` file and generates `BuildConfig` fields. Set the needed properties locally (do not commit the file or paste values into source):

```properties
SUPABASE_URL=https://<project-ref>.supabase.co
SUPABASE_PUBLISHABLE_KEY=<public-publishable-key>
SUPPORT_EMAIL=<organization-configured-support-address>
```

`SUPPORT_EMAIL` is optional. When set, the Help and Support screen opens an email app using Android's `ACTION_SENDTO` mailto intent. When unset, the app explains that support contact is not configured. The repository does not invent a support address.

For older projects, the build also accepts `SUPABASE_ANON_KEY` as a fallback when `SUPABASE_PUBLISHABLE_KEY` is absent. The Android client uses the public publishable/anon key; it is not a secret and must only be protected by correct RLS. Never configure a service-role key in `local.properties`, CI build fields, Android resources, or the app. Do not share credential values in logs or this guide. Verify the selected URL/project ref and build variant before installing. The repository currently has no environment-variable fallback implemented; CI must create a temporary/local `local.properties` from its protected configuration before invoking Gradle.

## Android-side implementation status

The Android changes for this pass are in the project source. Debug build and unit tests pass, and `lintDebug` completes with advisory dependency/resource/style warnings. This does not verify an actual Supabase deployment or end-to-end account operations.

Faculty registration handles both confirmation-required and immediate-session outcomes. In the latter case it checks the existing profile/application rows against the submitted faculty identity and pending status before showing success; Android does not provision these rows. The backend must provision a faculty role and pending application through a trusted Auth trigger/server flow. Keep the `faculty-login` function server-side and never place service-role credentials in Android.

The notification inbox supports read/unread, mark-all-read, delete, clear, filtering, Realtime observation and linked navigation in app code. The local doubt-update preference only filters displayed inbox items. FCM token management and remote push delivery are **not implemented**; follow section 6 for the external work required.

Attachment selection validates the declared URI MIME type and size (10 MiB maximum), retains the URI permission when available, previews images with sampling, uploads as a stream, and opens private objects using short-lived signed URLs. Bucket size/MIME limits and Storage policies must be configured and tested as described in section 5. An uncertain doubt-insert outcome can leave an unreferenced object for manual cleanup.

Theme selection persists System/Light/Dark and applies through the app theme. The connected emulator was not exercised through a theme-switch comparison during final verification. Room is not a cloud outbox/offline sync queue; failed cloud writes do not automatically retry.

## 8. End-to-end verification sequence

Use test accounts and non-production data:
1. Student signup: create account; with confirmation enabled, confirm email before login. Verify exactly one Auth user and a `profiles` row with role student.
2. Faculty signup: verify role faculty, one application row, and pending approval. Attempt faculty login before approval; dashboard must remain inaccessible.
3. Admin approval: update only through the authorized admin workflow; verify both application/profile approval state remain consistent. Faculty login should then reach faculty dashboard.
4. Login/logout: test each role, restart the app, and sign out; signed-out app must return to Welcome.
5. Doubt assignment: student chooses approved faculty, submits a doubt, and verifies student_id/faculty_id and attachment path. Only assigned faculty and owner student should see it.
6. Faculty response: assigned faculty replies/status update; student sees response and notification. Unassigned faculty update must affect zero rows.
7. Chat: create one student/faculty conversation, send both directions, verify ordering, participant isolation, and one notification for the recipient.
8. Files: test each allowed MIME type, over-limit file rejection, upload failure, signed URL opening, and cross-account storage denial.
9. Notifications: verify unread/read timestamps, mark all, delete, clear confirmation, realtime inserts, correct recipient and linked doubt/chat navigation.
10. Profile/password: update profile name, verify dashboard/chat/doubt identity reflects it; test password change and reset using configured deep link.
11. Offline: disable network and confirm errors remain actionable. This app currently has Room entities/DAO but cloud doubt operations are not an offline-first sync queue; do not expect writes to retry automatically.
