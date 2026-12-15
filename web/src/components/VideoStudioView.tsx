import React, { useRef, useState } from "react";
import {
  BookmarkPlus,
  Clapperboard,
  Download,
  Film,
  ImagePlus,
  Sparkles,
  Trash2,
  Video,
} from "lucide-react";
import {
  generateImage,
  generateVideoStoryboard,
  renderVideoWithProvider,
} from "../services/api";
import { recordDownload, saveProject } from "../services/storage";
import {
  ProviderStatusCard,
  RemoteMediaResult,
  UserProfile,
  VideoProductionPlan,
} from "../types/studio";
import {
  downloadRemoteMediaUrl,
  downloadTextFile,
  EncodedImage,
  fileToResizedBase64,
} from "../utils/media";
import {
  ChipGroup,
  ErrorNotice,
  GlassCard,
  ProviderStatusPill,
  SectionHeader,
} from "./StudioUi";

const MODES = [
  { value: "Text-to-Video", label: "Text-to-Video" },
  { value: "Image-to-Video", label: "Image-to-Video" },
  { value: "Video-to-Video", label: "Video-to-Video" },
];

const ENVIRONMENTS = [
  { value: "Kano Palace & Heritage", label: "Kano Heritage" },
  { value: "Abuja Futuristic Skyline", label: "Abuja Modern" },
  { value: "Lagos Afrobeats Nightlife", label: "Lagos Night" },
  { value: "Savannah Golden Hour", label: "Savannah Cinema" },
  { value: "Kannywood Studio Drama", label: "Kannywood Set" },
];

const RATIOS = [
  { value: "9:16", label: "9:16 Portrait (Reels/TikTok)" },
  { value: "16:9", label: "16:9 Landscape (Cinema)" },
  { value: "1:1", label: "1:1 Square" },
];

export function VideoStudioView({
  user,
  defaultAspectRatio,
  providers,
  onProjectSaved,
  onDownloadSaved,
  onToast,
}: {
  user: UserProfile;
  defaultAspectRatio: string;
  providers: ProviderStatusCard[];
  onProjectSaved: () => void;
  onDownloadSaved: () => void;
  onToast: (msg: string) => void;
}) {
  const [prompt, setPrompt] = useState("");
  const [mode, setMode] = useState("Text-to-Video");
  const [environmentStyle, setEnvironmentStyle] = useState("Kano Palace & Heritage");
  const [aspectRatio, setAspectRatio] = useState(defaultAspectRatio || "9:16");
  const [dialogueLanguage, setDialogueLanguage] = useState("Hausa + English");
  const [refImage, setRefImage] = useState<EncodedImage | null>(null);
  const [videoProvider, setVideoProvider] = useState<"veo" | "kling" | "runway">("veo");

  const [plan, setPlan] = useState<VideoProductionPlan | null>(null);
  const [storyboardLoading, setStoryboardLoading] = useState(false);
  const [sceneKeyframes, setSceneKeyframes] = useState<Record<number, { b64: string; mime: string }>>({});
  const [keyframeBusy, setKeyframeBusy] = useState<number | null>(null);
  const [renderLoading, setRenderLoading] = useState(false);
  const [renderResult, setRenderResult] = useState<RemoteMediaResult | null>(null);
  const [error, setError] = useState<string | null>(null);

  const fileInputRef = useRef<HTMLInputElement | null>(null);

  async function handlePickImage(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const encoded = await fileToResizedBase64(file, 1024);
      setRefImage(encoded);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not attach image.");
    }
    e.target.value = "";
  }

  async function handleCreateStoryboard(e: React.FormEvent) {
    e.preventDefault();
    if (!prompt.trim() || storyboardLoading) return;
    setError(null);
    setStoryboardLoading(true);
    setSceneKeyframes({});
    try {
      const out = await generateVideoStoryboard({
        prompt,
        mode,
        aspectRatio,
        environmentStyle,
        dialogueLanguage,
      });
      setPlan(out);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to generate storyboard.");
    } finally {
      setStoryboardLoading(false);
    }
  }

  async function handleGenerateKeyframe(sceneIndex: number, visualPrompt: string) {
    setKeyframeBusy(sceneIndex);
    setError(null);
    try {
      const img = await generateImage({
        prompt: `${visualPrompt}. Consistent character bible: ${plan?.characterBible || ""}. Environment: ${environmentStyle}.`,
        stylePreset: "Photorealistic Cinema",
        aspectRatio,
        usePro: false,
        referenceImageBase64: refImage?.base64,
        referenceMimeType: refImage?.mimeType,
      });
      setSceneKeyframes((prev) => ({
        ...prev,
        [sceneIndex]: { b64: img.imageBase64, mime: img.mimeType },
      }));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Keyframe generation failed.");
    } finally {
      setKeyframeBusy(null);
    }
  }

  async function handleRenderVideo() {
    const renderPrompt = plan
      ? `${plan.logline}. ${plan.scenes.map((s) => s.visualPrompt).join(" ")}`
      : prompt;
    if (!renderPrompt.trim() || renderLoading) return;
    setError(null);
    setRenderLoading(true);
    setRenderResult(null);
    try {
      const res = await renderVideoWithProvider({
        provider: videoProvider,
        prompt: renderPrompt,
        aspectRatio,
        mode,
        imageBase64: refImage?.base64,
        imageMimeType: refImage?.mimeType,
      });
      setRenderResult(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Video render request failed.");
    } finally {
      setRenderLoading(false);
    }
  }

  async function handleDownloadScript() {
    if (!plan) return;
    const fileName = `hausa_ai_storyboard_${Date.now()}.json`;
    const sizeBytes = downloadTextFile(plan.providerPayloadJson, fileName, "application/json");
    await recordDownload(user, {
      fileName,
      mediaType: "VIDEO_SPEC",
      provider: "Gemini Director",
      sizeBytes,
    });
    onDownloadSaved();
    onToast(`Downloaded ${fileName}`);
  }

  async function handleDownloadVideo() {
    if (!renderResult?.mediaUrl) return;
    const fileName = `hausa_ai_${videoProvider}_${Date.now()}.mp4`;
    try {
      const sizeBytes = await downloadRemoteMediaUrl(renderResult.mediaUrl, fileName);
      await recordDownload(user, {
        fileName,
        mediaType: "VIDEO_SPEC",
        provider: renderResult.providerName,
        sizeBytes,
      });
      onDownloadSaved();
      onToast(`Downloaded ${fileName}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to download video.");
    }
  }

  async function handleSaveProject() {
    if (!plan && !renderResult?.mediaUrl) return;
    await saveProject(user, {
      title: plan?.title || prompt.slice(0, 75) || "AI Video Production",
      category: "VIDEO_SCRIPT",
      prompt,
      outputSummary: plan
        ? `${plan.logline}\n\n${plan.scenes
            .map(
              (s) =>
                `Scene ${s.sceneNumber} (${s.durationSec}s): ${s.visualPrompt}\nDialogue: ${s.hausaDialogue}`
            )
            .join("\n\n")}`
        : `Rendered via ${renderResult?.providerName}`,
      provider: renderResult?.ok ? renderResult.providerName : "Gemini Director",
      aspectRatio,
      language: dialogueLanguage,
    });
    onProjectSaved();
    onToast("Saved video production to My Projects.");
  }

  const veoCard = providers.find((p) => p.id === "veo");
  const klingCard = providers.find((p) => p.id === "kling");
  const runwayCard = providers.find((p) => p.id === "runway");

  return (
    <div className="space-y-6">
      <div className="relative overflow-hidden rounded-3xl border border-[#38BDF8]/40 bg-[#0C1226]">
        <img
          src="/assets/video-banner.jpg"
          alt="AI Video Studio"
          className="h-36 w-full object-cover opacity-40 sm:h-44"
        />
        <div className="absolute inset-0 bg-gradient-to-r from-[#06070E]/95 via-[#0C1226]/75 to-transparent p-5 sm:p-7 flex flex-col justify-end">
          <SectionHeader
            eyebrow="Veo • Kling • Runway • Gemini Director"
            title="AI Video Generator Studio"
            subtitle="Direct Hausa & African cinema storyboards, render Nano Banana keyframes, or dispatch cloud video renders."
          />
        </div>
      </div>

      {error && <ErrorNotice message={error} onDismiss={() => setError(null)} />}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* Controls Column */}
        <GlassCard className="p-5 lg:col-span-5">
          <form onSubmit={handleCreateStoryboard} className="space-y-5">
            <div>
              <label
                htmlFor="video-prompt"
                className="mb-1.5 block text-xs font-semibold tracking-wide text-[#A5B4D4] uppercase"
              >
                Film / Scene Concept (Hausa or English)
              </label>
              <textarea
                id="video-prompt"
                rows={4}
                value={prompt}
                onChange={(e) => setPrompt(e.target.value)}
                placeholder="e.g., A cinematic scene inside Kano Emir's palace courtyard at sunset as a young inventor presents a solar-powered drone in Hausa..."
                className="w-full rounded-2xl border border-[#2B3766] bg-[#06070E]/90 p-3.5 text-sm text-white placeholder-[#6D7DA6] focus:border-[#9353FF] focus:outline-none"
              />
            </div>

            <ChipGroup label="Generation Mode" value={mode} onChange={setMode} options={MODES} />
            <ChipGroup
              label="Cultural Setting"
              value={environmentStyle}
              onChange={setEnvironmentStyle}
              options={ENVIRONMENTS}
            />
            <ChipGroup label="Aspect Ratio" value={aspectRatio} onChange={setAspectRatio} options={RATIOS} />
            <ChipGroup
              label="Dialogue & Audio Language"
              value={dialogueLanguage}
              onChange={setDialogueLanguage}
              options={[
                { value: "Hausa + English", label: "Hausa + English" },
                { value: "Hausa", label: "Pure Hausa" },
                { value: "English", label: "English" },
              ]}
            />

            {/* Optional Image-to-Video Ref */}
            <div className="rounded-2xl border border-[#2B3766] bg-[#06070E]/70 p-3.5">
              <div className="flex items-center justify-between gap-2">
                <div>
                  <p className="text-xs font-bold text-white">Character / Start Frame Photo</p>
                  <p className="text-[11px] text-[#7E8DB5]">
                    Used for Image-to-Video &amp; keyframe character consistency.
                  </p>
                </div>
                <input
                  ref={fileInputRef}
                  type="file"
                  accept="image/*"
                  onChange={handlePickImage}
                  className="hidden"
                />
                {!refImage ? (
                  <button
                    type="button"
                    onClick={() => fileInputRef.current?.click()}
                    className="inline-flex min-h-[38px] items-center gap-1.5 rounded-xl border border-[#38BDF8]/40 bg-[#38BDF8]/15 px-3 py-1.5 text-xs font-semibold text-[#38BDF8]"
                  >
                    <ImagePlus className="h-4 w-4" />
                    Attach
                  </button>
                ) : (
                  <button
                    type="button"
                    onClick={() => setRefImage(null)}
                    className="inline-flex min-h-[38px] items-center gap-1 rounded-xl border border-rose-500/40 bg-rose-500/15 px-3 py-1.5 text-xs font-semibold text-rose-200"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                    Clear
                  </button>
                )}
              </div>
              {refImage && (
                <div className="mt-3 flex items-center gap-3">
                  <img
                    src={refImage.dataUrl}
                    alt="Video start frame"
                    className="h-14 w-14 rounded-xl object-cover"
                  />
                  <span className="truncate text-xs text-[#D0DBFF]">{refImage.fileName}</span>
                </div>
              )}
            </div>

            <button
              type="submit"
              disabled={storyboardLoading || !prompt.trim()}
              className="flex min-h-[50px] w-full items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-[#9353FF] to-[#38BDF8] px-5 py-3 text-sm font-bold text-white shadow-[0_0_24px_rgba(147,83,255,0.4)] transition hover:brightness-110 disabled:opacity-50"
            >
              <Clapperboard className="h-4 w-4" />
              {storyboardLoading ? "Directing 3-Scene Storyboard..." : "Generate AI Storyboard & Dialogue"}
            </button>
          </form>
        </GlassCard>

        {/* Output & Cloud Video Render Column */}
        <div className="space-y-5 lg:col-span-7">
          {/* Cloud Video Provider Dispatch */}
          <GlassCard highlight className="p-5 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h3 className="font-display text-lg font-bold text-white">
                  Cloud Video Rendering Engine
                </h3>
                <p className="text-xs text-[#A5B4D4]">
                  Select a server-configured video engine to synthesize MP4 clips with synchronized audio.
                </p>
              </div>
              <div className="flex gap-2">
                {veoCard && videoProvider === "veo" && <ProviderStatusPill status={veoCard.status} />}
                {klingCard && videoProvider === "kling" && <ProviderStatusPill status={klingCard.status} />}
                {runwayCard && videoProvider === "runway" && <ProviderStatusPill status={runwayCard.status} />}
              </div>
            </div>

            <ChipGroup
              value={videoProvider}
              onChange={setVideoProvider}
              options={[
                { value: "veo", label: "Google Veo" },
                { value: "kling", label: "Kling AI" },
                { value: "runway", label: "Runway Gen-4" },
              ]}
            />

            <button
              type="button"
              onClick={handleRenderVideo}
              disabled={renderLoading || (!prompt.trim() && !plan)}
              className="flex min-h-[48px] w-full items-center justify-center gap-2 rounded-2xl border border-[#38BDF8]/50 bg-[#131B38] px-4 py-2.5 text-sm font-bold text-white transition hover:bg-[#9353FF]/25 disabled:opacity-50"
            >
              <Video className="h-4 w-4 text-[#38BDF8]" />
              {renderLoading ? `Rendering via ${videoProvider.toUpperCase()}...` : `Render Video with ${videoProvider.toUpperCase()}`}
            </button>

            {renderResult && (
              <div className="rounded-2xl border border-[#2B3766] bg-[#06070E]/85 p-4">
                {renderResult.ok && renderResult.mediaUrl ? (
                  <div className="space-y-3">
                    <video
                      src={renderResult.mediaUrl}
                      controls
                      playsInline
                      className="max-h-[420px] w-full rounded-xl bg-black"
                    />
                    <div className="flex flex-wrap justify-between gap-2">
                      <span className="text-xs text-emerald-300">
                        Rendered by {renderResult.providerName}
                      </span>
                      <button
                        type="button"
                        onClick={handleDownloadVideo}
                        className="inline-flex items-center gap-1.5 rounded-xl bg-gradient-to-r from-[#9353FF] to-[#38BDF8] px-4 py-2 text-xs font-bold text-white"
                      >
                        <Download className="h-4 w-4" />
                        Download MP4
                      </button>
                    </div>
                  </div>
                ) : (
                  <div className="space-y-1.5 text-xs">
                    <p className="font-bold text-amber-300">
                      {renderResult.providerName}: {renderResult.reason}
                    </p>
                    {renderResult.setupGuide && (
                      <p className="text-[#A5B4D4]">{renderResult.setupGuide}</p>
                    )}
                  </div>
                )}
              </div>
            )}
          </GlassCard>

          {/* Structured Director Storyboard + Keyframes */}
          <GlassCard className="p-5">
            {!plan ? (
              <div className="flex flex-col items-center justify-center rounded-2xl border border-dashed border-[#2B3766] bg-[#06070E]/50 p-8 text-center">
                <Film className="h-10 w-10 text-[#38BDF8]" />
                <h3 className="mt-3 font-display text-lg font-bold text-white">
                  Storyboard Director Output
                </h3>
                <p className="mt-1 max-w-md text-xs text-[#A5B4D4]">
                  Generate a structured 3-scene storyboard with camera cues, lighting, Hausa
                  dialogue, audio cues, and per-scene Nano Banana visual keyframes.
                </p>
              </div>
            ) : (
              <div className="space-y-4">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <h3 className="font-display text-xl font-bold text-white">{plan.title}</h3>
                    <p className="mt-1 text-xs text-[#D0DBFF]">{plan.logline}</p>
                  </div>
                  <div className="flex flex-wrap gap-2">
                    <button
                      type="button"
                      onClick={handleDownloadScript}
                      className="inline-flex min-h-[40px] items-center gap-1.5 rounded-xl border border-[#2B3766] bg-[#131B38] px-3 py-2 text-xs font-semibold text-white hover:border-[#38BDF8]"
                    >
                      <Download className="h-4 w-4 text-[#38BDF8]" />
                      Export JSON
                    </button>
                    <button
                      type="button"
                      onClick={handleSaveProject}
                      className="inline-flex min-h-[40px] items-center gap-1.5 rounded-xl border border-[#9353FF]/50 bg-[#9353FF]/20 px-3 py-2 text-xs font-semibold text-white"
                    >
                      <BookmarkPlus className="h-4 w-4" />
                      Save Project
                    </button>
                  </div>
                </div>

                <div className="rounded-2xl border border-[#2B3766] bg-[#06070E]/75 p-3.5 text-xs text-[#A5B4D4]">
                  <span className="font-bold text-[#38BDF8]">Character Consistency Bible: </span>
                  {plan.characterBible}
                </div>

                <div className="space-y-3">
                  {plan.scenes.map((scene) => {
                    const kf = sceneKeyframes[scene.sceneNumber];
                    const busy = keyframeBusy === scene.sceneNumber;
                    return (
                      <div
                        key={scene.sceneNumber}
                        className="rounded-2xl border border-[#2B3766] bg-[#131B38]/55 p-4 space-y-2.5"
                      >
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <span className="rounded-lg bg-[#9353FF]/25 px-2.5 py-1 text-xs font-bold text-white">
                            Scene {scene.sceneNumber} • {scene.durationSec}s
                          </span>
                          <button
                            type="button"
                            disabled={busy}
                            onClick={() =>
                              handleGenerateKeyframe(scene.sceneNumber, scene.visualPrompt)
                            }
                            className="inline-flex min-h-[36px] items-center gap-1.5 rounded-xl border border-[#38BDF8]/40 bg-[#38BDF8]/15 px-3 py-1 text-xs font-semibold text-[#38BDF8] hover:bg-[#38BDF8]/25 disabled:opacity-50"
                          >
                            <Sparkles className="h-3.5 w-3.5" />
                            {busy ? "Rendering Frame..." : kf ? "Regenerate Keyframe" : "Render Keyframe"}
                          </button>
                        </div>

                        <p className="text-xs leading-relaxed text-[#F3F6FF]">
                          {scene.visualPrompt}
                        </p>
                        <div className="grid grid-cols-1 gap-2 text-[11px] text-[#A5B4D4] sm:grid-cols-2">
                          <p>
                            <strong className="text-[#D0DBFF]">Camera:</strong> {scene.cameraMovement}
                          </p>
                          <p>
                            <strong className="text-[#D0DBFF]">Lighting:</strong> {scene.lighting}
                          </p>
                          <p>
                            <strong className="text-[#38BDF8]">Dialogue:</strong> {scene.hausaDialogue}
                          </p>
                          <p>
                            <strong className="text-[#E845D4]">Audio:</strong> {scene.audioCues}
                          </p>
                        </div>

                        {kf && (
                          <div className="pt-2">
                            <img
                              src={`data:${kf.mime};base64,${kf.b64}`}
                              alt={`Scene ${scene.sceneNumber} keyframe`}
                              className="max-h-64 w-full rounded-xl border border-[#2B3766] object-cover"
                            />
                          </div>
                        )}
                      </div>
                    );
                  })}
                </div>
              </div>
            )}
          </GlassCard>
        </div>
      </div>
    </div>
  );
}
