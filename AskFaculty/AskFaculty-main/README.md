# AskFaculty 🎓

**AskFaculty** is a modern Android application built with Kotlin and Jetpack Compose that connects students and faculty members for seamless academic doubt resolution, real-time messaging, and faculty directory discovery.

---

## Features ✨

### For Students
- **Dashboard & Analytics**: Track total, pending, and resolved doubts in real time.
- **Ask Doubts**: Submit subject-wise academic questions with image/PDF file attachments.
- **Faculty Directory**: Discover approved faculty members by department and search by subject expertise.
- **Real-Time Messaging**: Direct 1-on-1 chat with faculty.
- **My Doubts**: Filter and manage questions by status (*Pending*, *In Progress*, *Answered*).

### For Faculty
- **Faculty Dashboard**: Overview of teaching queries and doubt statuses.
- **Doubt Management**: Review student questions, view file attachments via signed URLs, and update status/responses.
- **Real-Time Student Chat**: Engage in 1-on-1 conversations with students.
- **Profile & Department Management**: View faculty details and employee IDs.

---

## Tech Stack 🛠️

- **Language**: [Kotlin](https://kotlinlang.org/)
- **UI Framework**: [Jetpack Compose](https://developer.android.com/jetpack/compose) with [Material 3](https://m3.material.io/)
- **Backend & Database**: [Supabase Kotlin SDK 3.5.0](https://supabase.com/docs/guides/auth/social-login/auth-kt)
  - **Auth**: Email & Password + Edge Function Faculty Login
  - **Postgrest**: Dynamic query fetching for profiles, doubts, and directories
  - **Realtime**: WebSockets for instant message streaming
  - **Storage**: Doubt attachments bucket (`doubt-attachments`)
- **Local Persistence**: [Room Database](https://developer.android.com/training/data-storage/room)
- **HTTP Engine**: Ktor Client with OkHttp Engine (`io.ktor:ktor-client-okhttp`)

---

## Setup Instructions 🚀

1. **Clone the Repository**:
   ```bash
   git clone https://github.com/your-username/AskFaculty.aspx
   cd AskFaculty
   ```

2. **Configure `local.properties`**:
   Create a `local.properties` file in the root directory (this file is excluded from Git for security):
   ```properties
   sdk.dir=/path/to/your/android/sdk
   SUPABASE_URL=https://your-supabase-project.supabase.co
   SUPABASE_PUBLISHABLE_KEY=your-supabase-publishable-key
   SUPABASE_ANON_KEY=your-supabase-anon-key
   ```

3. **Build & Run**:
   Open the project in **Android Studio** and run on an Android emulator or physical device (Min SDK 24, Target SDK 37).

---

## License 📄
This project is developed as an educational communication platform.
