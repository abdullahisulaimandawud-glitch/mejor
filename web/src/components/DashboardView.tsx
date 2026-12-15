import React from "react";
import {
  ArrowUpRight,
  Clapperboard,
  Film,
  FolderKanban,
  Image as ImageIcon,
  MessageSquareText,
  Music2,
  Sparkles,
  Wand2,
} from "lucide-react";
import {
  CreativeProject,
  ProviderStatusCard,
  StudioRoute,
  UserProfile,
} from "../types/studio";
import { formatRelativeDate } from "../utils/media";
import { GlassCard, ProviderStatusPill, SectionHeader, ShareAppSection } from "./StudioUi";

interface StudioCardMeta {
  route: StudioRoute;
  title: string;
  subtitle: string;
  tag: string;
  accent: string;
  icon: React.ComponentType<{ className?: string }>;
}

const STUDIO_CARDS: StudioCardMeta[] = [
  {
    route: "chat",
    title: "Hausa AI Chat Assistant",
    subtitle: "Fluent Nigerian Hausa & English reasoning, voice mic input, TTS & vision.",
    tag: "Gemini Chat",
    accent: "from-[#9353FF]/30 to-[#38BDF8]/15 border-[#9353FF]/45",
    icon: MessageSquareText,
  },
  {
    route: "video",
    title: "AI Video Generator",
    subtitle: "African & Hausa film storyboards, keyframes, Veo / Kling / Runway adapters.",
    tag: "Veo + Director",
    accent: "from-[#38BDF8]/30 to-[#9353FF]/15 border-[#38BDF8]/45",
    icon: Clapperboard,
  },
  {
    route: "image",
    title: "AI Image Generator",
    subtitle: "Photorealistic portraits, 3D characters, Hausa attire & consistency.",
    tag: "Nano Banana",
    accent: "from-[#E845D4]/25 to-[#9353FF]/15 border-[#E845D4]/45",
    icon: ImageIcon,
  },
  {
    route: "music",
    title: "AI Music Generator",
    subtitle: "Traditional Hausa, Afrobeats, R&B, Hip-Hop & Gospel songwriting + Lyria.",
    tag: "Songwriter + Lyria",
    accent: "from-emerald-500/25 to-[#38BDF8]/15 border-emerald-400/40",
    icon: Music2,
  },
  {
    route: "photo_editor",
    title: "AI Photo Editor",
    subtitle: "Swap backgrounds, change attire, enhance portraits & remove objects.",
    tag: "Identity Lock",
    accent: "from-amber-500/25 to-[#E845D4]/15 border-amber-400/40",
    icon: Wand2,
  },
  {
    route: "video_editor",
    title: "AI Video Editor",
    subtitle: "Browser video preview, bilingual Hausa/English subtitles & sound cues.",
    tag: "Subtitle Studio",
    accent: "from-indigo-500/30 to-[#9353FF]/15 border-indigo-400/45",
    icon: Film,
  },
];

export function DashboardView({
  user,
  providers,
  recentProjects,
  onNavigate,
  onToast,
}: {
  user: UserProfile;
  providers: ProviderStatusCard[];
  recentProjects: CreativeProject[];
  onNavigate: (route: StudioRoute) => void;
  onToast?: (msg: string) => void;
}) {
  return (
    <div className="space-y-8">
      {/* Hero Studio Banner */}
      <div className="relative overflow-hidden rounded-[32px] border border-[#9353FF]/45 bg-[#0C1226] shadow-[0_24px_64px_-20px_rgba(147,83,255,0.5)]">
        <img
          src="/assets/hero-studio.jpg"
          alt="Free Hausa AI Creative Studio Backdrop"
          className="absolute inset-0 h-full w-full object-cover opacity-45"
        />
        <div className="absolute inset-0 bg-gradient-to-r from-[#06070E]/95 via-[#0C1226]/80 to-[#06070E]/45" />
        <div className="relative z-10 flex flex-col justify-between gap-6 p-6 sm:p-9 lg:flex-row lg:items-center">
          <div className="max-w-2xl">
            <span className="inline-flex items-center gap-2 rounded-full border border-[#38BDF8]/40 bg-[#38BDF8]/15 px-3 py-1 text-xs font-semibold text-[#38BDF8]">
              <Sparkles className="h-3.5 w-3.5" />
              Sannu {user.displayName} • All-In-One Creative Suite
            </span>
            <h1 className="mt-3 font-display text-2xl font-bold tracking-tight text-white sm:text-4xl">
              FREE HAUSA AI CHAT VIDEO GENERATOR
            </h1>
            <p className="mt-2.5 text-sm leading-relaxed text-[#D0DBFF] sm:text-base">
              Generate fluent Hausa &amp; English scripts, AI films, photorealistic portraits,
              Afrobeats &amp; Hausa tracks, and smart photo/video edits—built for phones,
              tablets, and desktops.
            </p>
            <div className="mt-5 flex flex-wrap gap-3">
              <button
                type="button"
                onClick={() => onNavigate("chat")}
                className="min-h-[46px] rounded-2xl bg-gradient-to-r from-[#9353FF] to-[#38BDF8] px-5 py-2.5 text-sm font-bold text-white shadow-[0_0_24px_rgba(147,83,255,0.45)] transition hover:brightness-110"
              >
                Open Hausa AI Chat
              </button>
              <button
                type="button"
                onClick={() => onNavigate("video")}
                className="min-h-[46px] rounded-2xl border border-[#38BDF8]/50 bg-[#0C1226]/80 px-5 py-2.5 text-sm font-semibold text-[#F3F6FF] transition hover:border-[#9353FF] hover:bg-[#131B38]"
              >
                Launch Video Studio
              </button>
            </div>
          </div>

          <div className="flex shrink-0 items-center gap-4 self-start rounded-3xl border border-[#9353FF]/40 bg-[#06070E]/75 p-4 backdrop-blur-xl lg:self-center">
            <img
              src="/assets/neon-logo.jpg"
              alt="Neon Logo"
              className="h-16 w-16 rounded-2xl border border-[#9353FF]/60 object-cover sm:h-20 sm:w-20"
            />
            <div>
              <p className="text-xs font-semibold tracking-wider text-[#38BDF8] uppercase">
                Active Storage
              </p>
              <p className="mt-0.5 font-display text-base font-bold text-white">
                {user.mode === "firebase" ? "Firebase Cloud Sync" : "Browser Workspace"}
              </p>
              <p className="text-xs text-[#A5B4D4]">
                {recentProjects.length} saved project{recentProjects.length === 1 ? "" : "s"}
              </p>
            </div>
          </div>
        </div>
      </div>

      {/* Creative Studios Grid */}
      <section className="space-y-4">
        <SectionHeader
          eyebrow="Creative Studios"
          title="Select an AI Workspace"
          subtitle="Every studio runs through secure server-side API endpoints."
        />
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {STUDIO_CARDS.map((card) => {
            const Icon = card.icon;
            return (
              <button
                key={card.route}
                type="button"
                onClick={() => onNavigate(card.route)}
                className={`group flex flex-col justify-between rounded-3xl border bg-gradient-to-br p-5 text-left transition hover:-translate-y-0.5 hover:shadow-[0_14px_38px_-14px_rgba(147,83,255,0.55)] ${card.accent}`}
              >
                <div>
                  <div className="flex items-center justify-between gap-2">
                    <div className="flex h-11 w-11 items-center justify-center rounded-2xl bg-[#06070E]/70 text-white">
                      <Icon className="h-5 w-5 text-[#38BDF8]" />
                    </div>
                    <span className="rounded-full border border-white/15 bg-[#06070E]/60 px-2.5 py-1 text-[11px] font-semibold text-[#D0DBFF]">
                      {card.tag}
                    </span>
                  </div>
                  <h3 className="mt-4 font-display text-lg font-bold text-white">
                    {card.title}
                  </h3>
                  <p className="mt-1.5 text-sm leading-relaxed text-[#C7D2FE]">
                    {card.subtitle}
                  </p>
                </div>
                <div className="mt-4 flex items-center gap-1.5 text-xs font-bold text-[#38BDF8] group-hover:text-white">
                  <span>Open Studio</span>
                  <ArrowUpRight className="h-4 w-4 transition group-hover:translate-x-0.5 group-hover:-translate-y-0.5" />
                </div>
              </button>
            );
          })}
        </div>
      </section>

      {/* Live AI Provider Matrix */}
      <section className="space-y-4">
        <SectionHeader
          eyebrow="Server Architecture"
          title="Live AI Provider Status"
          subtitle="Keys remain hidden in server environment variables; capabilities update automatically."
        />
        <div className="grid grid-cols-1 gap-3 md:grid-cols-2 xl:grid-cols-3">
          {providers.map((p) => (
            <GlassCard key={p.id} className="p-4">
              <div className="flex items-start justify-between gap-3">
                <div>
                  <h3 className="font-display text-base font-bold text-white">{p.name}</h3>
                  <p className="mt-0.5 text-xs text-[#38BDF8]">{p.capability}</p>
                </div>
                <ProviderStatusPill status={p.status} />
              </div>
              <p className="mt-3 text-xs leading-relaxed text-[#A5B4D4]">{p.detail}</p>
            </GlassCard>
          ))}
        </div>
      </section>

      {/* Recent Projects */}
      <section className="space-y-4">
        <SectionHeader
          eyebrow="Library"
          title="Recent Creations"
          action={
            <button
              type="button"
              onClick={() => onNavigate("projects")}
              className="inline-flex min-h-[40px] items-center gap-1.5 rounded-xl border border-[#2B3766] bg-[#131B38]/70 px-3.5 py-2 text-xs font-semibold text-white hover:border-[#9353FF]"
            >
              <FolderKanban className="h-4 w-4 text-[#38BDF8]" />
              View All Projects
            </button>
          }
        />
        {recentProjects.length === 0 ? (
          <GlassCard className="p-6 text-center text-sm text-[#A5B4D4]">
            Your saved scripts, images, song compositions, and storyboards will appear here.
          </GlassCard>
        ) : (
          <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
            {recentProjects.slice(0, 4).map((proj) => (
              <GlassCard key={proj.id} className="p-4">
                <div className="flex items-center justify-between gap-2">
                  <span className="rounded-lg bg-[#9353FF]/20 px-2.5 py-1 text-[11px] font-bold text-[#D6B8FF]">
                    {proj.category.replace("_", " ")}
                  </span>
                  <span className="text-xs text-[#7E8DB5]">
                    {formatRelativeDate(proj.updatedAtMs)}
                  </span>
                </div>
                <h4 className="mt-2.5 line-clamp-1 font-display text-base font-bold text-white">
                  {proj.title}
                </h4>
                <p className="mt-1 line-clamp-2 text-xs text-[#A5B4D4]">{proj.prompt}</p>
              </GlassCard>
            ))}
          </div>
        )}
      </section>

      {/* Share App Section */}
      <section className="space-y-4">
        <SectionHeader
          eyebrow="Community"
          title="Share App With Creators"
          subtitle="Invite friends on Android, tablet, or desktop to create in Hausa and English."
        />
        <ShareAppSection onToast={onToast} />
      </section>
    </div>
  );
}
