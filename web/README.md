# FREE HAUSA AI CHAT VIDEO GENERATOR (Web Studio)

Responsive web and mobile-friendly creative studio converted from the Android app without modifying the original Android codebase.

## Architecture

- **Frontend (`/web/src`)**: React 19 + TypeScript + Tailwind CSS v4 + Vite 6.
  - Uses the existing neon logo (`/assets/neon-logo.jpg`) and studio artwork under `/web/public/assets/`.
  - Browser replacements for Android APIs:
    - Web Speech API (`SpeechRecognition` / `window.speechSynthesis`) replaces Android `SpeechRecognizer` & `TextToSpeech`.
    - `<input type="file">` replaces `PickVisualMedia`.
    - HTML5 `<video controls playsInline>` and `<audio controls>` replace Android `VideoView` / media playback.
    - Browser Blob downloads + `navigator.share` replace `MediaStore` / `FileProvider`.
    - Firebase Web SDK (`firebase/auth` + multi-database `getFirestore(app, databaseId)`) with automatic local browser workspace fallback when `FIREBASE_WEB_API_KEY` / `FIREBASE_WEB_APP_ID` are unset.
- **Backend (`/web/server`)**: Express + TypeScript (`@google/genai`) keeping all AI API keys strictly server-side (`process.env.*`).

## Local Development

```bash
cd web
cp .env.example .env
# Add GEMINI_API_KEY in .env
npm install
npm run build
npm start
```

Server listens on `http://0.0.0.0:8080` (override with `PORT`).

## Deploy to Google Cloud Run

From the `/web` directory:

```bash
gcloud run deploy free-hausa-ai-chat-video-generator \
  --source . \
  --region europe-west2 \
  --allow-unauthenticated \
  --set-env-vars "GEMINI_API_KEY=your_gemini_api_key"
```

### Optional Server Environment Variables (Cloud Run)

- `GEMINI_API_KEY` — Enables Hausa/English Chat, Nano Banana Image Studio, Photo Editor, Storyboard Director, Video Editor subtitles, and Google Veo.
- `KLING_API_URL`, `KLING_API_KEY` — Optional Kling AI video rendering proxy.
- `RUNWAY_API_URL`, `RUNWAY_API_KEY` — Optional Runway Gen-4 rendering proxy.
- `LYRIA_API_URL`, `LYRIA_API_KEY` — Optional Google Lyria music audio synthesis proxy.
- `FIREBASE_WEB_API_KEY`, `FIREBASE_WEB_APP_ID`, `FIREBASE_WEB_PROJECT_ID`, `FIREBASE_WEB_AUTH_DOMAIN`, `FIREBASE_DATABASE_ID` — Optional Firebase Web config to enable Google Sign-In and Cloud Firestore sync across Android & Web.
