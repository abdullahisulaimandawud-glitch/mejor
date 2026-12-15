import React, { useRef, useState } from "react";
import {
  BookmarkPlus,
  Download,
  ImagePlus,
  Share2,
  Sparkles,
  Trash2,
} from "lucide-react";
import { generateImage } from "../services/api";
import { recordDownload, saveProject } from "../services/storage";
import { UserProfile } from "../types/studio";
import {
  downloadBase64Media,
  EncodedImage,
  fileToResizedBase64,
  shareOrCopyText,
} from "../utils/media";
import { ChipGroup, ErrorNotice, GlassCard, SectionHeader } from "./StudioUi";

const STYLE_PRESETS = [
  { value: "Photorealistic Cinema", label: "Photorealistic Cinema" },
  { value: "Hausa Royal Heritage", label: "Hausa Royal Heritage" },
  { value: "3D Stylized Character", label: "3D Character" },
  { value: "Afrobeats Album Cover", label: "Afrobeats Visual" },
  { value: "Nigerian Modern Fashion", label: "Modern Fashion" },
];

const ASPECT_RATIOS = [
  { value: "9:16", label: "9:16 Portrait" },
  { value: "16:9", label: "16:9 Widescreen" },
  { value: "1:1", label: "1:1 Square" },
  { value: "4:3", label: "4:3 Classic" },
  { value: "3:4", label: "3:4 Editorial" },
];

export function ImageStudioView({
  user,
  defaultAspectRatio,
  onProjectSaved,
  onDownloadSaved,
  onToast,
}: {
  user: UserProfile;
  defaultAspectRatio: string;
  onProjectSaved: () => void;
  onDownloadSaved: () => void;
  onToast: (msg: string) => void;
}) {
  const [prompt, setPrompt] = useState("");
  const [stylePreset, setStylePreset] = useState("Photorealistic Cinema");
  const [aspectRatio, setAspectRatio] = useState(defaultAspectRatio || "1:1");
  const [usePro, setUsePro] = useState(false);
  const [referenceImage, setReferenceImage] = useState<EncodedImage | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<{
    imageBase64: string;
    mimeType: string;
    model: string;
    promptUsed: string;
  } | null>(null);

  const fileInputRef = useRef<HTMLInputElement | null>(null);

  async function handlePickReference(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const encoded = await fileToResizedBase64(file, 1024);
      setReferenceImage(encoded);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load reference image.");
    }
    e.target.value = "";
  }

  async function handleGenerate(e: React.FormEvent) {
    e.preventDefault();
    if (!prompt.trim() || loading) return;
    setError(null);
    setLoading(true);
    try {
      const out = await generateImage({
        prompt,
        stylePreset,
        aspectRatio,
        usePro,
        referenceImageBase64: referenceImage?.base64,
        referenceMimeType: referenceImage?.mimeType,
      });
      setResult(out);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Image generation failed.");
    } finally {
      setLoading(false);
    }
  }

  async function handleDownload() {
    if (!result) return;
    const ext = result.mimeType.includes("jpeg") ? "jpg" : "png";
    const fileName = `hausa_ai_image_${Date.now()}.${ext}`;
    const sizeBytes = downloadBase64Media(result.imageBase64, result.mimeType, fileName);
    await recordDownload(user, {
      fileName,
      mediaType: "IMAGE",
      provider: result.model,
      sizeBytes,
    });
    onDownloadSaved();
    onToast(`Downloaded ${fileName}`);
  }

  async function handleSaveProject() {
    if (!result) return;
    await saveProject(user, {
      title: prompt.trim().slice(0, 80) || "Nano Banana Image",
      category: "IMAGE",
      prompt,
      outputSummary: `Model: ${result.model}\nStyle: ${stylePreset}\nPrompt Used: ${result.promptUsed}`,
      provider: result.model,
      aspectRatio,
    });
    onProjectSaved();
    onToast("Saved image generation to My Projects.");
  }

  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="Nano Banana / Gemini Image"
        title="AI Image Generator"
        subtitle="Create photorealistic portraits, 3D characters, and authentic African & Hausa scenes with optional character consistency."
      />

      {error && <ErrorNotice message={error} onDismiss={() => setError(null)} />}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <GlassCard className="p-5 lg:col-span-5">
          <form onSubmit={handleGenerate} className="space-y-5">
            <div>
              <label
                htmlFor="img-prompt"
                className="mb-1.5 block text-xs font-semibold tracking-wide text-[#A5B4D4] uppercase"
              >
                Image Prompt (Hausa or English)
              </label>
              <textarea
                id="img-prompt"
                rows={4}
                value={prompt}
                onChange={(e) => setPrompt(e.target.value)}
                placeholder="e.g., Cinematic portrait of a Hausa architect wearing embroidered Babbar Riga inside a futuristic Abuja studio, warm golden sunlight, 85mm lens..."
                className="w-full rounded-2xl border border-[#2B3766] bg-[#06070E]/90 p-3.5 text-sm text-white placeholder-[#6D7DA6] focus:border-[#9353FF] focus:outline-none"
              />
            </div>

            <ChipGroup
              label="Style Direction"
              value={stylePreset}
              onChange={setStylePreset}
              options={STYLE_PRESETS}
            />

            <ChipGroup
              label="Aspect Ratio"
              value={aspectRatio}
              onChange={setAspectRatio}
              options={ASPECT_RATIOS}
            />

            <div className="rounded-2xl border border-[#2B3766] bg-[#06070E]/70 p-3.5">
              <div className="flex items-center justify-between gap-2">
                <div>
                  <p className="text-xs font-bold text-white">Character Consistency Reference</p>
                  <p className="text-[11px] text-[#7E8DB5]">
                    Optional photo to keep the same person&apos;s likeness.
                  </p>
                </div>
                <input
                  ref={fileInputRef}
                  type="file"
                  accept="image/*"
                  onChange={handlePickReference}
                  className="hidden"
                />
                {!referenceImage ? (
                  <button
                    type="button"
                    onClick={() => fileInputRef.current?.click()}
                    className="inline-flex min-h-[38px] items-center gap-1.5 rounded-xl border border-[#38BDF8]/40 bg-[#38BDF8]/15 px-3 py-1.5 text-xs font-semibold text-[#38BDF8] hover:bg-[#38BDF8]/25"
                  >
                    <ImagePlus className="h-4 w-4" />
                    Upload
                  </button>
                ) : (
                  <button
                    type="button"
                    onClick={() => setReferenceImage(null)}
                    className="inline-flex min-h-[38px] items-center gap-1 rounded-xl border border-rose-500/40 bg-rose-500/15 px-3 py-1.5 text-xs font-semibold text-rose-200"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                    Remove
                  </button>
                )}
              </div>
              {referenceImage && (
                <div className="mt-3 flex items-center gap-3">
                  <img
                    src={referenceImage.dataUrl}
                    alt="Character reference"
                    className="h-14 w-14 rounded-xl object-cover"
                  />
                  <span className="truncate text-xs text-[#D0DBFF]">
                    {referenceImage.fileName}
                  </span>
                </div>
              )}
            </div>

            <label className="flex cursor-pointer items-center justify-between rounded-2xl border border-[#2B3766] bg-[#131B38]/50 px-4 py-3">
              <div>
                <p className="text-xs font-bold text-white">High-Detail Pro Mode</p>
                <p className="text-[11px] text-[#A5B4D4]">
                  Uses server&apos;s GEMINI_PRO_IMAGE_MODEL when enabled.
                </p>
              </div>
              <input
                type="checkbox"
                checked={usePro}
                onChange={(e) => setUsePro(e.target.checked)}
                className="h-5 w-5 accent-[#9353FF]"
              />
            </label>

            <button
              type="submit"
              disabled={loading || !prompt.trim()}
              className="flex min-h-[50px] w-full items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-[#9353FF] via-[#E845D4] to-[#38BDF8] px-5 py-3 text-sm font-bold text-white shadow-[0_0_26px_rgba(147,83,255,0.45)] transition hover:brightness-110 disabled:opacity-50"
            >
              <Sparkles className="h-4 w-4" />
              {loading ? "Generating Image..." : "Generate Artwork"}
            </button>
          </form>
        </GlassCard>

        <GlassCard highlight className="flex min-h-[440px] flex-col justify-between p-5 lg:col-span-7">
          {!result ? (
            <div className="flex flex-1 flex-col items-center justify-center rounded-2xl border border-dashed border-[#2B3766] bg-[#06070E]/50 p-8 text-center">
              <Sparkles className="h-10 w-10 text-[#9353FF]" />
              <h3 className="mt-3 font-display text-lg font-bold text-white">
                Studio Canvas Ready
              </h3>
              <p className="mt-1 max-w-md text-xs text-[#A5B4D4]">
                Describe your scene or portrait on the left and tap Generate Artwork to render
                via server-side Nano Banana / Gemini Image.
              </p>
            </div>
          ) : (
            <div className="space-y-4">
              <div className="overflow-hidden rounded-2xl border border-[#2B3766] bg-[#06070E]">
                <img
                  src={`data:${result.mimeType};base64,${result.imageBase64}`}
                  alt={prompt}
                  className="mx-auto max-h-[520px] w-full object-contain"
                />
              </div>
              <div className="flex flex-wrap items-center justify-between gap-3">
                <span className="rounded-xl bg-[#131B38] px-3 py-1.5 text-xs font-semibold text-[#38BDF8]">
                  Model: {result.model}
                </span>
                <div className="flex flex-wrap gap-2">
                  <button
                    type="button"
                    onClick={handleDownload}
                    className="inline-flex min-h-[42px] items-center gap-1.5 rounded-xl bg-gradient-to-r from-[#9353FF] to-[#38BDF8] px-4 py-2 text-xs font-bold text-white"
                  >
                    <Download className="h-4 w-4" />
                    Download
                  </button>
                  <button
                    type="button"
                    onClick={handleSaveProject}
                    className="inline-flex min-h-[42px] items-center gap-1.5 rounded-xl border border-[#2B3766] bg-[#131B38] px-3.5 py-2 text-xs font-semibold text-white hover:border-[#9353FF]"
                  >
                    <BookmarkPlus className="h-4 w-4 text-[#38BDF8]" />
                    Save Project
                  </button>
                  <button
                    type="button"
                    onClick={async () => {
                      await shareOrCopyText("Hausa AI Artwork Prompt", result.promptUsed);
                      onToast("Copied artwork details.");
                    }}
                    className="inline-flex min-h-[42px] items-center gap-1.5 rounded-xl border border-[#2B3766] bg-[#131B38] px-3.5 py-2 text-xs font-semibold text-[#A5B4D4] hover:text-white"
                  >
                    <Share2 className="h-4 w-4" />
                    Share
                  </button>
                </div>
              </div>
            </div>
          )}
        </GlassCard>
      </div>
    </div>
  );
}
