import React, { useState } from "react";
import {
  Download,
  FolderKanban,
  LogOut,
  Settings,
  Share2,
  ShieldCheck,
  Trash2,
  User as UserIcon,
} from "lucide-react";
import {
  CreativeProject,
  DownloadRecord,
  LanguageMode,
  ProjectCategory,
  ProviderStatusCard,
  StudioSettings,
  UserProfile,
} from "../types/studio";
import { formatBytes, formatRelativeDate, shareOrCopyText } from "../utils/media";
import {
  ChipGroup,
  GlassCard,
  ProviderStatusPill,
  SectionHeader,
  ShareAppSection,
} from "./StudioUi";

export function ProjectsView({
  projects,
  onDelete,
  onToast,
}: {
  projects: CreativeProject[];
  onDelete: (id: string) => void;
  onToast: (msg: string) => void;
}) {
  const [filter, setFilter] = useState<"ALL" | ProjectCategory>("ALL");
  const [selected, setSelected] = useState<CreativeProject | null>(null);

  const visible =
    filter === "ALL" ? projects : projects.filter((p) => p.category === filter);

  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="Studio Workspace"
        title="My Projects"
        subtitle="Saved Hausa chats, video storyboards, artwork prompts, photo edits, and song sheets."
      />

      <ChipGroup
        value={filter}
        onChange={setFilter}
        options={[
          { value: "ALL", label: "All" },
          { value: "CHAT", label: "AI Chat" },
          { value: "VIDEO_SCRIPT", label: "Video Scripts" },
          { value: "IMAGE", label: "Images" },
          { value: "PHOTO_EDIT", label: "Photo Edits" },
          { value: "MUSIC", label: "Music" },
        ]}
      />

      {visible.length === 0 ? (
        <GlassCard className="p-8 text-center">
          <FolderKanban className="mx-auto h-10 w-10 text-[#9353FF]" />
          <p className="mt-3 text-sm text-[#A5B4D4]">
            No projects found in this category yet.
          </p>
        </GlassCard>
      ) : (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {visible.map((p) => (
            <GlassCard key={p.id} className="flex flex-col justify-between p-5">
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span className="rounded-lg bg-[#9353FF]/25 px-2.5 py-1 text-[11px] font-bold text-[#D6B8FF]">
                    {p.category.replace("_", " ")}
                  </span>
                  <span className="text-xs text-[#7E8DB5]">
                    {formatRelativeDate(p.updatedAtMs)}
                  </span>
                </div>
                <h3 className="mt-3 font-display text-lg font-bold text-white">
                  {p.title}
                </h3>
                <p className="mt-1 line-clamp-2 text-xs text-[#A5B4D4]">{p.prompt}</p>
              </div>
              <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-[#2B3766]/60 pt-3">
                <span className="text-[11px] font-semibold text-[#38BDF8]">
                  {p.provider}
                </span>
                <div className="flex gap-2">
                  <button
                    type="button"
                    onClick={() => setSelected(p)}
                    className="rounded-xl border border-[#2B3766] bg-[#131B38] px-3 py-1.5 text-xs font-semibold text-white hover:border-[#9353FF]"
                  >
                    Open
                  </button>
                  <button
                    type="button"
                    onClick={async () => {
                      await shareOrCopyText(p.title, p.outputSummary || p.prompt);
                      onToast("Copied project text.");
                    }}
                    aria-label="Share project"
                    className="rounded-xl border border-[#2B3766] bg-[#131B38] p-2 text-[#A5B4D4] hover:text-white"
                  >
                    <Share2 className="h-3.5 w-3.5" />
                  </button>
                  <button
                    type="button"
                    onClick={() => onDelete(p.id)}
                    aria-label="Delete project"
                    className="rounded-xl border border-rose-500/30 bg-rose-950/30 p-2 text-rose-300 hover:bg-rose-500/20"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </div>
              </div>
            </GlassCard>
          ))}
        </div>
      )}

      {selected && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4 backdrop-blur-sm">
          <GlassCard highlight className="max-h-[82vh] w-full max-w-2xl overflow-y-auto p-6">
            <div className="flex items-start justify-between gap-3">
              <div>
                <span className="text-xs font-bold text-[#38BDF8]">
                  {selected.category.replace("_", " ")} • {selected.provider}
                </span>
                <h3 className="mt-1 font-display text-xl font-bold text-white">
                  {selected.title}
                </h3>
              </div>
              <button
                type="button"
                onClick={() => setSelected(null)}
                className="rounded-xl border border-[#2B3766] bg-[#131B38] px-3 py-1.5 text-xs font-semibold text-white"
              >
                Close
              </button>
            </div>
            <div className="mt-4 space-y-3 text-xs">
              <div className="rounded-2xl border border-[#2B3766] bg-[#06070E] p-3.5 text-[#A5B4D4]">
                <strong className="text-white">Prompt: </strong>
                {selected.prompt}
              </div>
              <div className="rounded-2xl border border-[#2B3766] bg-[#06070E] p-4 leading-relaxed whitespace-pre-wrap text-[#F3F6FF]">
                {selected.outputSummary}
              </div>
            </div>
          </GlassCard>
        </div>
      )}
    </div>
  );
}

export function DownloadsView({
  downloads,
  onDelete,
}: {
  downloads: DownloadRecord[];
  onDelete: (id: string) => void;
}) {
  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="Exports"
        title="Download History"
        subtitle="Files exported from your web studios (images, scripts, lyrics, subtitles, and cloud videos)."
      />

      {downloads.length === 0 ? (
        <GlassCard className="p-8 text-center">
          <Download className="mx-auto h-10 w-10 text-[#38BDF8]" />
          <p className="mt-3 text-sm text-[#A5B4D4]">
            No exported files recorded yet.
          </p>
        </GlassCard>
      ) : (
        <div className="space-y-3">
          {downloads.map((dl) => (
            <GlassCard key={dl.id} className="flex flex-wrap items-center justify-between gap-3 p-4">
              <div>
                <p className="font-display text-sm font-bold text-white">{dl.fileName}</p>
                <p className="mt-0.5 text-xs text-[#A5B4D4]">
                  {dl.mediaType} • {dl.provider} • {formatBytes(dl.sizeBytes)} •{" "}
                  {formatRelativeDate(dl.createdAtMs)}
                </p>
              </div>
              <button
                type="button"
                onClick={() => onDelete(dl.id)}
                aria-label="Remove download record"
                className="rounded-xl border border-rose-500/30 bg-rose-950/30 p-2 text-rose-300 hover:bg-rose-500/20"
              >
                <Trash2 className="h-4 w-4" />
              </button>
            </GlassCard>
          ))}
        </div>
      )}
    </div>
  );
}

export function ProfileView({
  user,
  projectCount,
  downloadCount,
  onSignOut,
  onToast,
}: {
  user: UserProfile;
  projectCount: number;
  downloadCount: number;
  onSignOut: () => void;
  onToast?: (msg: string) => void;
}) {
  return (
    <div className="space-y-6">
      <SectionHeader eyebrow="Creator Account" title="User Profile" />
      <GlassCard highlight className="p-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-4">
            {user.photoUrl ? (
              <img
                src={user.photoUrl}
                alt={user.displayName}
                className="h-16 w-16 rounded-2xl border border-[#9353FF]/60 object-cover"
              />
            ) : (
              <div className="flex h-16 w-16 items-center justify-center rounded-2xl border border-[#9353FF]/60 bg-[#131B38] text-[#38BDF8]">
                <UserIcon className="h-8 w-8" />
              </div>
            )}
            <div>
              <h3 className="font-display text-xl font-bold text-white">
                {user.displayName}
              </h3>
              {user.email && <p className="text-xs text-[#A5B4D4]">{user.email}</p>}
              <p className="mt-1 inline-flex items-center gap-1.5 rounded-full border border-[#38BDF8]/35 bg-[#38BDF8]/10 px-2.5 py-0.5 text-[11px] font-semibold text-[#38BDF8]">
                <ShieldCheck className="h-3.5 w-3.5" />
                {user.mode === "firebase" ? "Google + Cloud Firestore" : "Local Browser Workspace"}
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onSignOut}
            className="inline-flex min-h-[44px] items-center gap-2 rounded-2xl border border-rose-500/40 bg-rose-950/35 px-4 py-2 text-xs font-bold text-rose-200 hover:bg-rose-500/25"
          >
            <LogOut className="h-4 w-4" />
            Sign Out
          </button>
        </div>

        <div className="mt-6 grid grid-cols-2 gap-4 sm:grid-cols-3">
          <div className="rounded-2xl border border-[#2B3766] bg-[#06070E]/75 p-4">
            <p className="text-xs text-[#A5B4D4]">Saved Projects</p>
            <p className="mt-1 font-display text-2xl font-bold text-white">{projectCount}</p>
          </div>
          <div className="rounded-2xl border border-[#2B3766] bg-[#06070E]/75 p-4">
            <p className="text-xs text-[#A5B4D4]">Exports</p>
            <p className="mt-1 font-display text-2xl font-bold text-white">{downloadCount}</p>
          </div>
          <div className="col-span-2 rounded-2xl border border-[#2B3766] bg-[#06070E]/75 p-4 sm:col-span-1">
            <p className="text-xs text-[#A5B4D4]">Default Language</p>
            <p className="mt-1 font-display text-lg font-bold text-[#38BDF8]">
              {user.preferredLanguage}
            </p>
          </div>
        </div>
      </GlassCard>

      <ShareAppSection onToast={onToast} />
    </div>
  );
}

export function SettingsView({
  settings,
  providers,
  onUpdateSettings,
}: {
  settings: StudioSettings;
  providers: ProviderStatusCard[];
  onUpdateSettings: (next: StudioSettings) => void;
}) {
  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="Studio Configuration"
        title="Settings &amp; Provider Health"
        subtitle="Preferences are saved locally; AI API keys are protected on the Cloud Run server."
      />

      <GlassCard className="p-5 space-y-5">
        <div className="flex items-center gap-2">
          <Settings className="h-5 w-5 text-[#9353FF]" />
          <h3 className="font-display text-base font-bold text-white">Studio Preferences</h3>
        </div>

        <ChipGroup
          label="Default AI Language"
          value={settings.languageMode}
          onChange={(languageMode: LanguageMode) =>
            onUpdateSettings({ ...settings, languageMode })
          }
          options={[
            { value: "BILINGUAL", label: "Hausa + English" },
            { value: "HAUSA", label: "Hausa Zalla" },
            { value: "ENGLISH", label: "English" },
          ]}
        />

        <ChipGroup
          label="Default Video / Image Aspect Ratio"
          value={settings.defaultAspectRatio}
          onChange={(defaultAspectRatio) =>
            onUpdateSettings({ ...settings, defaultAspectRatio })
          }
          options={[
            { value: "9:16", label: "9:16 Vertical" },
            { value: "16:9", label: "16:9 Widescreen" },
            { value: "1:1", label: "1:1 Square" },
          ]}
        />

        <label className="flex cursor-pointer items-center justify-between rounded-2xl border border-[#2B3766] bg-[#06070E]/75 px-4 py-3">
          <div>
            <p className="text-xs font-bold text-white">Auto-Speak Hausa AI Replies</p>
            <p className="text-[11px] text-[#A5B4D4]">
              Automatically reads incoming chat replies aloud using browser speech synthesis.
            </p>
          </div>
          <input
            type="checkbox"
            checked={settings.autoSpeakReplies}
            onChange={(e) =>
              onUpdateSettings({ ...settings, autoSpeakReplies: e.target.checked })
            }
            className="h-5 w-5 accent-[#9353FF]"
          />
        </label>
      </GlassCard>

      <GlassCard className="p-5 space-y-3">
        <h3 className="font-display text-base font-bold text-white">
          Server-Side AI Provider Keys &amp; Endpoints
        </h3>
        <p className="text-xs text-[#A5B4D4]">
          API secrets (<code className="text-white">GEMINI_API_KEY</code>,{" "}
          <code className="text-white">KLING_API_KEY</code>,{" "}
          <code className="text-white">RUNWAY_API_KEY</code>,{" "}
          <code className="text-white">LYRIA_API_KEY</code>) are never sent to the browser. Configure
          them in Google Cloud Run environment variables.
        </p>
        <div className="space-y-2.5 pt-2">
          {providers.map((p) => (
            <div
              key={p.id}
              className="flex flex-wrap items-center justify-between gap-2 rounded-2xl border border-[#2B3766] bg-[#06070E]/75 p-3.5"
            >
              <div>
                <p className="text-sm font-bold text-white">{p.name}</p>
                <p className="text-xs text-[#A5B4D4]">{p.detail}</p>
              </div>
              <ProviderStatusPill status={p.status} />
            </div>
          ))}
        </div>
      </GlassCard>
    </div>
  );
}
