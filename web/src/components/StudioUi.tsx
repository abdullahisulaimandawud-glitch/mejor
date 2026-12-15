import React, { useState } from "react";
import {
  AlertTriangle,
  Check,
  CheckCircle2,
  CloudOff,
  Copy,
  MessageCircle,
  Share2,
  Sparkles,
  X,
} from "lucide-react";
import { ProviderConnectionStatus } from "../types/studio";
import { shareOrCopyText } from "../utils/media";

export function BrandLogo({
  size = 40,
  className = "",
}: {
  size?: number;
  className?: string;
}) {
  return (
    <div
      className={`relative shrink-0 overflow-hidden rounded-2xl border border-[#9353FF]/60 bg-[#0C1226] shadow-[0_0_24px_rgba(147,83,255,0.45)] ${className}`}
      style={{ width: size, height: size }}
    >
      <img
        src="/assets/neon-logo.jpg"
        alt="FREE HAUSA AI CHAT VIDEO GENERATOR Neon Logo"
        className="h-full w-full object-cover"
      />
    </div>
  );
}

export function ProviderStatusPill({ status }: { status: ProviderConnectionStatus }) {
  if (status === "CONNECTED") {
    return (
      <span className="inline-flex items-center gap-1.5 rounded-full border border-emerald-400/35 bg-emerald-500/15 px-2.5 py-1 text-[11px] font-semibold text-emerald-300">
        <CheckCircle2 className="h-3.5 w-3.5" />
        Connected
      </span>
    );
  }
  return (
    <span className="inline-flex items-center gap-1.5 rounded-full border border-amber-400/35 bg-amber-500/15 px-2.5 py-1 text-[11px] font-semibold text-amber-200">
      <CloudOff className="h-3.5 w-3.5" />
      Backend Setup Needed
    </span>
  );
}

export function GlassCard({
  children,
  className = "",
  highlight = false,
}: {
  children: React.ReactNode;
  className?: string;
  highlight?: boolean;
}) {
  return (
    <div
      className={`rounded-3xl border bg-[#0C1226]/90 backdrop-blur-xl transition ${
        highlight
          ? "border-[#9353FF]/50 shadow-[0_0_32px_-12px_rgba(147,83,255,0.55)]"
          : "border-[#2B3766]/70"
      } ${className}`}
    >
      {children}
    </div>
  );
}

export function SectionHeader({
  eyebrow,
  title,
  subtitle,
  action,
}: {
  eyebrow?: string;
  title: string;
  subtitle?: string;
  action?: React.ReactNode;
}) {
  return (
    <div className="flex flex-wrap items-end justify-between gap-3">
      <div>
        {eyebrow && (
          <div className="mb-1 inline-flex items-center gap-1.5 text-xs font-semibold tracking-wider text-[#38BDF8] uppercase">
            <Sparkles className="h-3.5 w-3.5 text-[#9353FF]" />
            {eyebrow}
          </div>
        )}
        <h2 className="font-display text-2xl font-bold tracking-tight text-[#F3F6FF] sm:text-3xl">
          {title}
        </h2>
        {subtitle && (
          <p className="mt-1 max-w-2xl text-sm text-[#A5B4D4]">{subtitle}</p>
        )}
      </div>
      {action}
    </div>
  );
}

export function ErrorNotice({
  message,
  detail,
  onDismiss,
}: {
  message: string;
  detail?: string;
  onDismiss?: () => void;
}) {
  return (
    <div className="flex items-start justify-between gap-3 rounded-2xl border border-rose-500/40 bg-rose-950/40 px-4 py-3 text-sm text-rose-100">
      <div className="flex items-start gap-2.5">
        <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-rose-400" />
        <div>
          <p className="font-semibold">{message}</p>
          {detail && <p className="mt-0.5 text-xs text-rose-200/80">{detail}</p>}
        </div>
      </div>
      {onDismiss && (
        <button
          type="button"
          onClick={onDismiss}
          aria-label="Dismiss error"
          className="rounded-lg p-1 text-rose-200 hover:bg-rose-500/20"
        >
          <X className="h-4 w-4" />
        </button>
      )}
    </div>
  );
}

export function ChipGroup<T extends string>({
  options,
  value,
  onChange,
  label,
}: {
  options: Array<{ value: T; label: string }>;
  value: T;
  onChange: (val: T) => void;
  label?: string;
}) {
  return (
    <div>
      {label && (
        <p className="mb-2 text-xs font-semibold tracking-wide text-[#A5B4D4] uppercase">
          {label}
        </p>
      )}
      <div className="flex flex-wrap gap-2">
        {options.map((opt) => {
          const active = opt.value === value;
          return (
            <button
              key={opt.value}
              type="button"
              onClick={() => onChange(opt.value)}
              className={`min-h-[40px] rounded-xl border px-3.5 py-1.5 text-xs font-semibold transition sm:text-sm ${
                active
                  ? "border-[#9353FF] bg-gradient-to-r from-[#9353FF]/30 to-[#38BDF8]/25 text-white shadow-[0_0_16px_rgba(147,83,255,0.35)]"
                  : "border-[#2B3766] bg-[#131B38]/60 text-[#A5B4D4] hover:border-[#9353FF]/50 hover:text-white"
              }`}
            >
              {opt.label}
            </button>
          );
        })}
      </div>
    </div>
  );
}

export function ToastBanner({
  text,
  onClose,
}: {
  text: string | null;
  onClose: () => void;
}) {
  if (!text) return null;
  return (
    <div className="fixed right-4 bottom-20 z-50 flex max-w-sm items-center gap-3 rounded-2xl border border-[#38BDF8]/50 bg-[#0C1226]/95 px-4 py-3 text-sm font-medium text-white shadow-2xl backdrop-blur-xl md:bottom-6">
      <CheckCircle2 className="h-4 w-4 shrink-0 text-[#38BDF8]" />
      <span className="flex-1">{text}</span>
      <button
        type="button"
        onClick={onClose}
        aria-label="Close notification"
        className="rounded-lg p-1 text-[#A5B4D4] hover:text-white"
      >
        <X className="h-4 w-4" />
      </button>
    </div>
  );
}

const DEFAULT_SHARE_URL =
  "https://ais-pre-mmowc6cmflfe3dqi2rvg6d-1025041917571.europe-west2.run.app";

export function ShareAppSection({
  onToast,
}: {
  onToast?: (msg: string) => void;
}) {
  const [inviteLang, setInviteLang] = useState<"Bilingual" | "Hausa" | "English">("Bilingual");
  const [copied, setCopied] = useState(false);

  const shareUrl =
    typeof window !== "undefined" &&
    window.location?.origin &&
    !window.location.origin.includes("localhost") &&
    !window.location.origin.includes("127.0.0.1")
      ? window.location.origin
      : DEFAULT_SHARE_URL;

  const inviteMessage =
    inviteLang === "Hausa"
      ? `Gwada FREE HAUSA AI CHAT VIDEO GENERATOR! Yi hira da AI cikin harshen Hausa, kirkiri bidiyo, hotuna, da wakokin Afrobeats kyauta: ${shareUrl}`
      : inviteLang === "English"
        ? `Try FREE HAUSA AI CHAT VIDEO GENERATOR! Create fluent Hausa & English AI chats, cinema video storyboards, images, photo edits, and Afrobeats music: ${shareUrl}`
        : `Gwada FREE HAUSA AI CHAT VIDEO GENERATOR! Fluent Hausa & English AI Chat, Video Storyboards, Nano Banana Images & Afrobeats Music Studio: ${shareUrl}`;

  async function handleWebShare() {
    const mode = await shareOrCopyText("FREE HAUSA AI CHAT VIDEO GENERATOR", inviteMessage);
    if (mode === "copied") {
      setCopied(true);
      setTimeout(() => setCopied(false), 2500);
      onToast?.("Invite link copied to clipboard.");
    } else {
      onToast?.("Share sheet opened.");
    }
  }

  async function handleCopyOnly() {
    if (typeof navigator !== "undefined" && navigator.clipboard) {
      await navigator.clipboard.writeText(inviteMessage);
      setCopied(true);
      setTimeout(() => setCopied(false), 2500);
      onToast?.("Invite link copied!");
    }
  }

  const whatsappUrl = `https://wa.me/?text=${encodeURIComponent(inviteMessage)}`;

  return (
    <GlassCard highlight className="p-5 sm:p-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <BrandLogo size={46} />
          <div>
            <h3 className="font-display text-lg font-bold text-white">
              Share FREE HAUSA AI CHAT VIDEO GENERATOR
            </h3>
            <p className="text-xs text-[#38BDF8]">
              Raba wannan manhaja tare da abokai • Invite creators &amp; friends
            </p>
          </div>
        </div>

        <div className="flex flex-wrap gap-1.5">
          {(["Bilingual", "Hausa", "English"] as const).map((lang) => (
            <button
              key={lang}
              type="button"
              onClick={() => setInviteLang(lang)}
              className={`min-h-[34px] rounded-xl border px-3 py-1 text-xs font-semibold transition ${
                inviteLang === lang
                  ? "border-[#9353FF] bg-[#9353FF]/25 text-white"
                  : "border-[#2B3766] bg-[#06070E]/70 text-[#A5B4D4] hover:text-white"
              }`}
            >
              {lang}
            </button>
          ))}
        </div>
      </div>

      <div className="mt-4 rounded-2xl border border-[#2B3766] bg-[#06070E]/85 p-3.5 text-xs leading-relaxed text-[#D0DBFF]">
        {inviteMessage}
      </div>

      <div className="mt-4 flex flex-wrap gap-2.5">
        <button
          type="button"
          onClick={() => void handleWebShare()}
          className="inline-flex min-h-[44px] items-center gap-2 rounded-2xl bg-gradient-to-r from-[#9353FF] via-[#E845D4] to-[#38BDF8] px-4 py-2 text-xs font-bold text-white shadow-[0_0_20px_rgba(147,83,255,0.4)] transition hover:brightness-110"
        >
          <Share2 className="h-4 w-4" />
          Share App
        </button>
        <button
          type="button"
          onClick={() => void handleCopyOnly()}
          className="inline-flex min-h-[44px] items-center gap-2 rounded-2xl border border-[#2B3766] bg-[#131B38] px-4 py-2 text-xs font-semibold text-white hover:border-[#38BDF8]"
        >
          {copied ? <Check className="h-4 w-4 text-emerald-400" /> : <Copy className="h-4 w-4 text-[#38BDF8]" />}
          {copied ? "Link Copied!" : "Copy Invite Link"}
        </button>
        <a
          href={whatsappUrl}
          target="_blank"
          rel="noopener noreferrer"
          className="inline-flex min-h-[44px] items-center gap-2 rounded-2xl border border-emerald-400/40 bg-emerald-500/15 px-4 py-2 text-xs font-semibold text-emerald-300 hover:bg-emerald-500/25"
        >
          <MessageCircle className="h-4 w-4" />
          Share on WhatsApp
        </a>
      </div>
    </GlassCard>
  );
}
