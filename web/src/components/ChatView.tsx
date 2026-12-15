import React, { useEffect, useRef, useState } from "react";
import {
  BookmarkPlus,
  Brain,
  Code2,
  Copy,
  Download,
  ExternalLink,
  FileText,
  Globe,
  History,
  ImagePlus,
  Mic,
  MicOff,
  Paperclip,
  Plus,
  Search,
  Send,
  Sparkles,
  Trash2,
  Volume2,
  VolumeX,
  X,
} from "lucide-react";
import { generateImage, streamHausaChat } from "../services/api";
import {
  appendThreadMessage,
  createOrGetThread,
  listChatThreads,
  loadThreadMessages,
  recordDownload,
  removeChatThread,
  saveProject,
} from "../services/storage";
import {
  ChatMessageDoc,
  ChatThread,
  GeminiChatCapability,
  GroundingSource,
  LanguageMode,
  UserProfile,
} from "../types/studio";
import {
  downloadBase64Media,
  downloadPdfDocument,
  EncodedAttachment,
  EncodedImage,
  fileToAttachmentBase64,
  fileToResizedBase64,
  formatBytes,
  formatRelativeDate,
  shareOrCopyText,
} from "../utils/media";
import { ChipGroup, ErrorNotice, GlassCard, SectionHeader } from "./StudioUi";

interface SpeechRecognitionAlternativeLike {
  transcript: string;
}

interface SpeechRecognitionResultLike {
  0: SpeechRecognitionAlternativeLike;
  isFinal: boolean;
}

interface SpeechRecognitionEventLike {
  results: ArrayLike<SpeechRecognitionResultLike>;
}

interface SpeechRecognitionLike {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  onresult: ((ev: SpeechRecognitionEventLike) => void) | null;
  onerror: ((ev: { error: string }) => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
}

interface CapabilityMeta {
  id: GeminiChatCapability;
  label: string;
  badge: string;
  description: string;
  icon: React.ComponentType<{ className?: string }>;
}

const CAPABILITIES: CapabilityMeta[] = [
  {
    id: "FAST_CHAT",
    label: "Smart Chat",
    badge: "Hausa + Vision",
    description: "Fast bilingual Hausa/English chat, vision & multimodal files",
    icon: Sparkles,
  },
  {
    id: "DEEP_THINKING",
    label: "Deep Think",
    badge: "Reasoning",
    description: "Step-by-step Gemini deep thinking for complex problems",
    icon: Brain,
  },
  {
    id: "WEB_SEARCH",
    label: "Web Search",
    badge: "Google Search",
    description: "Live answers grounded with clickable Google Search citations",
    icon: Search,
  },
  {
    id: "URL_CONTEXT",
    label: "URL Reader",
    badge: "Web Links",
    description: "Paste any URL for Gemini to read and summarize directly",
    icon: Globe,
  },
  {
    id: "CODE_EXECUTION",
    label: "Code & Math",
    badge: "Python Sandbox",
    description: "Write and run Python calculations & data analysis live",
    icon: Code2,
  },
  {
    id: "CREATE_IMAGE",
    label: "Create Image",
    badge: "Nano Banana",
    description: "Generate photorealistic images & portraits right in chat",
    icon: ImagePlus,
  },
  {
    id: "GENERATE_PDF",
    label: "Generate PDF",
    badge: "PDF Studio",
    description: "Draft a structured report or story and download a .pdf file",
    icon: FileText,
  },
];

const STARTERS: Array<{ capability: GeminiChatCapability; text: string }> = [
  {
    capability: "FAST_CHAT",
    text: "Rubuta mini gajeren labari na soyayya da jarumtaka a tsohon birnin Kano.",
  },
  {
    capability: "GENERATE_PDF",
    text: "Create a complete Hausa & English film production proposal PDF for a cultural drama in Kano.",
  },
  {
    capability: "CREATE_IMAGE",
    text: "Cinematic portrait of a Hausa royal Durbar horsemen procession in Kano at sunset, ultra realistic photography",
  },
  {
    capability: "WEB_SEARCH",
    text: "What are the latest African creative tech and AI cinema news updates?",
  },
];

export function ChatView({
  user,
  defaultLanguage,
  autoSpeakReplies,
  onProjectSaved,
  onToast,
}: {
  user: UserProfile;
  defaultLanguage: LanguageMode;
  autoSpeakReplies: boolean;
  onProjectSaved: () => void;
  onToast: (msg: string) => void;
}) {
  const [languageMode, setLanguageMode] = useState<LanguageMode>(defaultLanguage);
  const [capability, setCapability] = useState<GeminiChatCapability>("FAST_CHAT");
  const [threads, setThreads] = useState<ChatThread[]>([]);
  const [activeThread, setActiveThread] = useState<ChatThread | null>(null);
  const [messages, setMessages] = useState<ChatMessageDoc[]>([]);
  const [streamingText, setStreamingText] = useState("");
  const [streamingThought, setStreamingThought] = useState("");
  const [expandedThoughts, setExpandedThoughts] = useState<Record<string, boolean>>({});
  const [sending, setSending] = useState(false);
  const [inputText, setInputText] = useState("");
  const [attachedImage, setAttachedImage] = useState<EncodedImage | null>(null);
  const [attachedFile, setAttachedFile] = useState<EncodedAttachment | null>(null);
  const [showHistoryDrawer, setShowHistoryDrawer] = useState(false);
  const [listening, setListening] = useState(false);
  const [speakingId, setSpeakingId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const imageInputRef = useRef<HTMLInputElement | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const recognitionRef = useRef<SpeechRecognitionLike | null>(null);
  const endRef = useRef<HTMLDivElement | null>(null);

  const activeCapMeta = CAPABILITIES.find((c) => c.id === capability) || CAPABILITIES[0];

  useEffect(() => {
    void refreshThreads();
    return () => {
      recognitionRef.current?.stop();
      if (typeof window !== "undefined" && "speechSynthesis" in window) {
        window.speechSynthesis.cancel();
      }
    };
  }, [user.userId]);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [messages.length, streamingText, streamingThought]);

  async function refreshThreads() {
    const list = await listChatThreads(user);
    setThreads(list);
    if (!activeThread && list.length > 0) {
      await selectThread(list[0]);
    }
  }

  async function selectThread(t: ChatThread) {
    setActiveThread(t);
    setLanguageMode(t.languageMode);
    const msgs = await loadThreadMessages(user, t.id);
    setMessages(msgs);
    setShowHistoryDrawer(false);
  }

  function startNewChat() {
    setActiveThread(null);
    setMessages([]);
    setStreamingText("");
    setStreamingThought("");
    setShowHistoryDrawer(false);
  }

  async function handleDeleteThread(threadId: string) {
    await removeChatThread(user, threadId);
    if (activeThread?.id === threadId) {
      setActiveThread(null);
      setMessages([]);
    }
    const updated = await listChatThreads(user);
    setThreads(updated);
  }

  function speakText(text: string, id: string) {
    if (typeof window === "undefined" || !("speechSynthesis" in window)) {
      onToast("Speech synthesis is not supported in this browser.");
      return;
    }
    if (speakingId === id) {
      window.speechSynthesis.cancel();
      setSpeakingId(null);
      return;
    }
    window.speechSynthesis.cancel();
    const utter = new SpeechSynthesisUtterance(text);
    utter.lang = languageMode === "HAUSA" ? "ha-NG" : "en-US";
    utter.onend = () => setSpeakingId(null);
    utter.onerror = () => setSpeakingId(null);
    setSpeakingId(id);
    window.speechSynthesis.speak(utter);
  }

  function toggleVoiceMic() {
    const w = window as unknown as {
      SpeechRecognition?: new () => SpeechRecognitionLike;
      webkitSpeechRecognition?: new () => SpeechRecognitionLike;
    };
    const SpeechRec = w.SpeechRecognition || w.webkitSpeechRecognition;
    if (!SpeechRec) {
      setError("Voice microphone dictation (Web Speech API) is supported in Chrome, Edge, and Android browsers.");
      return;
    }
    if (listening) {
      recognitionRef.current?.stop();
      setListening(false);
      return;
    }
    const rec = new SpeechRec();
    rec.lang = languageMode === "HAUSA" ? "ha-NG" : "en-US";
    rec.interimResults = false;
    rec.maxAlternatives = 1;
    rec.onresult = (ev) => {
      const transcript = ev.results?.[0]?.[0]?.transcript || "";
      if (transcript) {
        setInputText((prev) => (prev ? `${prev} ${transcript}` : transcript));
      }
    };
    rec.onerror = (ev) => {
      setError(`Voice recognition error: ${ev.error}`);
      setListening(false);
    };
    rec.onend = () => setListening(false);
    recognitionRef.current = rec;
    setListening(true);
    rec.start();
  }

  async function handlePickImage(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const encoded = await fileToResizedBase64(file, 1024);
      setAttachedImage(encoded);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not attach image.");
    }
    e.target.value = "";
  }

  async function handlePickAttachment(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      if (file.type.startsWith("image/")) {
        const encoded = await fileToResizedBase64(file, 1024);
        setAttachedImage(encoded);
      } else {
        const encoded = await fileToAttachmentBase64(file);
        setAttachedFile(encoded);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not attach file.");
    }
    e.target.value = "";
  }

  async function exportToPdfAndLog(title: string, bodyText: string, fileBase: string) {
    const cleanFile = `${fileBase.replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 48) || "HausaAI_Doc"}_${Date.now()}.pdf`;
    const sizeBytes = downloadPdfDocument(title, bodyText, cleanFile);
    await recordDownload(user, {
      fileName: cleanFile,
      mediaType: "SCRIPT",
      provider: "Gemini PDF Studio",
      sizeBytes,
    });
    onToast(`Downloaded PDF (${formatBytes(sizeBytes)})`);
  }

  async function exportFullChatPdf() {
    if (messages.length === 0) return;
    const fullBody = messages
      .map((m) => `${m.role === "USER" ? "CREATOR" : "HAUSA AI"}:\n${m.text}`)
      .join("\n\n----------------------------------------\n\n");
    await exportToPdfAndLog(
      activeThread?.title || "Hausa AI Conversation Export",
      fullBody,
      activeThread?.title || "HausaAI_Chat_Export"
    );
  }

  async function handleDownloadGeneratedImage(dataUrl: string, promptHint: string) {
    const [meta, b64] = dataUrl.split(",");
    const mimeMatch = meta?.match(/^data:([^;]+)/);
    const mime = mimeMatch?.[1] || "image/png";
    const fileName = `HausaAI_Chat_${Date.now()}.png`;
    const bytes = downloadBase64Media(b64 || "", mime, fileName);
    await recordDownload(user, {
      fileName,
      mediaType: "IMAGE",
      provider: "Nano Banana Image Studio",
      sizeBytes: bytes,
    });
    onToast(`Downloaded image for "${promptHint.slice(0, 32)}"`);
  }

  async function handleSend(customPrompt?: string, overrideCap?: GeminiChatCapability) {
    const activeCap = overrideCap || capability;
    const prompt = (customPrompt ?? inputText).trim();
    if ((!prompt && !attachedImage && !attachedFile) || sending) return;

    setError(null);
    setSending(true);
    setInputText("");
    const currentImage = attachedImage;
    const currentFile = attachedFile;
    setAttachedImage(null);
    setAttachedFile(null);

    try {
      let thread = activeThread;
      if (!thread) {
        thread = await createOrGetThread(user, prompt || currentFile?.fileName || "Media Analysis", languageMode);
      }

      const historySnapshot = messages.map((m) => ({ role: m.role, text: m.text }));
      const displayPrompt = currentFile
        ? `${prompt || "Analyze this attached document/media."}\n[Attached: ${currentFile.fileName}]`
        : prompt || "Analyze this photo in Hausa and English.";

      const userAppend = await appendThreadMessage(
        user,
        thread,
        "USER",
        displayPrompt,
        Boolean(currentImage || currentFile),
        currentImage?.dataUrl
      );
      thread = userAppend.updatedThread;
      setActiveThread(thread);
      const userMsgWithMeta: ChatMessageDoc = {
        ...userAppend.message,
        attachmentName: currentFile?.fileName,
      };
      setMessages((prev) => [...prev, userMsgWithMeta]);

      if (activeCap === "CREATE_IMAGE") {
        setStreamingText("Creating image with Gemini Nano Banana Studio...");
        setStreamingThought("");
        const imgResult = await generateImage({
          prompt: prompt || "Cinematic Hausa cultural scene in Northern Nigeria",
          stylePreset: "Hausa AI Chat Studio",
          aspectRatio: "1:1",
          usePro: false,
          referenceImageBase64: currentImage?.base64,
          referenceMimeType: currentImage?.mimeType,
        });
        const generatedDataUrl = `data:${imgResult.mimeType};base64,${imgResult.imageBase64}`;
        const replySummary = `Generated studio image (${imgResult.model}) for:\n"${prompt || imgResult.promptUsed}"`;
        const modelAppend = await appendThreadMessage(
          user,
          thread,
          "MODEL",
          replySummary,
          true
        );
        const enrichedModelMsg: ChatMessageDoc = {
          ...modelAppend.message,
          generatedImageDataUrl: generatedDataUrl,
        };
        setActiveThread(modelAppend.updatedThread);
        setMessages((prev) => [...prev, enrichedModelMsg]);
        setStreamingText("");
        await refreshThreads();
        return;
      }

      setStreamingText("");
      setStreamingThought("");
      let liveSources: GroundingSource[] = [];
      const streamResult = await streamHausaChat({
        history: historySnapshot,
        message: prompt || `Analyze attached file: ${currentFile?.fileName || "media"}`,
        languageMode,
        capability: activeCap,
        imageBase64: currentImage?.base64,
        imageMimeType: currentImage?.mimeType,
        attachmentBase64: currentFile?.base64,
        attachmentMimeType: currentFile?.mimeType,
        onDelta: (acc) => setStreamingText(acc),
        onThought: (thought) => setStreamingThought(thought),
        onSources: (srcs) => {
          liveSources = srcs;
        },
      });

      const finalReply = streamResult.text.trim() || "Na gode, ban samu amsa ba. Don Allah sake gwadawa.";
      const modelAppend = await appendThreadMessage(
        user,
        thread,
        "MODEL",
        finalReply,
        false
      );
      const enrichedModelMsg: ChatMessageDoc = {
        ...modelAppend.message,
        thoughtSummary: streamResult.thoughtSummary || undefined,
        sources: streamResult.sources.length > 0 ? streamResult.sources : liveSources.length > 0 ? liveSources : undefined,
        pdfReady: activeCap === "GENERATE_PDF",
      };
      setActiveThread(modelAppend.updatedThread);
      setMessages((prev) => [...prev, enrichedModelMsg]);
      setStreamingText("");
      setStreamingThought("");
      await refreshThreads();

      if (autoSpeakReplies) {
        speakText(finalReply, modelAppend.message.id);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to get response from Gemini.");
      setStreamingText("");
      setStreamingThought("");
    } finally {
      setSending(false);
    }
  }

  async function handleSaveMessageOrChatProject(promptText?: string, replyText?: string, isImage = false) {
    if (replyText) {
      await saveProject(user, {
        title: replyText.split("\n")[0]?.slice(0, 48) || "Hausa AI Output",
        category: isImage ? "IMAGE" : "CHAT",
        prompt: promptText || "",
        outputSummary: replyText,
        provider: isImage ? "Nano Banana Image Studio" : `Gemini (${activeCapMeta.label})`,
        language: languageMode,
      });
      onProjectSaved();
      onToast("Saved to My Projects.");
      return;
    }
    if (messages.length === 0) return;
    const summary = messages
      .map((m) => `${m.role === "USER" ? "Creator" : "Hausa AI"}: ${m.text}`)
      .join("\n\n");
    await saveProject(user, {
      title: activeThread?.title || "Hausa AI Conversation",
      category: "CHAT",
      prompt: messages[0]?.text || "",
      outputSummary: summary,
      provider: "Gemini Chat",
      language: languageMode,
    });
    onProjectSaved();
    onToast("Saved conversation to My Projects.");
  }

  return (
    <div className="space-y-4">
      <SectionHeader
        eyebrow="Hausa & English Gemini Studio"
        title="AI Chat, PDF & Vision Studio"
        subtitle="All Gemini AI capabilities: Deep Reasoning, Google Search, URL Reader, Code Sandbox, Image Creation & PDF Generation."
        action={
          <div className="flex flex-wrap gap-2">
            {messages.length > 0 && (
              <button
                type="button"
                onClick={exportFullChatPdf}
                className="inline-flex min-h-[42px] items-center gap-1.5 rounded-xl border border-pink-500/40 bg-pink-500/15 px-3.5 py-2 text-xs font-semibold text-pink-200 hover:bg-pink-500/25"
              >
                <FileText className="h-4 w-4 text-pink-400" />
                Export Chat PDF
              </button>
            )}
            <button
              type="button"
              onClick={() => setShowHistoryDrawer((v) => !v)}
              className="inline-flex min-h-[42px] items-center gap-2 rounded-xl border border-[#2B3766] bg-[#131B38]/80 px-3.5 py-2 text-xs font-semibold text-white hover:border-[#9353FF]"
            >
              <History className="h-4 w-4 text-[#38BDF8]" />
              History ({threads.length})
            </button>
            <button
              type="button"
              onClick={startNewChat}
              className="inline-flex min-h-[42px] items-center gap-1.5 rounded-xl bg-[#9353FF]/25 border border-[#9353FF]/50 px-3.5 py-2 text-xs font-semibold text-white hover:bg-[#9353FF]/40"
            >
              <Plus className="h-4 w-4" />
              New Chat
            </button>
            {messages.length > 0 && (
              <button
                type="button"
                onClick={() => handleSaveMessageOrChatProject()}
                className="inline-flex min-h-[42px] items-center gap-1.5 rounded-xl border border-[#38BDF8]/40 bg-[#38BDF8]/15 px-3.5 py-2 text-xs font-semibold text-[#38BDF8] hover:bg-[#38BDF8]/25"
              >
                <BookmarkPlus className="h-4 w-4" />
                Save Project
              </button>
            )}
          </div>
        }
      />

      <ChipGroup
        value={languageMode}
        onChange={setLanguageMode}
        options={[
          { value: "BILINGUAL", label: "Hausa + English (Bilingual)" },
          { value: "HAUSA", label: "Hausa Zalla" },
          { value: "ENGLISH", label: "English" },
        ]}
      />

      {/* Gemini Capabilities Selector */}
      <div className="space-y-1.5">
        <div className="flex flex-wrap gap-2">
          {CAPABILITIES.map((cap) => {
            const Icon = cap.icon;
            const selected = capability === cap.id;
            return (
              <button
                key={cap.id}
                type="button"
                onClick={() => setCapability(cap.id)}
                className={`inline-flex min-h-[40px] items-center gap-2 rounded-xl border px-3 py-1.5 text-xs font-semibold transition ${
                  selected
                    ? "border-[#38BDF8] bg-[#38BDF8]/20 text-white shadow-[0_0_16px_rgba(56,189,248,0.28)]"
                    : "border-[#2B3766] bg-[#131B38]/70 text-[#A5B4D4] hover:border-[#9353FF] hover:text-white"
                }`}
              >
                <Icon className={`h-3.5 w-3.5 ${selected ? "text-[#38BDF8]" : "text-[#9353FF]"}`} />
                <span>{cap.label}</span>
              </button>
            );
          })}
        </div>
        <p className="text-xs text-[#9AB0DC]">
          <span className="font-semibold text-[#38BDF8]">{activeCapMeta.badge}:</span>{" "}
          {activeCapMeta.description}
        </p>
      </div>

      {error && <ErrorNotice message={error} onDismiss={() => setError(null)} />}

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-12">
        {(showHistoryDrawer || threads.length > 0) && (
          <GlassCard
            className={`${
              showHistoryDrawer ? "block" : "hidden lg:block"
            } p-4 lg:col-span-4 xl:col-span-3`}
          >
            <div className="mb-3 flex items-center justify-between">
              <h3 className="font-display text-sm font-bold text-white">Conversations</h3>
              <button
                type="button"
                onClick={() => setShowHistoryDrawer(false)}
                className="rounded-lg p-1 text-[#A5B4D4] lg:hidden"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <div className="max-h-[420px] space-y-2 overflow-y-auto pr-1">
              {threads.length === 0 ? (
                <p className="text-xs text-[#7E8DB5]">No saved chats yet.</p>
              ) : (
                threads.map((t) => {
                  const selected = activeThread?.id === t.id;
                  return (
                    <div
                      key={t.id}
                      className={`flex items-start justify-between gap-2 rounded-2xl border p-3 transition ${
                        selected
                          ? "border-[#9353FF]/60 bg-[#9353FF]/15"
                          : "border-[#2B3766]/60 bg-[#06070E]/60 hover:border-[#9353FF]/40"
                      }`}
                    >
                      <button
                        type="button"
                        onClick={() => selectThread(t)}
                        className="flex-1 text-left"
                      >
                        <p className="line-clamp-1 text-xs font-bold text-white">{t.title}</p>
                        <p className="mt-0.5 line-clamp-1 text-[11px] text-[#A5B4D4]">
                          {t.lastMessagePreview || "Empty thread"}
                        </p>
                        <p className="mt-1 text-[10px] text-[#7E8DB5]">
                          {t.messageCount} msgs • {formatRelativeDate(t.updatedAtMs)}
                        </p>
                      </button>
                      <button
                        type="button"
                        onClick={() => handleDeleteThread(t.id)}
                        aria-label="Delete thread"
                        className="rounded-lg p-1.5 text-[#7E8DB5] hover:bg-rose-500/20 hover:text-rose-300"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  );
                })
              )}
            </div>
          </GlassCard>
        )}

        {/* Chat Stage */}
        <GlassCard
          highlight
          className={`flex min-h-[540px] flex-col p-4 sm:p-5 ${
            threads.length > 0 || showHistoryDrawer ? "lg:col-span-8 xl:col-span-9" : "lg:col-span-12"
          }`}
        >
          <div className="flex-1 space-y-4 overflow-y-auto pr-1 pb-4" style={{ maxHeight: "56vh" }}>
            {messages.length === 0 && !streamingText ? (
              <div className="flex h-full flex-col items-center justify-center py-8 text-center">
                <p className="font-display text-lg font-bold text-white">
                  Sannu! All Gemini AI Studio Capabilities Ready
                </p>
                <p className="mt-1 max-w-lg text-xs text-[#A5B4D4]">
                  Switch capabilities above to chat, research via Google Search, run Python code, read PDFs/URLs, create images, or generate downloadable PDF documents.
                </p>
                <div className="mt-5 grid w-full max-w-2xl grid-cols-1 gap-2.5 sm:grid-cols-2">
                  {STARTERS.map((s) => {
                    const meta = CAPABILITIES.find((c) => c.id === s.capability)!;
                    const Icon = meta.icon;
                    return (
                      <button
                        key={s.text}
                        type="button"
                        onClick={() => {
                          setCapability(s.capability);
                          void handleSend(s.text, s.capability);
                        }}
                        className="rounded-2xl border border-[#2B3766] bg-[#131B38]/60 p-3 text-left transition hover:border-[#9353FF] hover:bg-[#9353FF]/15"
                      >
                        <div className="mb-1 flex items-center gap-1.5 text-[11px] font-bold text-[#38BDF8]">
                          <Icon className="h-3.5 w-3.5" />
                          <span>{meta.label}</span>
                        </div>
                        <p className="text-xs text-[#D0DBFF]">{s.text}</p>
                      </button>
                    );
                  })}
                </div>
              </div>
            ) : (
              <>
                {messages.map((msg, idx) => {
                  const isUser = msg.role === "USER";
                  const prevPrompt = idx > 0 ? messages[idx - 1]?.text : msg.text;
                  const thoughtExpanded = Boolean(expandedThoughts[msg.id]);
                  const titleSuggestion =
                    msg.text.split("\n").find((l) => l.trim().length > 0)?.slice(0, 64) ||
                    "Hausa AI Document";

                  return (
                    <div
                      key={msg.id}
                      className={`flex flex-col ${isUser ? "items-end" : "items-start"}`}
                    >
                      <div
                        className={`max-w-[92%] rounded-2xl px-4 py-3 text-sm leading-relaxed sm:max-w-[80%] ${
                          isUser
                            ? "bg-gradient-to-r from-[#9353FF] to-[#6E36E8] text-white"
                            : "border border-[#2B3766] bg-[#131B38]/85 text-[#F3F6FF]"
                        }`}
                      >
                        {msg.thoughtSummary && (
                          <div className="mb-2">
                            <button
                              type="button"
                              onClick={() =>
                                setExpandedThoughts((p) => ({ ...p, [msg.id]: !p[msg.id] }))
                              }
                              className="inline-flex items-center gap-1 text-[11px] font-semibold text-[#C4B5FD] hover:text-white"
                            >
                              <Brain className="h-3.5 w-3.5" />
                              {thoughtExpanded ? "Hide Gemini reasoning" : "View Gemini reasoning"}
                            </button>
                            {thoughtExpanded && (
                              <div className="mt-1.5 rounded-xl border border-[#2B3766] bg-[#06070E]/75 p-2.5 text-xs whitespace-pre-wrap text-[#A5B4D4]">
                                {msg.thoughtSummary}
                              </div>
                            )}
                          </div>
                        )}

                        {msg.imagePreviewDataUrl && (
                          <img
                            src={msg.imagePreviewDataUrl}
                            alt="Uploaded visual context"
                            className="mb-2 max-h-48 rounded-xl object-cover"
                          />
                        )}

                        {msg.generatedImageDataUrl && (
                          <div className="mb-2.5 space-y-2">
                            <img
                              src={msg.generatedImageDataUrl}
                              alt="Generated AI studio visual"
                              className="max-h-80 w-full rounded-xl object-cover"
                            />
                            <div className="flex flex-wrap gap-2">
                              <button
                                type="button"
                                onClick={() =>
                                  handleDownloadGeneratedImage(msg.generatedImageDataUrl!, prevPrompt)
                                }
                                className="inline-flex items-center gap-1.5 rounded-lg border border-[#38BDF8]/40 bg-[#38BDF8]/15 px-3 py-1.5 text-xs font-semibold text-[#38BDF8] hover:bg-[#38BDF8]/25"
                              >
                                <Download className="h-3.5 w-3.5" />
                                Download PNG
                              </button>
                              <button
                                type="button"
                                onClick={() =>
                                  handleSaveMessageOrChatProject(prevPrompt, msg.text, true)
                                }
                                className="inline-flex items-center gap-1.5 rounded-lg border border-[#9353FF]/40 bg-[#9353FF]/15 px-3 py-1.5 text-xs font-semibold text-[#C4B5FD] hover:bg-[#9353FF]/25"
                              >
                                <BookmarkPlus className="h-3.5 w-3.5" />
                                Save Project
                              </button>
                            </div>
                          </div>
                        )}

                        <div className="whitespace-pre-wrap">{msg.text}</div>

                        {msg.sources && msg.sources.length > 0 && (
                          <div className="mt-3 space-y-1.5 border-t border-white/10 pt-2.5">
                            <p className="text-[11px] font-bold text-[#38BDF8]">
                              Google Search Sources:
                            </p>
                            <div className="flex flex-wrap gap-1.5">
                              {msg.sources.slice(0, 6).map((src) => (
                                <a
                                  key={src.uri}
                                  href={src.uri}
                                  target="_blank"
                                  rel="noopener noreferrer"
                                  className="inline-flex max-w-full items-center gap-1.5 rounded-lg border border-[#2B3766] bg-[#06070E]/75 px-2.5 py-1 text-[11px] text-[#C4B5FD] hover:border-[#38BDF8] hover:text-white"
                                >
                                  <ExternalLink className="h-3 w-3 shrink-0 text-[#38BDF8]" />
                                  <span className="truncate">{src.title}</span>
                                </a>
                              ))}
                            </div>
                          </div>
                        )}

                        {!isUser && msg.pdfReady && (
                          <div className="mt-3 flex flex-wrap items-center justify-between gap-2 rounded-xl border border-pink-500/40 bg-[#06070E]/75 px-3 py-2">
                            <div className="flex items-center gap-2 text-xs font-semibold text-white">
                              <FileText className="h-4 w-4 text-pink-400" />
                              <span>PDF Document Ready</span>
                            </div>
                            <button
                              type="button"
                              onClick={() => exportToPdfAndLog(titleSuggestion, msg.text, titleSuggestion)}
                              className="inline-flex items-center gap-1.5 rounded-lg bg-gradient-to-r from-[#9353FF] to-[#38BDF8] px-3 py-1.5 text-xs font-bold text-white hover:brightness-110"
                            >
                              <Download className="h-3.5 w-3.5" />
                              Download PDF
                            </button>
                          </div>
                        )}

                        {!isUser && (
                          <div className="mt-2.5 flex flex-wrap items-center gap-2 border-t border-white/10 pt-2">
                            <button
                              type="button"
                              onClick={() => speakText(msg.text, msg.id)}
                              className="inline-flex items-center gap-1 rounded-lg px-2 py-1 text-[11px] font-semibold text-[#38BDF8] hover:bg-white/10"
                            >
                              {speakingId === msg.id ? (
                                <>
                                  <VolumeX className="h-3.5 w-3.5" /> Stop
                                </>
                              ) : (
                                <>
                                  <Volume2 className="h-3.5 w-3.5" /> Listen
                                </>
                              )}
                            </button>
                            <button
                              type="button"
                              onClick={() => exportToPdfAndLog(titleSuggestion, msg.text, titleSuggestion)}
                              className="inline-flex items-center gap-1 rounded-lg px-2 py-1 text-[11px] font-semibold text-pink-300 hover:bg-white/10"
                            >
                              <FileText className="h-3.5 w-3.5" /> PDF
                            </button>
                            <button
                              type="button"
                              onClick={() => handleSaveMessageOrChatProject(prevPrompt, msg.text)}
                              className="inline-flex items-center gap-1 rounded-lg px-2 py-1 text-[11px] font-semibold text-[#C4B5FD] hover:bg-white/10"
                            >
                              <BookmarkPlus className="h-3.5 w-3.5" /> Save
                            </button>
                            <button
                              type="button"
                              onClick={async () => {
                                await shareOrCopyText("Hausa AI Reply", msg.text);
                                onToast("Copied reply to clipboard.");
                              }}
                              className="inline-flex items-center gap-1 rounded-lg px-2 py-1 text-[11px] font-semibold text-[#A5B4D4] hover:bg-white/10 hover:text-white"
                            >
                              <Copy className="h-3.5 w-3.5" /> Copy
                            </button>
                          </div>
                        )}
                      </div>
                    </div>
                  );
                })}
                {(streamingText || streamingThought) && (
                  <div className="flex flex-col items-start">
                    <div className="max-w-[92%] rounded-2xl border border-[#9353FF]/45 bg-[#131B38]/90 px-4 py-3 text-sm leading-relaxed whitespace-pre-wrap text-[#F3F6FF] sm:max-w-[80%]">
                      {streamingThought && (
                        <div className="mb-2 rounded-xl border border-[#2B3766] bg-[#06070E]/65 p-2 text-xs text-[#A5B4D4]">
                          Thinking: {streamingThought.slice(-260)}
                        </div>
                      )}
                      {streamingText}
                      <span className="ml-1 inline-block h-4 w-1.5 animate-pulse bg-[#38BDF8]" />
                    </div>
                  </div>
                )}
              </>
            )}
            <div ref={endRef} />
          </div>

          {/* Image or File Attachment Previews */}
          {(attachedImage || attachedFile) && (
            <div className="mb-3 space-y-2">
              {attachedImage && (
                <div className="flex items-center gap-3 rounded-2xl border border-[#38BDF8]/40 bg-[#06070E]/80 p-2.5">
                  <img
                    src={attachedImage.dataUrl}
                    alt="Attached preview"
                    className="h-12 w-12 rounded-xl object-cover"
                  />
                  <span className="flex-1 truncate text-xs text-[#D0DBFF]">
                    {attachedImage.fileName}
                  </span>
                  <button
                    type="button"
                    onClick={() => setAttachedImage(null)}
                    aria-label="Remove image attachment"
                    className="rounded-lg p-1.5 text-[#A5B4D4] hover:text-white"
                  >
                    <X className="h-4 w-4" />
                  </button>
                </div>
              )}
              {attachedFile && (
                <div className="flex items-center gap-3 rounded-2xl border border-[#9353FF]/40 bg-[#06070E]/80 p-2.5">
                  <Paperclip className="h-5 w-5 shrink-0 text-[#38BDF8]" />
                  <span className="flex-1 truncate text-xs text-[#D0DBFF]">
                    {attachedFile.fileName} ({formatBytes(attachedFile.sizeBytes)})
                  </span>
                  <button
                    type="button"
                    onClick={() => setAttachedFile(null)}
                    aria-label="Remove file attachment"
                    className="rounded-lg p-1.5 text-[#A5B4D4] hover:text-white"
                  >
                    <X className="h-4 w-4" />
                  </button>
                </div>
              )}
            </div>
          )}

          {/* Composer Bar */}
          <form
            onSubmit={(e) => {
              e.preventDefault();
              void handleSend();
            }}
            className="flex items-end gap-2 border-t border-[#2B3766]/70 pt-3"
          >
            <input
              ref={imageInputRef}
              type="file"
              accept="image/*"
              onChange={handlePickImage}
              className="hidden"
            />
            <input
              ref={fileInputRef}
              type="file"
              accept="application/pdf,audio/*,text/*,image/*"
              onChange={handlePickAttachment}
              className="hidden"
            />
            <button
              type="button"
              onClick={() => imageInputRef.current?.click()}
              title="Attach image for Gemini Vision or Reference"
              aria-label="Attach photo"
              className="flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl border border-[#2B3766] bg-[#131B38] text-[#A5B4D4] hover:border-[#38BDF8] hover:text-white"
            >
              <ImagePlus className="h-5 w-5" />
            </button>
            <button
              type="button"
              onClick={() => fileInputRef.current?.click()}
              title="Attach PDF, Audio, or Text document"
              aria-label="Attach PDF or audio file"
              className="flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl border border-[#2B3766] bg-[#131B38] text-[#C4B5FD] hover:border-[#9353FF] hover:text-white"
            >
              <Paperclip className="h-5 w-5" />
            </button>
            <button
              type="button"
              onClick={toggleVoiceMic}
              title="Voice input (Web Speech API)"
              aria-label="Toggle voice microphone"
              className={`flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl border transition ${
                listening
                  ? "border-rose-400 bg-rose-500/25 text-rose-200 animate-pulse"
                  : "border-[#2B3766] bg-[#131B38] text-[#A5B4D4] hover:border-[#9353FF] hover:text-white"
              }`}
            >
              {listening ? <MicOff className="h-5 w-5" /> : <Mic className="h-5 w-5" />}
            </button>
            <textarea
              rows={1}
              value={inputText}
              onChange={(e) => setInputText(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === "Enter" && !e.shiftKey) {
                  e.preventDefault();
                  void handleSend();
                }
              }}
              placeholder={
                capability === "CREATE_IMAGE"
                  ? "Describe the image to create..."
                  : capability === "GENERATE_PDF"
                    ? "Describe the PDF report, guide, or story..."
                    : capability === "URL_CONTEXT"
                      ? "Paste a URL and ask Gemini to summarize..."
                      : "Rubuta sako a Hausa ko English..."
              }
              className="min-h-[48px] max-h-32 flex-1 resize-none rounded-2xl border border-[#2B3766] bg-[#06070E]/90 px-4 py-3 text-sm text-white placeholder-[#6D7DA6] focus:border-[#9353FF] focus:outline-none"
            />
            <button
              type="submit"
              disabled={sending || (!inputText.trim() && !attachedImage && !attachedFile)}
              aria-label="Send message"
              className="flex h-12 shrink-0 items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-[#9353FF] to-[#38BDF8] px-4 text-sm font-bold text-white shadow-[0_0_20px_rgba(147,83,255,0.4)] transition hover:brightness-110 disabled:opacity-45"
            >
              <Send className="h-4 w-4" />
              <span className="hidden sm:inline">{sending ? "..." : "Send"}</span>
            </button>
          </form>
        </GlassCard>
      </div>
    </div>
  );
}
