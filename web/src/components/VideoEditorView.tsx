import React, { useEffect, useRef, useState } from "react";
import {
  CloudOff,
  Download,
  Film,
  Sparkles,
  Subtitles,
  Upload,
} from "lucide-react";
import { generateVideoEditPlan } from "../services/api";
import { recordDownload } from "../services/storage";
import { UserProfile, VideoEditPlan } from "../types/studio";
import { downloadTextFile } from "../utils/media";
import { ChipGroup, ErrorNotice, GlassCard, SectionHeader } from "./StudioUi";

const SERVER_ONLY_VIDEO_OPS = [
  {
    name: "AI Video Background Removal",
    note: "Requires server-side Runway Gen-4 or dedicated cloud video segmentation worker.",
  },
  {
    name: "Multi-Clip Render & 4K Upscale",
    note: "Requires server FFmpeg / Transcoder API (not simulated client-side).",
  },
];

export function VideoEditorView({
  user,
  onDownloadSaved,
  onToast,
}: {
  user: UserProfile;
  onDownloadSaved: () => void;
  onToast: (msg: string) => void;
}) {
  const [videoUrl, setVideoUrl] = useState<string | null>(null);
  const [videoName, setVideoName] = useState("");
  const [videoDescription, setVideoDescription] = useState("");
  const [targetMood, setTargetMood] = useState("Cinematic Kannywood Drama");
  const [editPlan, setEditPlan] = useState<VideoEditPlan | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const fileInputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    return () => {
      if (videoUrl) URL.revokeObjectURL(videoUrl);
    };
  }, [videoUrl]);

  function handleSelectVideo(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    if (videoUrl) URL.revokeObjectURL(videoUrl);
    const nextUrl = URL.createObjectURL(file);
    setVideoUrl(nextUrl);
    setVideoName(file.name);
    if (!videoDescription.trim()) {
      setVideoDescription(`Uploaded video clip: ${file.name}. `);
    }
    e.target.value = "";
  }

  async function handleGenerateEditPlan(e: React.FormEvent) {
    e.preventDefault();
    if (!videoDescription.trim() || loading) return;
    setError(null);
    setLoading(true);
    try {
      const res = await generateVideoEditPlan({ videoDescription, targetMood });
      setEditPlan(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to create subtitle & SFX plan.");
    } finally {
      setLoading(false);
    }
  }

  async function handleExportSrt() {
    if (!editPlan) return;
    const srt = editPlan.subtitles
      .map(
        (sub, idx) =>
          `${idx + 1}\n${sub.timecode}\n${sub.hausaText}\n${sub.englishText}\n`
      )
      .join("\n");
    const fileName = `hausa_ai_subtitles_${Date.now()}.srt`;
    const sizeBytes = downloadTextFile(srt, fileName);
    await recordDownload(user, {
      fileName,
      mediaType: "SCRIPT",
      provider: "Gemini Video Editor",
      sizeBytes,
    });
    onDownloadSaved();
    onToast(`Exported ${fileName}`);
  }

  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="HTML5 Video Preview + Bilingual Subtitles"
        title="AI Video Editor"
        subtitle="Preview local videos directly in your browser, generate synchronized Hausa/English subtitles & SFX cues, and inspect live server-tool availability."
      />

      {error && <ErrorNotice message={error} onDismiss={() => setError(null)} />}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <div className="space-y-5 lg:col-span-6">
          <GlassCard className="p-5 space-y-4">
            <input
              ref={fileInputRef}
              type="file"
              accept="video/*"
              onChange={handleSelectVideo}
              className="hidden"
            />
            <button
              type="button"
              onClick={() => fileInputRef.current?.click()}
              className="flex min-h-[52px] w-full items-center justify-center gap-2 rounded-2xl border border-dashed border-[#38BDF8]/60 bg-[#131B38]/60 px-4 py-3 text-sm font-semibold text-[#38BDF8] hover:bg-[#131B38]"
            >
              <Upload className="h-5 w-5" />
              {videoName ? `Change Video (${videoName})` : "Load Local Video Clip (MP4 / WebM)"}
            </button>

            {videoUrl ? (
              <video
                src={videoUrl}
                controls
                playsInline
                className="max-h-72 w-full rounded-2xl border border-[#2B3766] bg-black"
              />
            ) : (
              <div className="flex h-48 flex-col items-center justify-center rounded-2xl border border-[#2B3766] bg-[#06070E]/70 text-center text-xs text-[#7E8DB5]">
                <Film className="mb-2 h-8 w-8 text-[#9353FF]" />
                Select a video clip from your Android phone, tablet, or computer to preview here.
              </div>
            )}

            <form onSubmit={handleGenerateEditPlan} className="space-y-4">
              <div>
                <label
                  htmlFor="clip-desc"
                  className="mb-1.5 block text-xs font-semibold tracking-wide text-[#A5B4D4] uppercase"
                >
                  Describe Clip Dialogue &amp; Action
                </label>
                <textarea
                  id="clip-desc"
                  rows={3}
                  value={videoDescription}
                  onChange={(e) => setVideoDescription(e.target.value)}
                  placeholder="Describe what happens and what is spoken in the video so Gemini can time Hausa/English subtitles & SFX cues..."
                  className="w-full rounded-2xl border border-[#2B3766] bg-[#06070E]/90 p-3.5 text-sm text-white placeholder-[#6D7DA6] focus:border-[#9353FF] focus:outline-none"
                />
              </div>

              <ChipGroup
                label="Post-Production Aesthetic"
                value={targetMood}
                onChange={setTargetMood}
                options={[
                  { value: "Cinematic Kannywood Drama", label: "Kannywood Drama" },
                  { value: "Afrobeats Music Video", label: "Afrobeats Music" },
                  { value: "Fast Social Reel", label: "Social Reel" },
                  { value: "Documentary", label: "Documentary" },
                ]}
              />

              <button
                type="submit"
                disabled={loading || !videoDescription.trim()}
                className="flex min-h-[48px] w-full items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-[#9353FF] to-[#38BDF8] px-5 py-3 text-sm font-bold text-white disabled:opacity-50"
              >
                <Subtitles className="h-4 w-4" />
                {loading ? "Generating Subtitles & SFX Plan..." : "Generate Hausa/English Subtitles & SFX"}
              </button>
            </form>
          </GlassCard>

          {/* Transparent Non-Simulated Server-Only Tools Card */}
          <GlassCard className="p-5 space-y-3">
            <h3 className="font-display text-sm font-bold text-white">
              Cloud Render Tools Status
            </h3>
            <p className="text-xs text-[#A5B4D4]">
              Only connected AI capabilities are active; heavy server-side transcode operations are
              clearly labeled below until connected to a worker.
            </p>
            <div className="space-y-2.5">
              {SERVER_ONLY_VIDEO_OPS.map((op) => (
                <div
                  key={op.name}
                  className="flex items-start gap-2.5 rounded-2xl border border-amber-400/25 bg-amber-950/20 p-3 text-xs"
                >
                  <CloudOff className="mt-0.5 h-4 w-4 shrink-0 text-amber-300" />
                  <div>
                    <p className="font-bold text-amber-200">{op.name}</p>
                    <p className="mt-0.5 text-[#A5B4D4]">{op.note}</p>
                  </div>
                </div>
              ))}
            </div>
          </GlassCard>
        </div>

        <GlassCard highlight className="p-5 lg:col-span-6">
          {!editPlan ? (
            <div className="flex h-full min-h-[360px] flex-col items-center justify-center rounded-2xl border border-dashed border-[#2B3766] bg-[#06070E]/50 p-8 text-center">
              <Sparkles className="h-10 w-10 text-[#38BDF8]" />
              <h3 className="mt-3 font-display text-lg font-bold text-white">
                Bilingual Subtitle &amp; Sound Tracklist
              </h3>
              <p className="mt-1 max-w-md text-xs text-[#A5B4D4]">
                Generated timecoded Hausa &amp; English subtitles, SFX cues, and color-grading notes
                can be exported directly as an <code className="text-white">.srt</code> subtitle file.
              </p>
            </div>
          ) : (
            <div className="space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h3 className="font-display text-lg font-bold text-white">Edit Plan</h3>
                <button
                  type="button"
                  onClick={handleExportSrt}
                  className="inline-flex min-h-[40px] items-center gap-1.5 rounded-xl bg-gradient-to-r from-[#9353FF] to-[#38BDF8] px-4 py-2 text-xs font-bold text-white"
                >
                  <Download className="h-4 w-4" />
                  Export .SRT Subtitles
                </button>
              </div>
              <p className="text-xs leading-relaxed text-[#D0DBFF]">{editPlan.summary}</p>

              <div className="space-y-2.5">
                <h4 className="text-xs font-bold tracking-wider text-[#38BDF8] uppercase">
                  Timecoded Bilingual Subtitles
                </h4>
                {editPlan.subtitles.map((sub, i) => (
                  <div
                    key={`${sub.timecode}_${i}`}
                    className="rounded-2xl border border-[#2B3766] bg-[#06070E]/85 p-3 text-xs"
                  >
                    <span className="font-mono text-[11px] font-bold text-[#9353FF]">
                      {sub.timecode}
                    </span>
                    <p className="mt-1 font-semibold text-white">{sub.hausaText}</p>
                    <p className="mt-0.5 text-[#A5B4D4]">{sub.englishText}</p>
                  </div>
                ))}
              </div>

              <div className="space-y-2">
                <h4 className="text-xs font-bold tracking-wider text-emerald-300 uppercase">
                  Music &amp; Sound Effects Cues
                </h4>
                <ul className="space-y-1.5 text-xs text-[#D0DBFF]">
                  {editPlan.soundDesignCues.map((cue, idx) => (
                    <li
                      key={idx}
                      className="rounded-xl border border-[#2B3766] bg-[#131B38]/60 px-3 py-2"
                    >
                      {cue}
                    </li>
                  ))}
                </ul>
              </div>

              <div className="rounded-2xl border border-[#2B3766] bg-[#131B38]/50 p-3.5 text-xs text-[#A5B4D4]">
                <strong className="text-white">Color Grading Direction: </strong>
                {editPlan.colorGradeNotes}
              </div>
            </div>
          )}
        </GlassCard>
      </div>
    </div>
  );
}
