import React, { useEffect, useMemo, useRef, useState } from "react";
import {
  BookmarkPlus,
  Download,
  Edit3,
  Music2,
  Pause,
  Play,
  Radio,
  RefreshCw,
  Sparkles,
  Volume2,
  VolumeX,
  Wand2,
} from "lucide-react";
import {
  composeSong,
  draftSongLyrics,
  generateImage,
  renderMusicWithLyria,
} from "../services/api";
import { recordDownload, saveProject } from "../services/storage";
import {
  ProviderStatusCard,
  RemoteMediaResult,
  SongComposition,
  SunoTrackItem,
  UserProfile,
} from "../types/studio";
import { downloadRemoteMediaUrl, downloadTextFile } from "../utils/media";
import { synthesizeWebTrack } from "../utils/musicSynth";
import {
  ChipGroup,
  ErrorNotice,
  GlassCard,
  ProviderStatusPill,
  SectionHeader,
} from "./StudioUi";

const GENRES = [
  { value: "Traditional Hausa", label: "Traditional Hausa" },
  { value: "Afrobeats", label: "Afrobeats" },
  { value: "Hausa Hip-Hop", label: "Hausa Hip-Hop" },
  { value: "Amapiano Fusion", label: "Amapiano Fusion" },
  { value: "R&B Soul", label: "R&B" },
  { value: "Gospel", label: "Gospel" },
];

const MOODS = [
  { value: "Uplifting", label: "Uplifting" },
  { value: "Royal Celebration", label: "Celebration" },
  { value: "Romantic", label: "Romantic" },
  { value: "High Energy Club", label: "High Energy" },
  { value: "Reflective Storytelling", label: "Storytelling" },
];

const STYLE_PRESETS = [
  "Kalangu Talking Drum",
  "Afrobeats Groove",
  "Amapiano Log Drum",
  "Hausa Hip-Hop",
  "Gospel Choir",
  "Warm Acoustic",
  "808 Trap",
];

const LYRIC_SECTION_TAGS = ["[Intro]", "[Verse 1]", "[Chorus]", "[Verse 2]", "[Bridge]", "[Outro]"];

function formatSec(sec: number): string {
  const clean = Math.max(0, Math.floor(sec));
  const mins = Math.floor(clean / 60);
  const rem = clean % 60;
  return `${mins}:${rem < 10 ? "0" : ""}${rem}`;
}

export function MusicStudioView({
  user,
  providers,
  onProjectSaved,
  onDownloadSaved,
  onToast,
}: {
  user: UserProfile;
  providers: ProviderStatusCard[];
  onProjectSaved: () => void;
  onDownloadSaved: () => void;
  onToast: (msg: string) => void;
}) {
  const [isCustomMode, setIsCustomMode] = useState(false);
  const [prompt, setPrompt] = useState("");
  const [customTitle, setCustomTitle] = useState("");
  const [customLyrics, setCustomLyrics] = useState("");
  const [styleTags, setStyleTags] = useState("Afrobeats, Kalangu Talking Drum, Uplifting");
  const [genre, setGenre] = useState("Traditional Hausa");
  const [mood, setMood] = useState("Uplifting");
  const [language, setLanguage] = useState("Hausa");
  const [instrumentalOnly, setInstrumentalOnly] = useState(false);

  const [tracks, setTracks] = useState<SunoTrackItem[]>([]);
  const [selectedTrackId, setSelectedTrackId] = useState<string | null>(null);
  const [playingTrackId, setPlayingTrackId] = useState<string | null>(null);
  const [isPlaying, setIsPlaying] = useState(false);
  const [currentTime, setCurrentTime] = useState(0);
  const [duration, setDuration] = useState(0);

  const [loading, setLoading] = useState(false);
  const [draftingLyrics, setDraftingLyrics] = useState(false);
  const [lyriaLoading, setLyriaLoading] = useState(false);
  const [lyriaResult, setLyriaResult] = useState<RemoteMediaResult | null>(null);
  const [speaking, setSpeaking] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const audioRef = useRef<HTMLAudioElement | null>(null);
  const createdUrlsRef = useRef<string[]>([]);

  const lyriaCard = providers.find((p) => p.id === "lyria");

  useEffect(() => {
    return () => {
      for (const u of createdUrlsRef.current) {
        URL.revokeObjectURL(u);
      }
      if (typeof window !== "undefined" && "speechSynthesis" in window) {
        window.speechSynthesis.cancel();
      }
    };
  }, []);

  const activeTrack = useMemo(
    () => tracks.find((t) => t.id === selectedTrackId) || tracks[0] || null,
    [tracks, selectedTrackId]
  );

  function toggleStylePreset(tag: string) {
    const existing = styleTags
      .split(",")
      .map((s) => s.trim())
      .filter(Boolean);
    const has = existing.some((s) => s.toLowerCase() === tag.toLowerCase());
    if (has) {
      setStyleTags(existing.filter((s) => s.toLowerCase() !== tag.toLowerCase()).join(", "));
    } else {
      setStyleTags([...existing, tag].join(", "));
    }
  }

  function insertSectionTag(tag: string) {
    setCustomLyrics((prev) =>
      prev.trim() ? `${prev.trimEnd()}\n\n${tag}\n` : `${tag}\n`
    );
  }

  async function handleDraftLyrics() {
    const topic = customTitle.trim() || prompt.trim() || styleTags.trim();
    if (!topic) {
      setError("Enter a song title or topic before generating AI lyrics.");
      return;
    }
    setError(null);
    setDraftingLyrics(true);
    try {
      const res = await draftSongLyrics({ topic, styleTags, language });
      if (res.lyrics) {
        setCustomLyrics(res.lyrics);
        onToast("AI lyrics drafted into Custom Editor.");
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to draft lyrics.");
    } finally {
      setDraftingLyrics(false);
    }
  }

  async function handleCreateSong(e: React.FormEvent) {
    e.preventDefault();
    const effectivePrompt = isCustomMode
      ? [customTitle, styleTags, prompt, customLyrics.slice(0, 240)]
          .filter((v) => v.trim().length > 0)
          .join(" • ")
      : prompt.trim();

    if (!effectivePrompt || loading) {
      setError(
        isCustomMode
          ? "Enter a song title, style tags, or lyrics first."
          : "Describe your song idea first."
      );
      return;
    }

    setError(null);
    setLoading(true);
    try {
      const baseSong: SongComposition = await composeSong({
        prompt: effectivePrompt,
        genre,
        mood,
        language,
        instrumentalOnly,
        customTitle: isCustomMode ? customTitle.trim() : "",
        customLyrics: isCustomMode && !instrumentalOnly ? customLyrics.trim() : "",
        styleTags: styleTags.trim(),
      });

      const altSong: SongComposition = {
        ...baseSong,
        bpm: Math.min(150, Math.max(74, (baseSong.bpm || 104) + 4)),
        productionNotes: `Alternate Mix (v2): Brighter syncopated percussion, lifted octave synth lead & dynamic drop. ${baseSong.productionNotes}`,
      };

      const v1Synth = synthesizeWebTrack(baseSong, 1);
      const v2Synth = synthesizeWebTrack(altSong, 2);
      createdUrlsRef.current.push(v1Synth.audioUrl, v2Synth.audioUrl);

      let coverDataUrl: string | undefined;
      try {
        const imgRes = await generateImage({
          prompt: `Square music album cover art for '${baseSong.title}', style: ${baseSong.styleTags || styleTags}, vibrant neon cyber African aesthetic, clean typography-free artwork`,
          stylePreset: "Music Album Cover",
          aspectRatio: "1:1",
          usePro: false,
        });
        coverDataUrl = `data:${imgRes.mimeType};base64,${imgRes.imageBase64}`;
      } catch {
        // Cover art is optional enhancement; audio tracks remain fully playable
      }

      const now = Date.now();
      const resolvedStyle = baseSong.styleTags || styleTags || `${genre}, ${mood}`;
      const trackV1: SunoTrackItem = {
        id: `suno_${now}_v1`,
        title: baseSong.title,
        styleTags: resolvedStyle,
        prompt: effectivePrompt,
        song: { ...baseSong, durationSec: v1Synth.durationSec },
        audioUrl: v1Synth.audioUrl,
        waveform: v1Synth.waveform,
        durationSec: v1Synth.durationSec,
        coverDataUrl,
        variationLabel: "v1 • Studio Synth",
        createdAtMs: now,
      };
      const trackV2: SunoTrackItem = {
        id: `suno_${now}_v2`,
        title: `${baseSong.title} (Alt Mix)`,
        styleTags: resolvedStyle,
        prompt: effectivePrompt,
        song: { ...altSong, durationSec: v2Synth.durationSec },
        audioUrl: v2Synth.audioUrl,
        waveform: v2Synth.waveform,
        durationSec: v2Synth.durationSec,
        coverDataUrl,
        variationLabel: "v2 • Alt Groove",
        createdAtMs: now + 1,
      };

      setTracks((prev) => [trackV1, trackV2, ...prev]);
      setSelectedTrackId(trackV1.id);
      onToast(`Created 2 playable tracks for "${baseSong.title}"`);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Song creation failed.");
    } finally {
      setLoading(false);
    }
  }

  function handlePlayPauseTrack(track: SunoTrackItem) {
    setSelectedTrackId(track.id);
    const audioEl = audioRef.current;
    if (!audioEl) return;

    if (playingTrackId === track.id) {
      if (isPlaying) {
        audioEl.pause();
        setIsPlaying(false);
      } else {
        void audioEl.play();
        setIsPlaying(true);
      }
      return;
    }

    setPlayingTrackId(track.id);
    setCurrentTime(0);
    setDuration(track.durationSec);
    audioEl.src = track.audioUrl;
    audioEl.load();
    void audioEl.play();
    setIsPlaying(true);
  }

  function handleSeek(fraction: number) {
    const audioEl = audioRef.current;
    if (!audioEl || !activeTrack) return;
    if (playingTrackId !== activeTrack.id) {
      handlePlayPauseTrack(activeTrack);
    }
    const targetDur = audioEl.duration || activeTrack.durationSec;
    const seekSec = Math.max(0, Math.min(targetDur, fraction * targetDur));
    audioEl.currentTime = seekSec;
    setCurrentTime(seekSec);
  }

  function handleRemixTrack(track: SunoTrackItem) {
    setIsCustomMode(true);
    setCustomTitle(`${track.song.title} Remix`);
    setStyleTags(track.styleTags);
    setCustomLyrics(track.song.lyrics);
    onToast(`Loaded "${track.title}" into Custom Mode for remixing.`);
  }

  async function handleLyriaRender() {
    const effectivePrompt = activeTrack
      ? `${activeTrack.song.title} (${activeTrack.styleTags}): ${activeTrack.song.productionNotes}`
      : prompt;
    if (!effectivePrompt.trim() || lyriaLoading) return;
    setError(null);
    setLyriaLoading(true);
    setLyriaResult(null);
    try {
      const res = await renderMusicWithLyria({
        prompt: effectivePrompt,
        genre,
        mood,
        instrumentalOnly,
      });
      setLyriaResult(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Lyria request failed.");
    } finally {
      setLyriaLoading(false);
    }
  }

  function handleSpeakLyrics() {
    if (!activeTrack || typeof window === "undefined" || !("speechSynthesis" in window)) return;
    if (speaking) {
      window.speechSynthesis.cancel();
      setSpeaking(false);
      return;
    }
    window.speechSynthesis.cancel();
    const utter = new SpeechSynthesisUtterance(`${activeTrack.title}. ${activeTrack.song.lyrics}`);
    utter.lang = language.toLowerCase().includes("hausa") ? "ha-NG" : "en-US";
    utter.onend = () => setSpeaking(false);
    utter.onerror = () => setSpeaking(false);
    setSpeaking(true);
    window.speechSynthesis.speak(utter);
  }

  async function handleDownloadWav(track: SunoTrackItem) {
    const cleanName = track.title.replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 40) || "hausa_ai_track";
    const fileName = `${cleanName}_${Date.now()}.wav`;
    const sizeBytes = await downloadRemoteMediaUrl(track.audioUrl, fileName);
    await recordDownload(user, {
      fileName,
      mediaType: "LYRICS",
      provider: "Hausa Studio Audio (WAV)",
      sizeBytes,
    });
    onDownloadSaved();
    onToast(`Downloaded ${fileName}`);
  }

  async function handleDownloadLyrics(track: SunoTrackItem) {
    const s = track.song;
    const text = `${s.title}\nStyle: ${track.styleTags}\nTempo: ${s.bpm} BPM | Key: ${s.musicalKey}\nChords: ${(s.chordProgression || []).join(" - ")}\nInstruments: ${s.instruments.join(", ")}\n\n${s.lyrics}\n\nProduction Notes:\n${s.productionNotes}\n`;
    const fileName = `hausa_ai_lyrics_${Date.now()}.txt`;
    const sizeBytes = downloadTextFile(text, fileName);
    await recordDownload(user, {
      fileName,
      mediaType: "LYRICS",
      provider: "Hausa Suno Studio",
      sizeBytes,
    });
    onDownloadSaved();
    onToast(`Downloaded ${fileName}`);
  }

  async function handleSaveProject(track: SunoTrackItem) {
    const s = track.song;
    await saveProject(user, {
      title: track.title,
      category: "MUSIC",
      prompt: track.prompt,
      outputSummary: `${track.styleTags} • ${s.bpm} BPM • ${s.musicalKey}\n\n${s.lyrics}`,
      provider: "Hausa Suno Studio",
      language,
    });
    onProjectSaved();
    onToast(`Saved "${track.title}" to My Projects.`);
  }

  const effectiveDuration =
    playingTrackId === activeTrack?.id && duration > 0
      ? duration
      : activeTrack?.durationSec || 1;
  const progressFraction =
    playingTrackId === activeTrack?.id && effectiveDuration > 0
      ? Math.min(1, Math.max(0, currentTime / effectiveDuration))
      : 0;

  const lyricLines = useMemo(
    () => (activeTrack?.song.lyrics || "").split("\n").filter((l) => l.trim().length > 0),
    [activeTrack?.id, activeTrack?.song.lyrics]
  );
  const activeLyricIndex =
    playingTrackId === activeTrack?.id && isPlaying && lyricLines.length > 0
      ? Math.min(lyricLines.length - 1, Math.floor(progressFraction * lyricLines.length))
      : -1;

  return (
    <div className="space-y-6">
      {/* Hidden managed audio element */}
      <audio
        ref={audioRef}
        onTimeUpdate={(e) => setCurrentTime(e.currentTarget.currentTime)}
        onLoadedMetadata={(e) => {
          if (Number.isFinite(e.currentTarget.duration) && e.currentTarget.duration > 0) {
            setDuration(e.currentTarget.duration);
          }
        }}
        onEnded={() => {
          setIsPlaying(false);
          setCurrentTime(0);
        }}
        className="hidden"
      />

      <div className="relative overflow-hidden rounded-3xl border border-emerald-400/40 bg-[#0C1226]">
        <img
          src="/assets/music-banner.jpg"
          alt="AI Music Studio"
          className="h-36 w-full object-cover opacity-45 sm:h-44"
        />
        <div className="absolute inset-0 flex flex-col justify-end bg-gradient-to-r from-[#06070E]/95 via-[#0C1226]/75 to-transparent p-5 sm:p-7">
          <SectionHeader
            eyebrow="Suno-Style AI Song Creator • 2x Instant WAV + Cover Art"
            title="AI Music Studio"
            subtitle="Switch between Simple prompts and Custom lyrics, generate 2 playable studio WAV variations (v1 & v2) with AI album cover art, or render cloud vocals with Google Lyria."
          />
        </div>
      </div>

      {error && <ErrorNotice message={error} onDismiss={() => setError(null)} />}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* Left Creator Pane (Suno-style Simple / Custom Toggle) */}
        <GlassCard className="p-5 lg:col-span-5">
          <div className="mb-4 grid grid-cols-2 gap-2 rounded-2xl border border-[#2B3766] bg-[#06070E] p-1">
            <button
              type="button"
              onClick={() => setIsCustomMode(false)}
              className={`flex items-center justify-center gap-1.5 rounded-xl py-2 text-xs font-bold transition ${
                !isCustomMode
                  ? "bg-gradient-to-r from-[#38BDF8] to-emerald-400 text-[#06070E]"
                  : "text-[#A5B4D4] hover:text-white"
              }`}
            >
              <Sparkles className="h-3.5 w-3.5" />
              Simple Mode
            </button>
            <button
              type="button"
              onClick={() => setIsCustomMode(true)}
              className={`flex items-center justify-center gap-1.5 rounded-xl py-2 text-xs font-bold transition ${
                isCustomMode
                  ? "bg-gradient-to-r from-[#9353FF] to-[#38BDF8] text-white"
                  : "text-[#A5B4D4] hover:text-white"
              }`}
            >
              <Edit3 className="h-3.5 w-3.5" />
              Custom Mode
            </button>
          </div>

          <form onSubmit={handleCreateSong} className="space-y-4">
            {!isCustomMode ? (
              <>
                <div>
                  <label
                    htmlFor="music-prompt"
                    className="mb-1.5 block text-xs font-semibold tracking-wide text-[#A5B4D4] uppercase"
                  >
                    Song Description
                  </label>
                  <textarea
                    id="music-prompt"
                    rows={4}
                    value={prompt}
                    onChange={(e) => setPrompt(e.target.value)}
                    placeholder="e.g., A celebratory Northern Nigerian Hausa wedding anthem blending kalangu talking drums with warm Afrobeats guitars..."
                    className="w-full rounded-2xl border border-[#2B3766] bg-[#06070E]/90 p-3.5 text-sm text-white placeholder-[#6D7DA6] focus:border-[#9353FF] focus:outline-none"
                  />
                </div>
                <ChipGroup label="Genre" value={genre} onChange={setGenre} options={GENRES} />
                <ChipGroup label="Mood" value={mood} onChange={setMood} options={MOODS} />
              </>
            ) : (
              <>
                <div>
                  <label className="mb-1 block text-xs font-semibold tracking-wide text-[#A5B4D4] uppercase">
                    Song Title
                  </label>
                  <input
                    type="text"
                    value={customTitle}
                    onChange={(e) => setCustomTitle(e.target.value)}
                    placeholder="e.g., Hasken Kano"
                    className="w-full rounded-xl border border-[#2B3766] bg-[#06070E]/90 px-3.5 py-2.5 text-sm text-white placeholder-[#6D7DA6] focus:border-[#38BDF8] focus:outline-none"
                  />
                </div>

                <div>
                  <label className="mb-1 block text-xs font-semibold tracking-wide text-[#A5B4D4] uppercase">
                    Style of Music
                  </label>
                  <input
                    type="text"
                    value={styleTags}
                    onChange={(e) => setStyleTags(e.target.value)}
                    placeholder="Afrobeats, Kalangu Talking Drum, Male Vocal"
                    className="w-full rounded-xl border border-[#2B3766] bg-[#06070E]/90 px-3.5 py-2.5 text-sm text-white placeholder-[#6D7DA6] focus:border-[#38BDF8] focus:outline-none"
                  />
                  <div className="mt-2 flex flex-wrap gap-1.5">
                    {STYLE_PRESETS.map((tag) => {
                      const active = styleTags.toLowerCase().includes(tag.toLowerCase());
                      return (
                        <button
                          key={tag}
                          type="button"
                          onClick={() => toggleStylePreset(tag)}
                          className={`rounded-full border px-2.5 py-1 text-[11px] font-semibold transition ${
                            active
                              ? "border-[#9353FF] bg-[#9353FF]/25 text-white"
                              : "border-[#2B3766] bg-[#06070E] text-[#A5B4D4] hover:border-[#38BDF8]"
                          }`}
                        >
                          {tag}
                        </button>
                      );
                    })}
                  </div>
                </div>

                {!instrumentalOnly && (
                  <div>
                    <div className="mb-1 flex items-center justify-between">
                      <label className="text-xs font-semibold tracking-wide text-[#A5B4D4] uppercase">
                        Custom Lyrics
                      </label>
                      <button
                        type="button"
                        onClick={handleDraftLyrics}
                        disabled={draftingLyrics}
                        className="inline-flex items-center gap-1 rounded-lg border border-[#38BDF8]/40 bg-[#38BDF8]/15 px-2.5 py-1 text-[11px] font-bold text-[#38BDF8] hover:bg-[#38BDF8]/25 disabled:opacity-50"
                      >
                        <Wand2 className="h-3 w-3" />
                        {draftingLyrics ? "Writing..." : "AI Write Lyrics"}
                      </button>
                    </div>
                    <div className="mb-2 flex flex-wrap gap-1">
                      {LYRIC_SECTION_TAGS.map((tag) => (
                        <button
                          key={tag}
                          type="button"
                          onClick={() => insertSectionTag(tag)}
                          className="rounded-md border border-[#2B3766] bg-[#131B38] px-2 py-0.5 text-[10px] font-semibold text-[#D0DBFF] hover:border-[#9353FF]"
                        >
                          + {tag}
                        </button>
                      ))}
                    </div>
                    <textarea
                      rows={6}
                      value={customLyrics}
                      onChange={(e) => setCustomLyrics(e.target.value)}
                      placeholder="[Verse 1]\nWrite your Hausa/English lyrics here, or click 'AI Write Lyrics'..."
                      className="w-full rounded-2xl border border-[#2B3766] bg-[#06070E]/90 p-3 text-xs leading-relaxed text-white placeholder-[#6D7DA6] focus:border-[#9353FF] focus:outline-none"
                    />
                  </div>
                )}
              </>
            )}

            <ChipGroup
              label="Vocal Language"
              value={language}
              onChange={setLanguage}
              options={[
                { value: "Hausa", label: "Hausa" },
                { value: "Hausa + English", label: "Hausa + English" },
                { value: "English", label: "English" },
              ]}
            />

            <label className="flex cursor-pointer items-center justify-between rounded-2xl border border-[#2B3766] bg-[#131B38]/50 px-4 py-3">
              <div>
                <p className="text-xs font-bold text-white">Instrumental Only</p>
                <p className="text-[11px] text-[#A5B4D4]">
                  Generates pure beat arrangement without sung vocals.
                </p>
              </div>
              <input
                type="checkbox"
                checked={instrumentalOnly}
                onChange={(e) => setInstrumentalOnly(e.target.checked)}
                className="h-5 w-5 accent-[#9353FF]"
              />
            </label>

            <button
              type="submit"
              disabled={loading}
              className="flex min-h-[50px] w-full items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-[#9353FF] to-emerald-400 px-5 py-3 text-sm font-bold text-[#06070E] shadow-[0_0_24px_rgba(52,211,153,0.35)] transition hover:brightness-110 disabled:opacity-50"
            >
              <Sparkles className="h-4 w-4" />
              {loading ? "Creating v1 & v2 Audio..." : "Create Song (2 Variations)"}
            </button>
          </form>
        </GlassCard>

        {/* Right Workspace: Active Waveform Player + Synced Lyrics + Queue + Lyria */}
        <div className="space-y-5 lg:col-span-7">
          <GlassCard highlight className="p-5">
            {!activeTrack ? (
              <div className="flex flex-col items-center justify-center rounded-2xl border border-dashed border-[#2B3766] bg-[#06070E]/50 p-8 text-center">
                <Music2 className="h-10 w-10 text-emerald-300" />
                <h3 className="mt-3 font-display text-lg font-bold text-white">
                  Suno-Style Audio &amp; Song Workspace
                </h3>
                <p className="mt-1 max-w-md text-xs text-[#A5B4D4]">
                  Generate 2 playable studio WAV variations (v1 &amp; v2) with AI album cover
                  art, interactive waveform scrubbing, synced lyrics, and remix tools.
                </p>
              </div>
            ) : (
              <div className="space-y-4">
                {/* Active Player Header */}
                <div className="flex flex-wrap items-center gap-4">
                  <div className="h-16 w-16 shrink-0 overflow-hidden rounded-2xl border border-[#2B3766] bg-gradient-to-br from-[#9353FF] to-[#38BDF8]">
                    {activeTrack.coverDataUrl ? (
                      <img
                        src={activeTrack.coverDataUrl}
                        alt={activeTrack.title}
                        className="h-full w-full object-cover"
                      />
                    ) : (
                      <div className="flex h-full w-full items-center justify-center">
                        <Music2 className="h-7 w-7 text-white" />
                      </div>
                    )}
                  </div>

                  <div className="min-w-0 flex-1">
                    <h3 className="truncate font-display text-lg font-bold text-white">
                      {activeTrack.title}
                    </h3>
                    <p className="text-xs text-[#38BDF8]">
                      {activeTrack.variationLabel} • {activeTrack.song.bpm} BPM •{" "}
                      {activeTrack.song.musicalKey}
                    </p>
                    <p className="truncate text-[11px] text-[#A5B4D4]">{activeTrack.styleTags}</p>
                  </div>

                  <button
                    type="button"
                    onClick={() => handlePlayPauseTrack(activeTrack)}
                    className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full bg-gradient-to-r from-[#38BDF8] to-emerald-400 text-[#06070E] shadow-lg transition hover:scale-105"
                    aria-label={playingTrackId === activeTrack.id && isPlaying ? "Pause" : "Play"}
                  >
                    {playingTrackId === activeTrack.id && isPlaying ? (
                      <Pause className="h-5 w-5" />
                    ) : (
                      <Play className="h-5 w-5 translate-x-0.5" />
                    )}
                  </button>
                </div>

                {/* 48-Bar Interactive Waveform Scrubber */}
                <div className="rounded-2xl border border-[#2B3766] bg-[#06070E]/85 p-3">
                  <div className="flex h-12 items-end gap-0.5">
                    {activeTrack.waveform.map((amp, idx) => {
                      const barFrac = idx / activeTrack.waveform.length;
                      const played = barFrac <= progressFraction;
                      return (
                        <button
                          key={idx}
                          type="button"
                          onClick={() => handleSeek(barFrac)}
                          title={`Jump to ${formatSec(barFrac * effectiveDuration)}`}
                          className={`flex-1 rounded-full transition-colors ${
                            played ? "bg-[#38BDF8]" : "bg-[#2B3766] hover:bg-[#9353FF]/60"
                          }`}
                          style={{ height: `${Math.max(18, Math.round(amp * 100))}%` }}
                        />
                      );
                    })}
                  </div>
                  <input
                    type="range"
                    min={0}
                    max={1000}
                    value={Math.round(progressFraction * 1000)}
                    onChange={(e) => handleSeek(Number(e.target.value) / 1000)}
                    aria-label="Audio seek bar"
                    className="mt-2 w-full accent-[#38BDF8]"
                  />
                  <div className="mt-1 flex items-center justify-between text-[11px] text-[#A5B4D4]">
                    <span>
                      {formatSec(playingTrackId === activeTrack.id ? currentTime : 0)}
                    </span>
                    <span className="font-semibold text-[#C4B5FD]">
                      Chords: {(activeTrack.song.chordProgression || ["Am", "F", "C", "G"]).join(" - ")}
                    </span>
                    <span>{formatSec(effectiveDuration)}</span>
                  </div>
                </div>

                {/* Action Row */}
                <div className="flex flex-wrap gap-2">
                  <button
                    type="button"
                    onClick={() => handleDownloadWav(activeTrack)}
                    className="inline-flex min-h-[38px] items-center gap-1.5 rounded-xl bg-emerald-400 px-3 py-1.5 text-xs font-bold text-[#06070E]"
                  >
                    <Download className="h-4 w-4" />
                    Download WAV
                  </button>
                  <button
                    type="button"
                    onClick={handleSpeakLyrics}
                    className="inline-flex min-h-[38px] items-center gap-1.5 rounded-xl border border-[#38BDF8]/40 bg-[#38BDF8]/15 px-3 py-1.5 text-xs font-semibold text-[#38BDF8]"
                  >
                    {speaking ? <VolumeX className="h-4 w-4" /> : <Volume2 className="h-4 w-4" />}
                    {speaking ? "Stop Vocal" : "Vocal Readout"}
                  </button>
                  <button
                    type="button"
                    onClick={() => handleDownloadLyrics(activeTrack)}
                    className="inline-flex min-h-[38px] items-center gap-1.5 rounded-xl border border-[#2B3766] bg-[#131B38] px-3 py-1.5 text-xs font-semibold text-white"
                  >
                    <Download className="h-4 w-4" />
                    Lyrics TXT
                  </button>
                  <button
                    type="button"
                    onClick={() => handleRemixTrack(activeTrack)}
                    className="inline-flex min-h-[38px] items-center gap-1.5 rounded-xl border border-[#9353FF]/45 bg-[#9353FF]/15 px-3 py-1.5 text-xs font-semibold text-[#D0DBFF]"
                  >
                    <RefreshCw className="h-3.5 w-3.5" />
                    Remix
                  </button>
                  <button
                    type="button"
                    onClick={() => handleSaveProject(activeTrack)}
                    className="inline-flex min-h-[38px] items-center gap-1.5 rounded-xl border border-[#9353FF]/50 bg-[#9353FF]/20 px-3 py-1.5 text-xs font-semibold text-white"
                  >
                    <BookmarkPlus className="h-4 w-4" />
                    Save
                  </button>
                </div>

                {/* Synced Lyrics Viewer */}
                <div className="max-h-64 space-y-1 overflow-y-auto rounded-2xl border border-[#2B3766] bg-[#06070E]/85 p-4 text-xs leading-relaxed">
                  {lyricLines.map((line, idx) => {
                    const isSection = line.trim().startsWith("[");
                    const isHighlighted = idx === activeLyricIndex;
                    return (
                      <p
                        key={`${idx}_${line.slice(0, 12)}`}
                        className={
                          isHighlighted
                            ? "font-bold text-[#38BDF8]"
                            : isSection
                              ? "pt-1.5 font-bold text-[#C4B5FD]"
                              : "text-[#F3F6FF]"
                        }
                      >
                        {line}
                      </p>
                    );
                  })}
                </div>
              </div>
            )}
          </GlassCard>

          {/* Generated Variations Queue (v1 & v2) */}
          {tracks.length > 0 && (
            <GlassCard className="p-5 space-y-3">
              <h3 className="font-display text-sm font-bold tracking-wide text-white uppercase">
                Track Queue ({tracks.length})
              </h3>
              <div className="space-y-2.5">
                {tracks.map((track) => {
                  const selected = activeTrack?.id === track.id;
                  const thisPlaying = playingTrackId === track.id && isPlaying;
                  return (
                    <div
                      key={track.id}
                      className={`flex items-center gap-3 rounded-2xl border p-3 transition ${
                        selected
                          ? "border-[#38BDF8] bg-[#131B38]"
                          : "border-[#2B3766] bg-[#06070E]/75 hover:border-[#9353FF]/50"
                      }`}
                    >
                      <button
                        type="button"
                        onClick={() => setSelectedTrackId(track.id)}
                        className="flex min-w-0 flex-1 items-center gap-3 text-left"
                      >
                        <div className="h-11 w-11 shrink-0 overflow-hidden rounded-xl bg-gradient-to-br from-[#9353FF] to-[#38BDF8]">
                          {track.coverDataUrl ? (
                            <img
                              src={track.coverDataUrl}
                              alt={track.title}
                              className="h-full w-full object-cover"
                            />
                          ) : (
                            <div className="flex h-full w-full items-center justify-center">
                              <Music2 className="h-5 w-5 text-white" />
                            </div>
                          )}
                        </div>
                        <div className="min-w-0 flex-1">
                          <p className="truncate text-sm font-bold text-white">{track.title}</p>
                          <p className="truncate text-[11px] text-[#38BDF8]">
                            {track.variationLabel} • {formatSec(track.durationSec)}
                          </p>
                        </div>
                      </button>

                      <button
                        type="button"
                        onClick={() => handleRemixTrack(track)}
                        className="rounded-xl border border-[#2B3766] px-2.5 py-1.5 text-[11px] font-semibold text-[#A5B4D4] hover:border-[#9353FF] hover:text-white"
                      >
                        Remix
                      </button>
                      <button
                        type="button"
                        onClick={() => handlePlayPauseTrack(track)}
                        className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-[#38BDF8]/20 text-[#38BDF8] hover:bg-[#38BDF8] hover:text-[#06070E]"
                        aria-label={thisPlaying ? "Pause" : "Play"}
                      >
                        {thisPlaying ? <Pause className="h-4 w-4" /> : <Play className="h-4 w-4" />}
                      </button>
                    </div>
                  );
                })}
              </div>
            </GlassCard>
          )}

          {/* Google Lyria Cloud Audio Render Card */}
          <GlassCard className="p-5 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h3 className="font-display text-base font-bold text-white">
                  Google Lyria Cloud Audio Engine
                </h3>
                <p className="text-xs text-[#A5B4D4]">
                  Browser tracks above synthesize immediately via Studio Synth WAV. Connect{" "}
                  <code className="text-white">LYRIA_API_URL</code> for cloud vocal singing synthesis.
                </p>
              </div>
              {lyriaCard && <ProviderStatusPill status={lyriaCard.status} />}
            </div>

            <button
              type="button"
              onClick={handleLyriaRender}
              disabled={lyriaLoading || (!prompt.trim() && !activeTrack)}
              className="flex min-h-[44px] w-full items-center justify-center gap-2 rounded-2xl border border-emerald-400/45 bg-[#131B38] px-4 py-2 text-xs font-bold text-white hover:bg-emerald-500/20 disabled:opacity-50"
            >
              <Radio className="h-4 w-4 text-emerald-300" />
              {lyriaLoading ? "Synthesizing Track..." : "Synthesize Audio with Google Lyria"}
            </button>

            {lyriaResult && (
              <div className="rounded-2xl border border-[#2B3766] bg-[#06070E]/85 p-3.5 text-xs">
                {lyriaResult.ok && lyriaResult.mediaUrl ? (
                  <div className="space-y-2.5">
                    <audio src={lyriaResult.mediaUrl} controls className="w-full" />
                    <button
                      type="button"
                      onClick={async () => {
                        const fileName = `hausa_ai_lyria_${Date.now()}.mp3`;
                        const sizeBytes = await downloadRemoteMediaUrl(lyriaResult.mediaUrl!, fileName);
                        await recordDownload(user, {
                          fileName,
                          mediaType: "LYRICS",
                          provider: "Google Lyria",
                          sizeBytes,
                        });
                        onDownloadSaved();
                        onToast(`Downloaded ${fileName}`);
                      }}
                      className="inline-flex items-center gap-1.5 rounded-xl bg-emerald-500 px-3.5 py-2 font-bold text-[#06070E]"
                    >
                      <Download className="h-4 w-4" />
                      Download Audio Track
                    </button>
                  </div>
                ) : (
                  <div className="space-y-1">
                    <p className="font-bold text-amber-300">{lyriaResult.reason}</p>
                    {lyriaResult.setupGuide && (
                      <p className="text-[#A5B4D4]">{lyriaResult.setupGuide}</p>
                    )}
                  </div>
                )}
              </div>
            )}
          </GlassCard>
        </div>
      </div>
    </div>
  );
}
