# Study Prep Tracker 📚✨

An elegant, offline-first academic syllabus preparation and tracking application built with **Jetpack Compose** and **Material Design 3**. Designed for students, educators, and candidates preparing for highly competitive exams (such as Class 11, Class 12, and JEE), this application enables users to dynamically manage nested syllabus modules, stay accountable with detailed study logging, visualize progress through high-fidelity visual indicators, and synchronize tracking materials.

---

## 📲 Quick Install

> **Minimum Android version:** Android 8.0 (API 26) or higher

1. **Download** the latest APK from the [`app/release/`](app/release/) folder:
   - [`app-release.apk`](app/release/app-release.apk) (~18.5 MB)
2. **Transfer** the APK to your Android device (via USB, Google Drive, or any file-sharing method).
3. On your device, go to **Settings → Apps → Special app access → Install unknown apps** and allow your file manager or browser to install APKs.
4. **Open** the APK file on your device and tap **Install**.
5. Once installed, launch **Study Prep Tracker** from your home screen.

> 💡 **Tip:** If prompted with a security warning, tap **"More details"** → **"Install anyway"** — the app is safe and open-source.

---

## 📱 Interface Showcase

<table align="center">
  <tr>
    <td align="center">
      <img src="screenshots/home_dashboard.jpg" width="160" alt="Home Dashboard" /><br/>
      <sub><b>Home Dashboard</b></sub>
    </td>
    <td align="center">
      <img src="screenshots/course_tracks.jpg" width="160" alt="Syllabus Course Tracks" /><br/>
      <sub><b>Course Tracks</b></sub>
    </td>
    <td align="center">
      <img src="screenshots/syllabus_assistant.jpg" width="160" alt="Aegis AI Syllabus Assistant" /><br/>
      <sub><b>AI Assistant</b></sub>
    </td>
    <td align="center">
      <img src="screenshots/profile_stats.jpg" width="160" alt="Academic Profile Stats" /><br/>
      <sub><b>Profile & Stats</b></sub>
    </td>
  </tr>
  <tr>
    <td align="center">
      <img src="screenshots/raw_files_editor.jpg" width="160" alt="Raw JSON Files Editor" /><br/>
      <sub><b>JSON Editor</b></sub>
    </td>
    <td align="center">
      <img src="screenshots/background_pillar_shaders.jpg" width="160" alt="GPU Background Shaders" /><br/>
      <sub><b>Pillar Shaders</b></sub>
    </td>
    <td align="center">
      <img src="screenshots/background_custom_tuning.jpg" width="160" alt="Custom Animation Tuning" /><br/>
      <sub><b>Custom Tuning</b></sub>
    </td>
    <td align="center"></td>
  </tr>
</table>


---

## 🌟 Full Feature Set

This application is packed with a robust suite of productivity, analytics, personalization, and AI-assisted features designed to make syllabus tracking seamless and engaging:

### 1. Interactive Onboarding & Intro Wizard 🚀
* **Animated Storytelling**: An immersive introduction sequence utilizing high-fidelity custom animations and visual transitions that introduce key tracking tools.
* **Seamless Gated Entry**: Guided onboarding transitions that guide users straight into setup without complex registration menus.

### 2. Secure Google Authentication & Sync Gate 🔐
* **Google Identity Integration**: Single-tap sign-in gate ensuring personalized storage profiles, cross-device compatibility, and absolute data privacy.
* **Automatic Session Syncing**: Safeguards database progress by pairing local profiles with live Firebase sync states so study progress is never lost.

### 3. Syllabus Track Manager & Online Repository 📥
* **Multi-Category Structuring**: Group courses naturally by target milestones like **Class 11**, **Class 12**, and **JEE**.
* **Direct GitHub Synchronization**: Live directory scanning connected directly to the `Study-pro-material` repository, automatically searching "Class 11", "Class 12", and "Jee" subfolders to find track files.
* **Pre-Import Content Preview**: View summary metrics, chapters list, and topic counts in an expandable inspection modal before deciding to import a subject track.
* **Dynamic Category Mapping**: Choose target category types on-the-fly during course imports for optimized dashboard classification.
* **Zero Local Clutter**: Cleaned up of obsolete local files to keep the interface neat, focused, and strictly connected to dynamic cloud catalogs.

### 4. Interactive Radial Glow Analytics Dashboard 📊
* **Responsive Complex Pie Chart**: A gorgeous, animated custom-drawn circular tracker that represents subject study distribution dynamically based on task weights.
* **Pro Designer Color Palettes**: Visually stunning colors derived from luxury design palettes (including *Fiery Ocean*, *Ocean Blue Serenity*, and *Fresh Greens*) with translucent radial glowing arcs.
* **Live Statistics Summary**: At-a-glance cards showing total topics, current completed tracks, and dynamic overall progress meters.

### 5. Monthly Streak Tracker & Study Heatmap 🗓️
* **Progress Matrix Grid**: A premium visual heatmap mapping calendar months day-by-day, with dynamic color opacity indicating progress intensity.
* **Consistency Monitoring**: Auto-calculates study streaks and persistent habit metrics, reinforcing student motivation and honest accountability.

### 6. Granular Chapter & Topic Control 🎯
* **Expandable Hierarchies**: Navigate massive syllabi using nested collapsible accordion layouts containing Subjects, Chapters, and Topics.
* **Task Checkbox Controls**: Seamless checkbox toggles to mark specific learning modules as completed, triggering instant reactive calculations across the entire app.
* **Status Progress Rails**: Visual progress bars representing precise completeness statistics for individual sub-chapters.

### 7. AI Study Assistant & Command Console 🤖
* **Advanced LLM Chatbot**: An interactive study partner capable of answering academic questions, summarizing concepts, and suggesting custom study plans.
* **Console Command Autocompletes**: A powerful system mapping chat inputs to specialized system commands:
  * `@backlog`: Flags specific syllabus units to an active study backlog.
  * `@complete`: Instantly marks topics as master-completed.
  * `@master-toggle`: Toggles completion status states with text flags.
  * `@show backlog`: Requests the AI to list outstanding or struggling chapters directly in the workspace.
  * `@enable done checkbox` / `@disable done checkbox`: Dynamically toggles global task checkbox states.

### 8. Ambient Personalization & Background Customizer Engine 🎨
* **Metallic Gold-Leaf Accents**: A cohesive, eye-friendly Slate Dark and Midnight Indigo theme (`#0F172A` to `#1E1B4B`) styled with gorgeous golden details.
* **GPU Particle Effects**: Ambient visual backgrounds running smooth frame sequences behind active screens.
* **Interactive Light Pillars & Shaders**: Glowing background columns reacting to touch gestures and navigation states, featuring preset shader configurations like "Cosmic Aurora" and "React Bits Defaults".
* **Adaptive Navigation Rails**: Fluid container layout scales perfectly between compact smartphones, dual-pane foldables, and wide-screen tablets.
* **Background Engine Customizer**: Supported options for Shaders, Preset PNGs, and Custom PNG sequences. Full frame rate tuning (FPS controls), Opacity sliders, and Intensity controllers.

### 9. On-Device Raw Schema Editor 🛠️
* **JSON Syllabus Editor**: Select, modify, and save localized JSON syllabus files (e.g. `Chemistry_Curriculum.json`, `Physics_Curriculum.json`, `Saleem_Sir-11.json`) on-device. Equipped with an interactive developer console to edit code directly.

---

## ⚡ Tech Stack & Libraries

* **Language**: [Kotlin](https://kotlinlang.org/) — 100% safe, modern, and expressive programming language.
* **UI Framework**: [Jetpack Compose](https://developer.android.com/compose) — Modern declarative UI toolkit for native Android development.
* **Design System**: [Material Design 3 (M3)](https://m3.material.io/) — Generous padding, adaptive layouts, dynamic styling, and strict accessibility-compliant touch targets (48dp+).
* **Database**: [Room SQLite](https://developer.android.com/training/data-storage/room) — Fluid object-relational mapping layer.
* **Asynchronous Flow**: [Kotlin Coroutines & Flow](https://kotlinlang.org/docs/coroutines-overview.html) — High-performance reactive state management.
* **Network Client**: [OkHttp](https://square.github.io/okhttp/) — Lightweight, reliable HTTP transport layer for remote syllabus retrieval.
* **Serialization**: [Kotlinx Serialization](https://github.com/Kotlin/kotlinx.serialization) — Safe, native JSON encoding and decoding.
