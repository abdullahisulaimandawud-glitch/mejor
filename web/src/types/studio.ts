export type LanguageMode = "HAUSA" | "ENGLISH" | "BILINGUAL";

export type ProjectCategory =
  | "CHAT"
  | "VIDEO_SCRIPT"
  | "IMAGE"
  | "PHOTO_EDIT"
  | "MUSIC";

export type DownloadMediaType = "IMAGE" | "SCRIPT" | "LYRICS" | "VIDEO_SPEC";

export type ProviderConnectionStatus =
  | "CONNECTED"
  | "BACKEND_REQUIRED"
  | "BLAZE_REQUIRED";

export type StudioRoute =
  | "dashboard"
  | "chat"
  | "video"
  | "image"
  | "music"
  | "photo_editor"
  | "video_editor"
  | "projects"
  | "downloads"
  | "profile"
  | "settings";

export interface PublicConfigResponse {
  firebaseEnabled: boolean;
  firebaseConfig: {
    apiKey: string;
    authDomain: string;
    projectId: string;
    appId: string;
  } | null;
  databaseId: string;
}

export interface ProviderStatusCard {
  id: string;
  name: string;
  capability: string;
  status: ProviderConnectionStatus;
  detail: string;
  setupRequirement: string;
}

export interface StoryboardScene {
  sceneNumber: number;
  visualPrompt: string;
  cameraMovement: string;
  lighting: string;
  hausaDialogue: string;
  audioCues: string;
  durationSec: number;
  keyframeBase64?: string;
  keyframeMimeType?: string;
}

export interface VideoProductionPlan {
  title: string;
  logline: string;
  characterBible: string;
  aspectRatio: string;
  providerPayloadJson: string;
  scenes: StoryboardScene[];
}

export interface RemoteMediaResult {
  ok: boolean;
  providerName: string;
  status: "success" | "unavailable" | "failed";
  mediaUrl?: string;
  mimeType?: string;
  jobId?: string;
  reason?: string;
  setupGuide?: string;
}

export interface SongComposition {
  title: string;
  genre: string;
  mood: string;
  bpm: number;
  musicalKey: string;
  instruments: string[];
  lyrics: string;
  productionNotes: string;
  styleTags?: string;
  chordProgression?: string[];
  vocalStyle?: string;
  durationSec?: number;
}

export interface SunoTrackItem {
  id: string;
  title: string;
  styleTags: string;
  prompt: string;
  song: SongComposition;
  audioUrl: string;
  waveform: number[];
  durationSec: number;
  coverDataUrl?: string;
  variationLabel: string;
  createdAtMs: number;
}

export interface SubtitleCue {
  timecode: string;
  hausaText: string;
  englishText: string;
}

export interface VideoEditPlan {
  summary: string;
  subtitles: SubtitleCue[];
  soundDesignCues: string[];
  colorGradeNotes: string;
}

export interface CreativeProject {
  id: string;
  userId: string;
  title: string;
  category: ProjectCategory;
  prompt: string;
  outputSummary: string;
  provider: string;
  aspectRatio?: string;
  language?: string;
  localFileUri?: string;
  createdAtMs: number;
  updatedAtMs: number;
}

export type GeminiChatCapability =
  | "FAST_CHAT"
  | "DEEP_THINKING"
  | "WEB_SEARCH"
  | "URL_CONTEXT"
  | "CODE_EXECUTION"
  | "CREATE_IMAGE"
  | "GENERATE_PDF";

export interface GroundingSource {
  title: string;
  uri: string;
  domain?: string;
}

export interface ChatThread {
  id: string;
  userId: string;
  title: string;
  languageMode: LanguageMode;
  lastMessagePreview: string;
  messageCount: number;
  createdAtMs: number;
  updatedAtMs: number;
}

export interface ChatMessageDoc {
  id: string;
  userId: string;
  role: "USER" | "MODEL";
  text: string;
  imageIncluded: boolean;
  imagePreviewDataUrl?: string;
  generatedImageDataUrl?: string;
  attachmentName?: string;
  thoughtSummary?: string;
  sources?: GroundingSource[];
  pdfReady?: boolean;
  createdAtMs: number;
}

export interface DownloadRecord {
  id: string;
  userId: string;
  fileName: string;
  mediaType: DownloadMediaType;
  provider: string;
  localUri: string;
  sizeBytes: number;
  createdAtMs: number;
}

export interface UserProfile {
  userId: string;
  displayName: string;
  email?: string;
  photoUrl?: string;
  preferredLanguage: LanguageMode;
  mode: "firebase" | "local";
}

export interface StudioSettings {
  languageMode: LanguageMode;
  autoSpeakReplies: boolean;
  defaultAspectRatio: "9:16" | "16:9" | "1:1";
}
