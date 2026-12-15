import { initializeApp, getApps, FirebaseApp } from "firebase/app";
import {
  Auth,
  getAuth,
  GoogleAuthProvider,
  onAuthStateChanged,
  signInWithPopup,
  signOut,
  User,
} from "firebase/auth";
import {
  collection,
  deleteDoc,
  doc,
  Firestore,
  getDoc,
  getDocs,
  getFirestore,
  limit,
  orderBy,
  query,
  serverTimestamp,
  setDoc,
  Timestamp,
  updateDoc,
} from "firebase/firestore";
import {
  ChatMessageDoc,
  ChatThread,
  CreativeProject,
  DownloadMediaType,
  DownloadRecord,
  LanguageMode,
  ProjectCategory,
  PublicConfigResponse,
  StudioSettings,
  UserProfile,
} from "../types/studio";

const LS_PREFIX = "free_hausa_ai_v1_";
const LS_USER = `${LS_PREFIX}user`;
const LS_SETTINGS = `${LS_PREFIX}settings`;
const LS_PROJECTS = `${LS_PREFIX}projects`;
const LS_THREADS = `${LS_PREFIX}threads`;
const LS_MESSAGES = `${LS_PREFIX}messages_`;
const LS_DOWNLOADS = `${LS_PREFIX}downloads`;

let fbApp: FirebaseApp | null = null;
let fbAuth: Auth | null = null;
let fbDb: Firestore | null = null;

function makeValidDocId(prefix: string): string {
  const raw =
    typeof crypto !== "undefined" && crypto.randomUUID
      ? crypto.randomUUID().replace(/[^a-zA-Z0-9_-]/g, "")
      : `${Date.now()}_${Math.random().toString(36).slice(2, 10)}`;
  return `${prefix}_${raw}`.slice(0, 120);
}

function timestampToMs(val: unknown): number {
  if (val instanceof Timestamp) return val.toMillis();
  if (typeof val === "number") return val;
  return Date.now();
}

export function initFirebaseIfConfigured(config: PublicConfigResponse): {
  enabled: boolean;
  auth: Auth | null;
  db: Firestore | null;
} {
  if (!config.firebaseEnabled || !config.firebaseConfig) {
    return { enabled: false, auth: null, db: null };
  }
  if (!fbApp) {
    fbApp = getApps().length ? getApps()[0] : initializeApp(config.firebaseConfig);
    fbAuth = getAuth(fbApp);
    fbDb = getFirestore(fbApp, config.databaseId);
  }
  return { enabled: true, auth: fbAuth, db: fbDb };
}

export function subscribeFirebaseAuth(
  onUser: (user: User | null) => void
): () => void {
  if (!fbAuth) return () => {};
  return onAuthStateChanged(fbAuth, onUser);
}

export async function signInWithGoogleFirebase(): Promise<UserProfile> {
  if (!fbAuth || !fbDb) {
    throw new Error("Firebase Web configuration is not enabled on this server.");
  }
  const provider = new GoogleAuthProvider();
  const cred = await signInWithPopup(fbAuth, provider);
  const user = cred.user;
  const userRef = doc(fbDb, "users", user.uid);
  const existing = await getDoc(userRef);

  const displayName = (user.displayName || user.email?.split("@")[0] || "Hausa Creator").slice(0, 80);
  if (!existing.exists()) {
    const payload: Record<string, unknown> = {
      userId: user.uid,
      displayName,
      preferredLanguage: "BILINGUAL",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    };
    if (user.email) payload.email = user.email.slice(0, 120);
    if (user.photoURL) payload.photoUrl = user.photoURL.slice(0, 500);
    await setDoc(userRef, payload);
  } else {
    const patch: Record<string, unknown> = {
      displayName,
      updatedAt: serverTimestamp(),
    };
    if (user.email) patch.email = user.email.slice(0, 120);
    if (user.photoURL) patch.photoUrl = user.photoURL.slice(0, 500);
    await updateDoc(userRef, patch);
  }

  const snap = await getDoc(userRef);
  const data = snap.data();
  return {
    userId: user.uid,
    displayName: (data?.displayName as string) || displayName,
    email: (data?.email as string) || user.email || undefined,
    photoUrl: (data?.photoUrl as string) || user.photoURL || undefined,
    preferredLanguage: ((data?.preferredLanguage as LanguageMode) || "BILINGUAL"),
    mode: "firebase",
  };
}

export async function signOutSession(mode: "firebase" | "local"): Promise<void> {
  if (mode === "firebase" && fbAuth) {
    await signOut(fbAuth);
  }
  localStorage.removeItem(LS_USER);
}

export function loadLocalUser(): UserProfile | null {
  try {
    const raw = localStorage.getItem(LS_USER);
    return raw ? (JSON.parse(raw) as UserProfile) : null;
  } catch {
    return null;
  }
}

export function createLocalUser(displayName: string, preferredLanguage: LanguageMode): UserProfile {
  const cleanName = (displayName.trim() || "Hausa Creator").slice(0, 80);
  const profile: UserProfile = {
    userId: makeValidDocId("creator"),
    displayName: cleanName,
    preferredLanguage,
    mode: "local",
  };
  localStorage.setItem(LS_USER, JSON.stringify(profile));
  return profile;
}

export function loadSettings(): StudioSettings {
  try {
    const raw = localStorage.getItem(LS_SETTINGS);
    if (raw) return JSON.parse(raw) as StudioSettings;
  } catch {
    // ignore
  }
  return {
    languageMode: "BILINGUAL",
    autoSpeakReplies: false,
    defaultAspectRatio: "9:16",
  };
}

export function saveSettings(settings: StudioSettings): void {
  localStorage.setItem(LS_SETTINGS, JSON.stringify(settings));
}

export async function loadUserProfileFromFirebase(user: User): Promise<UserProfile> {
  if (!fbDb) {
    return {
      userId: user.uid,
      displayName: user.displayName || "Creator",
      email: user.email || undefined,
      photoUrl: user.photoURL || undefined,
      preferredLanguage: "BILINGUAL",
      mode: "firebase",
    };
  }
  const userRef = doc(fbDb, "users", user.uid);
  const snap = await getDoc(userRef);
  const d = snap.data();
  return {
    userId: user.uid,
    displayName: (d?.displayName as string) || user.displayName || "Creator",
    email: (d?.email as string) || user.email || undefined,
    photoUrl: (d?.photoUrl as string) || user.photoURL || undefined,
    preferredLanguage: (d?.preferredLanguage as LanguageMode) || "BILINGUAL",
    mode: "firebase",
  };
}

export async function updatePreferredLanguage(
  user: UserProfile,
  lang: LanguageMode
): Promise<UserProfile> {
  const updated = { ...user, preferredLanguage: lang };
  if (user.mode === "firebase" && fbDb) {
    await updateDoc(doc(fbDb, "users", user.userId), {
      preferredLanguage: lang,
      updatedAt: serverTimestamp(),
    });
  } else {
    localStorage.setItem(LS_USER, JSON.stringify(updated));
  }
  return updated;
}

// ---------- Projects ----------

export async function listProjects(user: UserProfile): Promise<CreativeProject[]> {
  if (user.mode === "firebase" && fbDb) {
    const q = query(
      collection(fbDb, "users", user.userId, "projects"),
      orderBy("updatedAt", "desc"),
      limit(60)
    );
    const snap = await getDocs(q);
    return snap.docs.map((d) => {
      const data = d.data();
      return {
        id: d.id,
        userId: String(data.userId || user.userId),
        title: String(data.title || ""),
        category: data.category as ProjectCategory,
        prompt: String(data.prompt || ""),
        outputSummary: String(data.outputSummary || ""),
        provider: String(data.provider || "Gemini"),
        aspectRatio: data.aspectRatio ? String(data.aspectRatio) : undefined,
        language: data.language ? String(data.language) : undefined,
        localFileUri: data.localFileUri ? String(data.localFileUri) : undefined,
        createdAtMs: timestampToMs(data.createdAt),
        updatedAtMs: timestampToMs(data.updatedAt),
      };
    });
  }

  try {
    const raw = localStorage.getItem(LS_PROJECTS);
    const list = raw ? (JSON.parse(raw) as CreativeProject[]) : [];
    return list.sort((a, b) => b.updatedAtMs - a.updatedAtMs);
  } catch {
    return [];
  }
}

export async function saveProject(
  user: UserProfile,
  input: {
    title: string;
    category: ProjectCategory;
    prompt: string;
    outputSummary: string;
    provider: string;
    aspectRatio?: string;
    language?: string;
    localFileUri?: string;
  }
): Promise<CreativeProject> {
  const id = makeValidDocId("proj");
  const now = Date.now();
  const project: CreativeProject = {
    id,
    userId: user.userId,
    title: input.title.trim().slice(0, 120) || "Untitled Studio Project",
    category: input.category,
    prompt: input.prompt.slice(0, 4000),
    outputSummary: input.outputSummary.slice(0, 12000),
    provider: input.provider.slice(0, 60),
    aspectRatio: input.aspectRatio?.slice(0, 20),
    language: input.language?.slice(0, 30),
    localFileUri: input.localFileUri?.slice(0, 600),
    createdAtMs: now,
    updatedAtMs: now,
  };

  if (user.mode === "firebase" && fbDb) {
    const docPayload: Record<string, unknown> = {
      userId: project.userId,
      title: project.title,
      category: project.category,
      prompt: project.prompt,
      outputSummary: project.outputSummary,
      provider: project.provider,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    };
    if (project.aspectRatio) docPayload.aspectRatio = project.aspectRatio;
    if (project.language) docPayload.language = project.language;
    if (project.localFileUri) docPayload.localFileUri = project.localFileUri;
    await setDoc(doc(fbDb, "users", user.userId, "projects", id), docPayload);
  } else {
    const existing = await listProjects(user);
    localStorage.setItem(LS_PROJECTS, JSON.stringify([project, ...existing].slice(0, 80)));
  }
  return project;
}

export async function removeProject(user: UserProfile, projectId: string): Promise<void> {
  if (user.mode === "firebase" && fbDb) {
    await deleteDoc(doc(fbDb, "users", user.userId, "projects", projectId));
  } else {
    const existing = await listProjects(user);
    localStorage.setItem(
      LS_PROJECTS,
      JSON.stringify(existing.filter((p) => p.id !== projectId))
    );
  }
}

// ---------- Chat Threads & Messages ----------

export async function listChatThreads(user: UserProfile): Promise<ChatThread[]> {
  if (user.mode === "firebase" && fbDb) {
    const q = query(
      collection(fbDb, "users", user.userId, "chatThreads"),
      orderBy("updatedAt", "desc"),
      limit(40)
    );
    const snap = await getDocs(q);
    return snap.docs.map((d) => {
      const data = d.data();
      return {
        id: d.id,
        userId: String(data.userId || user.userId),
        title: String(data.title || "Hausa AI Chat"),
        languageMode: (data.languageMode as LanguageMode) || "BILINGUAL",
        lastMessagePreview: String(data.lastMessagePreview || ""),
        messageCount: Number(data.messageCount || 0),
        createdAtMs: timestampToMs(data.createdAt),
        updatedAtMs: timestampToMs(data.updatedAt),
      };
    });
  }

  try {
    const raw = localStorage.getItem(LS_THREADS);
    const list = raw ? (JSON.parse(raw) as ChatThread[]) : [];
    return list.sort((a, b) => b.updatedAtMs - a.updatedAtMs);
  } catch {
    return [];
  }
}

export async function loadThreadMessages(
  user: UserProfile,
  threadId: string
): Promise<ChatMessageDoc[]> {
  if (user.mode === "firebase" && fbDb) {
    const q = query(
      collection(fbDb, "users", user.userId, "chatThreads", threadId, "messages"),
      orderBy("createdAt", "asc"),
      limit(120)
    );
    const snap = await getDocs(q);
    return snap.docs.map((d) => {
      const data = d.data();
      return {
        id: d.id,
        userId: String(data.userId || user.userId),
        role: (data.role as "USER" | "MODEL") || "USER",
        text: String(data.text || ""),
        imageIncluded: Boolean(data.imageIncluded),
        createdAtMs: timestampToMs(data.createdAt),
      };
    });
  }

  try {
    const raw = localStorage.getItem(`${LS_MESSAGES}${threadId}`);
    return raw ? (JSON.parse(raw) as ChatMessageDoc[]) : [];
  } catch {
    return [];
  }
}

export async function createOrGetThread(
  user: UserProfile,
  title: string,
  languageMode: LanguageMode
): Promise<ChatThread> {
  const id = makeValidDocId("thread");
  const now = Date.now();
  const thread: ChatThread = {
    id,
    userId: user.userId,
    title: (title.trim() || "Sabuwar Tattaunawa").slice(0, 120),
    languageMode,
    lastMessagePreview: "",
    messageCount: 0,
    createdAtMs: now,
    updatedAtMs: now,
  };

  if (user.mode === "firebase" && fbDb) {
    await setDoc(doc(fbDb, "users", user.userId, "chatThreads", id), {
      userId: thread.userId,
      title: thread.title,
      languageMode: thread.languageMode,
      lastMessagePreview: "",
      messageCount: 0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  } else {
    const threads = await listChatThreads(user);
    localStorage.setItem(LS_THREADS, JSON.stringify([thread, ...threads].slice(0, 50)));
  }

  return thread;
}

export async function appendThreadMessage(
  user: UserProfile,
  thread: ChatThread,
  role: "USER" | "MODEL",
  text: string,
  imageIncluded: boolean,
  imagePreviewDataUrl?: string
): Promise<{ message: ChatMessageDoc; updatedThread: ChatThread }> {
  const id = makeValidDocId("msg");
  const cleanText = text.trim().slice(0, 20000) || (imageIncluded ? "[Uploaded Photo]" : "...");
  const now = Date.now();

  const message: ChatMessageDoc = {
    id,
    userId: user.userId,
    role,
    text: cleanText,
    imageIncluded,
    imagePreviewDataUrl,
    createdAtMs: now,
  };

  const nextCount = thread.messageCount + 1;
  const nextTitle =
    thread.messageCount === 0 && role === "USER"
      ? cleanText.slice(0, 64)
      : thread.title;
  const preview = cleanText.slice(0, 280);

  const updatedThread: ChatThread = {
    ...thread,
    title: nextTitle,
    lastMessagePreview: preview,
    messageCount: nextCount,
    updatedAtMs: now,
  };

  if (user.mode === "firebase" && fbDb) {
    await setDoc(
      doc(fbDb, "users", user.userId, "chatThreads", thread.id, "messages", id),
      {
        userId: user.userId,
        role,
        text: cleanText,
        imageIncluded,
        createdAt: serverTimestamp(),
      }
    );
    await updateDoc(doc(fbDb, "users", user.userId, "chatThreads", thread.id), {
      title: nextTitle,
      lastMessagePreview: preview,
      messageCount: nextCount,
      updatedAt: serverTimestamp(),
    });
  } else {
    const existingMsgs = await loadThreadMessages(user, thread.id);
    // Keep imagePreviewDataUrl only for recent local UI; avoid blowing localStorage quota
    const safeMsg: ChatMessageDoc = {
      ...message,
      imagePreviewDataUrl: undefined,
    };
    localStorage.setItem(
      `${LS_MESSAGES}${thread.id}`,
      JSON.stringify([...existingMsgs, safeMsg].slice(-120))
    );
    const threads = await listChatThreads(user);
    const nextThreads = [
      updatedThread,
      ...threads.filter((t) => t.id !== updatedThread.id),
    ];
    localStorage.setItem(LS_THREADS, JSON.stringify(nextThreads.slice(0, 50)));
  }

  return { message, updatedThread };
}

export async function removeChatThread(user: UserProfile, threadId: string): Promise<void> {
  if (user.mode === "firebase" && fbDb) {
    await deleteDoc(doc(fbDb, "users", user.userId, "chatThreads", threadId));
  } else {
    localStorage.removeItem(`${LS_MESSAGES}${threadId}`);
    const threads = await listChatThreads(user);
    localStorage.setItem(
      LS_THREADS,
      JSON.stringify(threads.filter((t) => t.id !== threadId))
    );
  }
}

// ---------- Downloads ----------

export async function listDownloads(user: UserProfile): Promise<DownloadRecord[]> {
  if (user.mode === "firebase" && fbDb) {
    const q = query(
      collection(fbDb, "users", user.userId, "downloads"),
      orderBy("createdAt", "desc"),
      limit(60)
    );
    const snap = await getDocs(q);
    return snap.docs.map((d) => {
      const data = d.data();
      return {
        id: d.id,
        userId: String(data.userId || user.userId),
        fileName: String(data.fileName || ""),
        mediaType: data.mediaType as DownloadMediaType,
        provider: String(data.provider || "Browser Export"),
        localUri: String(data.localUri || "browser-download"),
        sizeBytes: Number(data.sizeBytes || 0),
        createdAtMs: timestampToMs(data.createdAt),
      };
    });
  }

  try {
    const raw = localStorage.getItem(LS_DOWNLOADS);
    const list = raw ? (JSON.parse(raw) as DownloadRecord[]) : [];
    return list.sort((a, b) => b.createdAtMs - a.createdAtMs);
  } catch {
    return [];
  }
}

export async function recordDownload(
  user: UserProfile,
  input: {
    fileName: string;
    mediaType: DownloadMediaType;
    provider: string;
    localUri?: string;
    sizeBytes: number;
  }
): Promise<DownloadRecord> {
  const id = makeValidDocId("dl");
  const record: DownloadRecord = {
    id,
    userId: user.userId,
    fileName: input.fileName.slice(0, 150),
    mediaType: input.mediaType,
    provider: input.provider.slice(0, 60),
    localUri: (input.localUri || "browser-download").slice(0, 600),
    sizeBytes: Math.max(0, Math.round(input.sizeBytes)),
    createdAtMs: Date.now(),
  };

  if (user.mode === "firebase" && fbDb) {
    await setDoc(doc(fbDb, "users", user.userId, "downloads", id), {
      userId: record.userId,
      fileName: record.fileName,
      mediaType: record.mediaType,
      provider: record.provider,
      localUri: record.localUri,
      sizeBytes: record.sizeBytes,
      createdAt: serverTimestamp(),
    });
  } else {
    const existing = await listDownloads(user);
    localStorage.setItem(LS_DOWNLOADS, JSON.stringify([record, ...existing].slice(0, 80)));
  }
  return record;
}

export async function removeDownload(user: UserProfile, downloadId: string): Promise<void> {
  if (user.mode === "firebase" && fbDb) {
    await deleteDoc(doc(fbDb, "users", user.userId, "downloads", downloadId));
  } else {
    const existing = await listDownloads(user);
    localStorage.setItem(
      LS_DOWNLOADS,
      JSON.stringify(existing.filter((d) => d.id !== downloadId))
    );
  }
}
