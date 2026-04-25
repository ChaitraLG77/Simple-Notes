# Simple Notes Project - Interview Questions & Answers

### 1. Architecture & MVVM
**Q: Can you explain the architecture of this project and why you chose it?**
**A:** This project follows the **MVVM (Model-View-ViewModel)** architecture with a Repository pattern.
*   **Model:** Uses Room Database (`NotesDatabase`, `NoteDao`) for local persistence.
*   **View:** `NoteActivity` and `MainActivity` handle UI and user interactions.
*   **ViewModel:** `NoteViewModel` acts as a bridge, surviving configuration changes and ensuring the UI doesn't handle business logic or direct database access.
*   **Why:** This separation of concerns makes the app testable, maintainable, and prevents memory leaks related to the Activity lifecycle.

---

### 2. Offline Speech Recognition (Vosk Integration)
**Q: How did you implement offline voice-to-text, and what were the main challenges?**
**A:** I integrated the **Vosk SDK**.
*   **Implementation:** I created a `VoskSpeechService` that manages the `AudioRecord` for capturing raw PCM data and passes it to the Vosk `Recognizer`.
*   **Challenges:** The biggest challenge was **Asset Management**. ML models are large and stored in the `assets` folder. I implemented a recursive `copyAssets` function to move the model files to the app's internal storage (`context.filesDir`) before the Vosk engine could initialize.
*   **Optimization:** I used a background thread for model initialization and asset copying to avoid blocking the Main Thread.

---

### 3. Database Design (Room)
**Q: How did you handle the "Note Linking" feature in the database?**
**A:** I used a separate entity called `NoteLink`.
*   It stores a `sourceNoteId` and a `targetNoteId` to create a directed relationship between notes.
*   The DAO includes queries to fetch "incoming" and "outgoing" links, allowing users to navigate between related notes.

---

### 4. Security & Data Protection
**Q: How is the PIN/Pattern lock implemented for private notes?**
**A:** Security is handled via the `PinPatternHelper`.
*   **Hashing:** We store a hash (e.g., SHA-256) of the PIN, never the plain text itself.
*   **Verification:** Entered PINs are hashed and compared against the stored hash to grant access.

---

### 5. Multimedia & Storage
**Q: How does the app handle image attachments within notes?**
**A:** 
1.  **Selection:** User picks an image via an Intent.
2.  **Internal Storage:** The app copies the image to its private internal directory to ensure the link remains valid even if the original is moved/deleted.
3.  **Persistence:** The internal path is saved in the Room database.

---\


### 6. Third-Party Library Integration (iTextG)
**Q: Why did you use iTextG for PDF export?**
**A:** `iTextG` is a lightweight version of iText specifically for Android. It allows programmatically building PDF documents. I use it in `ExportImportHelper` to compile note data into a professional backup format.

---

### 7. Android Fundamentals & Permissions
**Q: How do you handle runtime permissions for the voice feature?**
**A:** I check for `Manifest.permission.RECORD_AUDIO` using `ContextCompat.checkSelfPermission`. If not granted, I request it via `ActivityCompat.requestPermissions` and handle the result in `onRequestPermissionsResult`. I also perform a "fail-safe" check inside the Service before starting the recorder.

---

### 8. Performance Optimization
**Q: How do you ensure the UI remains responsive?**
**A:** 
*   **Coroutines/Background Threads:** All DB and I/O operations (like PDF generation and model loading) are offloaded from the Main Thread.
*   **Efficient Data Loading:** Use snapshots for one-time operations (exporting/linking) and observe data only when necessary.
