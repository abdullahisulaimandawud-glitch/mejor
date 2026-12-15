import React, { useRef, useState } from "react";
import {
  BookmarkPlus,
  Download,
  Eye,
  ImagePlus,
  Wand2,
} from "lucide-react";
import { editPhoto } from "../services/api";
import { recordDownload, saveProject } from "../services/storage";
import { UserProfile } from "../types/studio";
import {
  downloadBase64Media,
  EncodedImage,
  fileToResizedBase64,
} from "../utils/media";
import { ChipGroup, ErrorNotice, GlassCard, SectionHeader } from "./StudioUi";

interface EditTool {
  value: string;
  label: string;
  promptTemplate: string;
}

const EDIT_TOOLS: EditTool[] = [
  {
    value: "replace_bg",
    label: "Replace Background",
    promptTemplate:
      "Replace only the background with: [scene]. Preserve the exact same person, face, skin tone, and identity.",
  },
  {
    value: "remove_bg",
    label: "Remove Background",
    promptTemplate:
      "Isolate the main subject cleanly on a pure solid studio backdrop while preserving hair edges and identity.",
  },
  {
    value: "change_attire",
    label: "Change Clothing",
    promptTemplate:
      "Change the person's outfit to royal embroidered Nigerian Hausa Babbar Riga / cultural attire while keeping face and pose identical.",
  },
  {
    value: "enhance",
    label: "Studio Enhance",
    promptTemplate:
      "Enhance sharpness, dynamic range, and warm cinema studio portrait lighting while keeping the person's exact likeness.",
  },
  {
    value: "remove_object",
    label: "Remove Object",
    promptTemplate:
      "Cleanly remove distracting background people or clutter while keeping the subject completely untouched.",
  },
  {
    value: "retouch",
    label: "Pro Portrait",
    promptTemplate:
      "Apply subtle editorial portrait retouching with natural skin texture and subtle bokeh depth.",
  },
];

export function PhotoEditorView({
  user,
  onProjectSaved,
  onDownloadSaved,
  onToast,
}: {
  user: UserProfile;
  onProjectSaved: () => void;
  onDownloadSaved: () => void;
  onToast: (msg: string) => void;
}) {
  const [sourceImage, setSourceImage] = useState<EncodedImage | null>(null);
  const [selectedTool, setSelectedTool] = useState("replace_bg");
  const [instruction, setInstruction] = useState(EDIT_TOOLS[0].promptTemplate);
  const [edited, setEdited] = useState<{
    imageBase64: string;
    mimeType: string;
    model: string;
  } | null>(null);
  const [showOriginal, setShowOriginal] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const fileInputRef = useRef<HTMLInputElement | null>(null);

  async function handleUpload(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const encoded = await fileToResizedBase64(file, 1280);
      setSourceImage(encoded);
      setEdited(null);
      setShowOriginal(false);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not load selected photo.");
    }
    e.target.value = "";
  }

  function handleSelectTool(val: string) {
    setSelectedTool(val);
    const tool = EDIT_TOOLS.find((t) => t.value === val);
    if (tool) setInstruction(tool.promptTemplate);
  }

  async function handleApplyEdit(e: React.FormEvent) {
    e.preventDefault();
    if (!sourceImage || !instruction.trim() || loading) return;
    setError(null);
    setLoading(true);
    try {
      const res = await editPhoto({
        imageBase64: sourceImage.base64,
        mimeType: sourceImage.mimeType,
        instruction: `${instruction.trim()} Strictly preserve original facial identity.`,
      });
      setEdited(res);
      setShowOriginal(false);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Photo edit failed.");
    } finally {
      setLoading(false);
    }
  }

  async function handleDownload() {
    if (!edited) return;
    const ext = edited.mimeType.includes("jpeg") ? "jpg" : "png";
    const fileName = `hausa_ai_photo_edit_${Date.now()}.${ext}`;
    const sizeBytes = downloadBase64Media(edited.imageBase64, edited.mimeType, fileName);
    await recordDownload(user, {
      fileName,
      mediaType: "IMAGE",
      provider: edited.model,
      sizeBytes,
    });
    onDownloadSaved();
    onToast(`Saved ${fileName}`);
  }

  async function handleSaveProject() {
    if (!edited) return;
    await saveProject(user, {
      title: `Photo Edit: ${selectedTool.replace("_", " ")}`,
      category: "PHOTO_EDIT",
      prompt: instruction,
      outputSummary: `Edited with ${edited.model} (${selectedTool})`,
      provider: edited.model,
    });
    onProjectSaved();
    onToast("Saved edit details to My Projects.");
  }

  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="Identity-Preserving Editor"
        title="AI Photo Editor"
        subtitle="Swap backgrounds, try traditional Hausa attire, remove unwanted objects, and enhance portraits."
      />

      {error && <ErrorNotice message={error} onDismiss={() => setError(null)} />}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <GlassCard className="p-5 lg:col-span-5">
          <form onSubmit={handleApplyEdit} className="space-y-5">
            <input
              ref={fileInputRef}
              type="file"
              accept="image/*"
              onChange={handleUpload}
              className="hidden"
            />
            <button
              type="button"
              onClick={() => fileInputRef.current?.click()}
              className="flex min-h-[54px] w-full items-center justify-center gap-2 rounded-2xl border border-dashed border-[#38BDF8]/60 bg-[#131B38]/60 px-4 py-3 text-sm font-semibold text-[#38BDF8] transition hover:bg-[#131B38]"
            >
              <ImagePlus className="h-5 w-5" />
              {sourceImage ? `Change Photo (${sourceImage.fileName})` : "Upload Photo from Device"}
            </button>

            <ChipGroup
              label="Editing Mode"
              value={selectedTool}
              onChange={handleSelectTool}
              options={EDIT_TOOLS.map((t) => ({ value: t.value, label: t.label }))}
            />

            <div>
              <label
                htmlFor="photo-edit-instr"
                className="mb-1.5 block text-xs font-semibold tracking-wide text-[#A5B4D4] uppercase"
              >
                Editing Instruction
              </label>
              <textarea
                id="photo-edit-instr"
                rows={4}
                value={instruction}
                onChange={(e) => setInstruction(e.target.value)}
                className="w-full rounded-2xl border border-[#2B3766] bg-[#06070E]/90 p-3.5 text-sm text-white focus:border-[#9353FF] focus:outline-none"
              />
            </div>

            <button
              type="submit"
              disabled={!sourceImage || !instruction.trim() || loading}
              className="flex min-h-[50px] w-full items-center justify-center gap-2 rounded-2xl bg-gradient-to-r from-[#9353FF] to-[#E845D4] px-5 py-3 text-sm font-bold text-white shadow-[0_0_24px_rgba(232,69,212,0.35)] transition hover:brightness-110 disabled:opacity-50"
            >
              <Wand2 className="h-4 w-4" />
              {loading ? "Applying AI Photo Edit..." : "Apply Photo Edit"}
            </button>
          </form>
        </GlassCard>

        <GlassCard highlight className="flex min-h-[440px] flex-col justify-between p-5 lg:col-span-7">
          {!sourceImage ? (
            <div className="flex flex-1 flex-col items-center justify-center rounded-2xl border border-dashed border-[#2B3766] bg-[#06070E]/50 p-8 text-center">
              <Wand2 className="h-10 w-10 text-[#E845D4]" />
              <h3 className="mt-3 font-display text-lg font-bold text-white">
                Upload a Photo to Begin
              </h3>
              <p className="mt-1 max-w-md text-xs text-[#A5B4D4]">
                Works on Android phones, tablets, and desktop browsers. Your original subject
                identity is preserved by the model.
              </p>
            </div>
          ) : (
            <div className="space-y-4">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold tracking-wider text-[#38BDF8] uppercase">
                  {edited ? (showOriginal ? "Showing Original" : "Showing Edited Result") : "Original Photo"}
                </span>
                {edited && (
                  <button
                    type="button"
                    onClick={() => setShowOriginal((v) => !v)}
                    className="inline-flex min-h-[38px] items-center gap-1.5 rounded-xl border border-[#2B3766] bg-[#131B38] px-3 py-1.5 text-xs font-semibold text-white"
                  >
                    <Eye className="h-4 w-4 text-[#38BDF8]" />
                    {showOriginal ? "View Edited" : "Compare Original"}
                  </button>
                )}
              </div>

              <div className="overflow-hidden rounded-2xl border border-[#2B3766] bg-[#06070E]">
                <img
                  src={
                    edited && !showOriginal
                      ? `data:${edited.mimeType};base64,${edited.imageBase64}`
                      : sourceImage.dataUrl
                  }
                  alt="Photo editor canvas"
                  className="mx-auto max-h-[500px] w-full object-contain"
                />
              </div>

              {edited && (
                <div className="flex flex-wrap justify-end gap-2">
                  <button
                    type="button"
                    onClick={handleDownload}
                    className="inline-flex min-h-[42px] items-center gap-1.5 rounded-xl bg-gradient-to-r from-[#9353FF] to-[#38BDF8] px-4 py-2 text-xs font-bold text-white"
                  >
                    <Download className="h-4 w-4" />
                    Download PNG
                  </button>
                  <button
                    type="button"
                    onClick={handleSaveProject}
                    className="inline-flex min-h-[42px] items-center gap-1.5 rounded-xl border border-[#2B3766] bg-[#131B38] px-3.5 py-2 text-xs font-semibold text-white hover:border-[#9353FF]"
                  >
                    <BookmarkPlus className="h-4 w-4 text-[#38BDF8]" />
                    Save Project
                  </button>
                </div>
              )}
            </div>
          )}
        </GlassCard>
      </div>
    </div>
  );
}
