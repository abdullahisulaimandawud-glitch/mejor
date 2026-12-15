import {
  GeminiChatCapability,
  GroundingSource,
  LanguageMode,
  ProviderStatusCard,
  PublicConfigResponse,
  RemoteMediaResult,
  SongComposition,
  VideoEditPlan,
  VideoProductionPlan,
} from "../types/studio";

async function postJson<T>(url: string, body: unknown): Promise<T> {
  const res = await fetch(url, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  });
  const text = await res.text();
  let data: Record<string, unknown> = {};
  try {
    data = JSON.parse(text) as Record<string, unknown>;
  } catch {
    // non-json error
  }
  if (!res.ok) {
    const errMsg =
      (typeof data.error === "string" && data.error) ||
      (typeof data.reason === "string" && data.reason) ||
      `Request failed (${res.status})`;
    const err = new Error(errMsg) as Error & { payload?: Record<string, unknown>; status?: number };
    err.payload = data;
    err.status = res.status;
    throw err;
  }
  return data as unknown as T;
}

export async function fetchPublicConfig(): Promise<PublicConfigResponse> {
  const res = await fetch("/api/public-config");
  if (!res.ok) {
    throw new Error("Could not load public app configuration.");
  }
  return (await res.json()) as PublicConfigResponse;
}

export async function fetchProviderStatuses(): Promise<ProviderStatusCard[]> {
  const res = await fetch("/api/providers/status");
  if (!res.ok) {
    throw new Error("Failed to check AI provider status.");
  }
  const data = (await res.json()) as { providers: ProviderStatusCard[] };
  return data.providers;
}

export interface StreamChatResult {
  text: string;
  thoughtSummary: string;
  sources: GroundingSource[];
}

export async function streamHausaChat(params: {
  history: Array<{ role: "USER" | "MODEL"; text: string }>;
  message: string;
  languageMode: LanguageMode;
  capability?: GeminiChatCapability;
  imageBase64?: string;
  imageMimeType?: string;
  attachmentBase64?: string;
  attachmentMimeType?: string;
  onDelta: (chunk: string) => void;
  onThought?: (thought: string) => void;
  onSources?: (sources: GroundingSource[]) => void;
}): Promise<StreamChatResult> {
  const res = await fetch("/api/chat/stream", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      history: params.history,
      message: params.message,
      languageMode: params.languageMode,
      capability: params.capability || "FAST_CHAT",
      imageBase64: params.imageBase64,
      imageMimeType: params.imageMimeType,
      attachmentBase64: params.attachmentBase64,
      attachmentMimeType: params.attachmentMimeType,
    }),
  });

  if (!res.ok) {
    const errBody = (await res.json().catch(() => ({}))) as { error?: string };
    throw new Error(errBody.error || `Chat request failed (${res.status}).`);
  }

  const reader = res.body?.getReader();
  if (!reader) {
    throw new Error("Browser does not support readable SSE streams.");
  }

  const decoder = new TextDecoder();
  let buffer = "";
  let accumulated = "";
  let accumulatedThought = "";
  const sourceMap = new Map<string, GroundingSource>();

  while (true) {
    const { value, done } = await reader.read();
    if (done) break;
    buffer += decoder.decode(value, { stream: true });
    const events = buffer.split("\n\n");
    buffer = events.pop() || "";

    for (const evt of events) {
      const line = evt
        .split("\n")
        .find((l) => l.startsWith("data: "));
      if (!line) continue;
      const jsonStr = line.slice(6).trim();
      if (!jsonStr) continue;
      const parsed = JSON.parse(jsonStr) as {
        delta?: string;
        thoughtDelta?: string;
        sources?: GroundingSource[];
        done?: boolean;
        error?: string;
      };
      if (parsed.error) {
        throw new Error(parsed.error);
      }
      if (parsed.thoughtDelta) {
        accumulatedThought += parsed.thoughtDelta;
        params.onThought?.(accumulatedThought);
      }
      if (parsed.delta) {
        accumulated += parsed.delta;
        params.onDelta(accumulated);
      }
      if (Array.isArray(parsed.sources) && parsed.sources.length > 0) {
        for (const s of parsed.sources) {
          sourceMap.set(s.uri, s);
        }
        params.onSources?.(Array.from(sourceMap.values()));
      }
    }
  }

  return {
    text: accumulated,
    thoughtSummary: accumulatedThought.trim(),
    sources: Array.from(sourceMap.values()),
  };
}

export async function generateImage(params: {
  prompt: string;
  stylePreset: string;
  aspectRatio: string;
  usePro: boolean;
  referenceImageBase64?: string;
  referenceMimeType?: string;
}): Promise<{ imageBase64: string; mimeType: string; model: string; promptUsed: string }> {
  return postJson("/api/image/generate", params);
}

export async function editPhoto(params: {
  imageBase64: string;
  mimeType: string;
  instruction: string;
}): Promise<{ imageBase64: string; mimeType: string; model: string }> {
  return postJson("/api/photo/edit", params);
}

export async function generateVideoStoryboard(params: {
  prompt: string;
  mode: string;
  aspectRatio: string;
  environmentStyle: string;
  dialogueLanguage: string;
}): Promise<VideoProductionPlan> {
  return postJson("/api/video/storyboard", params);
}

export async function renderVideoWithProvider(params: {
  provider: "veo" | "kling" | "runway";
  prompt: string;
  aspectRatio: string;
  mode: string;
  imageBase64?: string;
  imageMimeType?: string;
}): Promise<RemoteMediaResult> {
  const res = await fetch("/api/video/render", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(params),
  });
  return (await res.json()) as RemoteMediaResult;
}

export async function composeSong(params: {
  prompt: string;
  genre: string;
  mood: string;
  language: string;
  instrumentalOnly: boolean;
  customTitle?: string;
  customLyrics?: string;
  styleTags?: string;
}): Promise<SongComposition> {
  return postJson("/api/music/compose", params);
}

export async function draftSongLyrics(params: {
  topic: string;
  styleTags: string;
  language: string;
}): Promise<{ lyrics: string }> {
  return postJson("/api/music/lyrics", params);
}

export async function renderMusicWithLyria(params: {
  prompt: string;
  genre: string;
  mood: string;
  instrumentalOnly: boolean;
}): Promise<RemoteMediaResult> {
  const res = await fetch("/api/music/render", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(params),
  });
  return (await res.json()) as RemoteMediaResult;
}

export async function generateVideoEditPlan(params: {
  videoDescription: string;
  targetMood: string;
}): Promise<VideoEditPlan> {
  return postJson("/api/video/edit-plan", params);
}
