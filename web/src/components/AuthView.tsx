import React, { useState } from "react";
import { ArrowRight, Globe2, ShieldCheck, Sparkles } from "lucide-react";
import { LanguageMode, PublicConfigResponse, UserProfile } from "../types/studio";
import { createLocalUser, signInWithGoogleFirebase } from "../services/storage";
import { BrandLogo, ChipGroup, ErrorNotice } from "./StudioUi";

export function AuthView({
  publicConfig,
  onSignedIn,
}: {
  publicConfig: PublicConfigResponse | null;
  onSignedIn: (profile: UserProfile) => void;
}) {
  const [nameInput, setNameInput] = useState("Hausa Creator");
  const [language, setLanguage] = useState<LanguageMode>("BILINGUAL");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const firebaseReady = Boolean(publicConfig?.firebaseEnabled);

  async function handleGoogleLogin() {
    setError(null);
    setLoading(true);
    try {
      const profile = await signInWithGoogleFirebase();
      onSignedIn(profile);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Google Sign-In failed.");
    } finally {
      setLoading(false);
    }
  }

  function handleLocalWorkspace(e: React.FormEvent) {
    e.preventDefault();
    const profile = createLocalUser(nameInput, language);
    onSignedIn(profile);
  }

  return (
    <div className="relative flex min-h-screen items-center justify-center overflow-hidden px-4 py-10 studio-neon-radial">
      <img
        src="/assets/auth-backdrop.jpg"
        alt=""
        className="pointer-events-none absolute inset-0 h-full w-full object-cover opacity-25 mix-blend-screen"
      />
      <div className="relative z-10 w-full max-w-lg rounded-[32px] border border-[#9353FF]/45 bg-[#0C1226]/90 p-6 shadow-[0_24px_80px_rgba(147,83,255,0.35)] backdrop-blur-2xl sm:p-9">
        <div className="flex flex-col items-center text-center">
          <BrandLogo size={84} className="mb-5" />
          <span className="inline-flex items-center gap-1.5 rounded-full border border-[#38BDF8]/40 bg-[#38BDF8]/10 px-3 py-1 text-xs font-semibold text-[#38BDF8]">
            <Sparkles className="h-3.5 w-3.5" />
            Barka da zuwa • Next-Gen Hausa Creative AI
          </span>
          <h1 className="mt-4 font-display text-2xl font-bold tracking-tight text-white sm:text-3xl">
            FREE HAUSA AI CHAT VIDEO GENERATOR
          </h1>
          <p className="mt-2 text-sm text-[#A5B4D4]">
            Fluent Hausa &amp; English Chat, Cinematic Video Storyboards &amp; Veo Rendering,
            Nano Banana Image Studio, Music Composition, Photo &amp; Video Editing.
          </p>
        </div>

        {error && (
          <div className="mt-5">
            <ErrorNotice message={error} onDismiss={() => setError(null)} />
          </div>
        )}

        <div className="mt-7 space-y-5">
          {firebaseReady ? (
            <button
              type="button"
              onClick={handleGoogleLogin}
              disabled={loading}
              className="flex min-h-[52px] w-full items-center justify-center gap-3 rounded-2xl bg-gradient-to-r from-[#9353FF] via-[#7B42F6] to-[#38BDF8] px-5 py-3.5 text-sm font-bold text-white shadow-[0_0_28px_rgba(147,83,255,0.45)] transition hover:brightness-110 disabled:opacity-60"
            >
              <ShieldCheck className="h-5 w-5" />
              {loading ? "Signing in with Google..." : "Continue with Google (Cloud Firestore Sync)"}
            </button>
          ) : (
            <div className="rounded-2xl border border-[#2B3766] bg-[#131B38]/60 p-4 text-xs text-[#A5B4D4]">
              <div className="flex items-center gap-2 font-semibold text-[#38BDF8]">
                <Globe2 className="h-4 w-4" />
                Browser Workspace Mode Active
              </div>
              <p className="mt-1 leading-relaxed">
                Firebase Web credentials (<code className="text-white">FIREBASE_WEB_API_KEY</code> &amp;{" "}
                <code className="text-white">FIREBASE_WEB_APP_ID</code>) are optional. Enter your
                creator name below to start immediately using local browser persistence, while AI
                calls run securely through the server.
              </p>
            </div>
          )}

          <form onSubmit={handleLocalWorkspace} className="space-y-4">
            <div>
              <label
                htmlFor="creator-name"
                className="mb-1.5 block text-xs font-semibold tracking-wide text-[#A5B4D4] uppercase"
              >
                Creator Name
              </label>
              <input
                id="creator-name"
                type="text"
                value={nameInput}
                onChange={(e) => setNameInput(e.target.value)}
                placeholder="e.g., Amina Kano / Musa Studios"
                maxLength={80}
                className="min-h-[48px] w-full rounded-2xl border border-[#2B3766] bg-[#06070E]/90 px-4 text-sm text-white placeholder-[#6D7DA6] focus:border-[#9353FF] focus:outline-none"
              />
            </div>

            <ChipGroup
              label="Preferred Studio Language"
              value={language}
              onChange={setLanguage}
              options={[
                { value: "BILINGUAL", label: "Hausa + English" },
                { value: "HAUSA", label: "Hausa Zalla" },
                { value: "ENGLISH", label: "English Only" },
              ]}
            />

            <button
              type="submit"
              className={`flex min-h-[50px] w-full items-center justify-center gap-2 rounded-2xl px-5 py-3 text-sm font-bold transition ${
                firebaseReady
                  ? "border border-[#2B3766] bg-[#131B38] text-white hover:border-[#9353FF]"
                  : "bg-gradient-to-r from-[#9353FF] via-[#7B42F6] to-[#38BDF8] text-white shadow-[0_0_28px_rgba(147,83,255,0.45)] hover:brightness-110"
              }`}
            >
              <span>Enter Creative Studio</span>
              <ArrowRight className="h-4 w-4" />
            </button>
          </form>
        </div>
      </div>
    </div>
  );
}
