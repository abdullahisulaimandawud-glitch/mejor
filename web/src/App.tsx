import React, { useEffect, useState } from "react";
import {
  Clapperboard,
  Download,
  Film,
  FolderKanban,
  Home,
  Image as ImageIcon,
  Menu,
  MessageSquareText,
  Music2,
  Settings,
  User as UserIcon,
  Wand2,
  X,
} from "lucide-react";
import { fetchProviderStatuses, fetchPublicConfig } from "./services/api";
import {
  initFirebaseIfConfigured,
  listDownloads,
  listProjects,
  loadLocalUser,
  loadSettings,
  loadUserProfileFromFirebase,
  removeDownload,
  removeProject,
  saveSettings,
  signOutSession,
  subscribeFirebaseAuth,
  updatePreferredLanguage,
} from "./services/storage";
import {
  CreativeProject,
  DownloadRecord,
  ProviderStatusCard,
  PublicConfigResponse,
  StudioRoute,
  StudioSettings,
  UserProfile,
} from "./types/studio";
import { AuthView } from "./components/AuthView";
import { ChatView } from "./components/ChatView";
import { DashboardView } from "./components/DashboardView";
import { ImageStudioView } from "./components/ImageStudioView";
import {
  DownloadsView,
  ProfileView,
  ProjectsView,
  SettingsView,
} from "./components/LibraryProfileSettings";
import { MusicStudioView } from "./components/MusicStudioView";
import { PhotoEditorView } from "./components/PhotoEditorView";
import { BrandLogo, ToastBanner } from "./components/StudioUi";
import { VideoEditorView } from "./components/VideoEditorView";
import { VideoStudioView } from "./components/VideoStudioView";

interface NavItem {
  route: StudioRoute;
  label: string;
  icon: React.ComponentType<{ className?: string }>;
  group: "create" | "library";
}

const NAV_ITEMS: NavItem[] = [
  { route: "dashboard", label: "Home Studio", icon: Home, group: "create" },
  { route: "chat", label: "Hausa AI Chat", icon: MessageSquareText, group: "create" },
  { route: "video", label: "Video Studio", icon: Clapperboard, group: "create" },
  { route: "image", label: "Image Studio", icon: ImageIcon, group: "create" },
  { route: "music", label: "Music Studio", icon: Music2, group: "create" },
  { route: "photo_editor", label: "Photo Editor", icon: Wand2, group: "create" },
  { route: "video_editor", label: "Video Editor", icon: Film, group: "create" },
  { route: "projects", label: "My Projects", icon: FolderKanban, group: "library" },
  { route: "downloads", label: "Downloads", icon: Download, group: "library" },
  { route: "profile", label: "Profile", icon: UserIcon, group: "library" },
  { route: "settings", label: "Settings", icon: Settings, group: "library" },
];

const MOBILE_TABS: StudioRoute[] = ["dashboard", "chat", "video", "image"];

export function App() {
  const [booting, setBooting] = useState(true);
  const [publicConfig, setPublicConfig] = useState<PublicConfigResponse | null>(null);
  const [user, setUser] = useState<UserProfile | null>(null);
  const [route, setRoute] = useState<StudioRoute>("dashboard");
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  const [providers, setProviders] = useState<ProviderStatusCard[]>([]);
  const [projects, setProjects] = useState<CreativeProject[]>([]);
  const [downloads, setDownloads] = useState<DownloadRecord[]>([]);
  const [settings, setSettings] = useState<StudioSettings>(() => loadSettings());
  const [toast, setToast] = useState<string | null>(null);

  useEffect(() => {
    let unsubAuth: (() => void) | undefined;

    async function bootstrap() {
      try {
        const [cfg, provs] = await Promise.all([
          fetchPublicConfig().catch(() => null),
          fetchProviderStatuses().catch(() => []),
        ]);
        if (cfg) {
          setPublicConfig(cfg);
          const fb = initFirebaseIfConfigured(cfg);
          if (fb.enabled) {
            unsubAuth = subscribeFirebaseAuth(async (fbUser) => {
              if (fbUser) {
                const profile = await loadUserProfileFromFirebase(fbUser);
                setUser(profile);
              } else {
                const local = loadLocalUser();
                setUser(local);
              }
              setBooting(false);
            });
          } else {
            setUser(loadLocalUser());
            setBooting(false);
          }
        } else {
          setUser(loadLocalUser());
          setBooting(false);
        }
        setProviders(provs);
      } catch {
        setUser(loadLocalUser());
        setBooting(false);
      }
    }

    void bootstrap();
    return () => {
      if (unsubAuth) unsubAuth();
    };
  }, []);

  useEffect(() => {
    if (!user) return;
    void refreshLibrary(user);
  }, [user?.userId, user?.mode]);

  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(() => setToast(null), 3500);
    return () => clearTimeout(t);
  }, [toast]);

  async function refreshLibrary(activeUser: UserProfile) {
    const [pList, dList] = await Promise.all([
      listProjects(activeUser),
      listDownloads(activeUser),
    ]);
    setProjects(pList);
    setDownloads(dList);
  }

  function navigateTo(next: StudioRoute) {
    setRoute(next);
    setMobileMenuOpen(false);
    window.scrollTo({ top: 0, behavior: "smooth" });
  }

  async function handleUpdateSettings(next: StudioSettings) {
    setSettings(next);
    saveSettings(next);
    if (user && next.languageMode !== user.preferredLanguage) {
      const updated = await updatePreferredLanguage(user, next.languageMode);
      setUser(updated);
    }
    setToast("Studio settings updated.");
  }

  async function handleSignOut() {
    if (!user) return;
    await signOutSession(user.mode);
    setUser(null);
    setProjects([]);
    setDownloads([]);
    setRoute("dashboard");
  }

  if (booting) {
    return (
      <div className="flex min-h-screen flex-col items-center justify-center gap-4 studio-neon-radial">
        <BrandLogo size={76} />
        <p className="font-display text-sm font-semibold tracking-wider text-[#A5B4D4] uppercase">
          Loading FREE HAUSA AI CHAT VIDEO GENERATOR...
        </p>
      </div>
    );
  }

  if (!user) {
    return (
      <AuthView
        publicConfig={publicConfig}
        onSignedIn={(profile) => {
          setUser(profile);
          setSettings((prev) => ({
            ...prev,
            languageMode: profile.preferredLanguage,
          }));
        }}
      />
    );
  }

  return (
    <div className="min-h-screen studio-neon-radial text-[#F3F6FF]">
      {/* Desktop / Tablet Sidebar Rail */}
      <aside className="fixed inset-y-0 left-0 z-30 hidden w-64 flex-col border-r border-[#2B3766]/70 bg-[#06070E]/95 p-4 backdrop-blur-2xl md:flex">
        <button
          type="button"
          onClick={() => navigateTo("dashboard")}
          className="flex items-center gap-3 rounded-2xl border border-[#9353FF]/30 bg-[#0C1226]/90 p-2.5 text-left transition hover:border-[#9353FF]"
        >
          <BrandLogo size={42} />
          <div className="min-w-0">
            <p className="truncate font-display text-xs font-bold tracking-tight text-white">
              FREE HAUSA AI
            </p>
            <p className="truncate text-[10px] font-semibold text-[#38BDF8]">
              CHAT VIDEO GENERATOR
            </p>
          </div>
        </button>

        <nav className="mt-5 flex-1 space-y-5 overflow-y-auto pr-1">
          <div className="space-y-1">
            <p className="px-3 text-[10px] font-bold tracking-widest text-[#7E8DB5] uppercase">
              Creative Studios
            </p>
            {NAV_ITEMS.filter((i) => i.group === "create").map((item) => {
              const Icon = item.icon;
              const active = route === item.route;
              return (
                <button
                  key={item.route}
                  type="button"
                  onClick={() => navigateTo(item.route)}
                  className={`flex min-h-[42px] w-full items-center gap-3 rounded-xl px-3 py-2 text-xs font-semibold transition ${
                    active
                      ? "bg-gradient-to-r from-[#9353FF]/30 to-[#38BDF8]/20 text-white border border-[#9353FF]/50 shadow-[0_0_16px_rgba(147,83,255,0.28)]"
                      : "text-[#A5B4D4] hover:bg-[#131B38]/70 hover:text-white"
                  }`}
                >
                  <Icon className={`h-4 w-4 ${active ? "text-[#38BDF8]" : ""}`} />
                  <span>{item.label}</span>
                </button>
              );
            })}
          </div>

          <div className="space-y-1">
            <p className="px-3 text-[10px] font-bold tracking-widest text-[#7E8DB5] uppercase">
              Workspace &amp; Account
            </p>
            {NAV_ITEMS.filter((i) => i.group === "library").map((item) => {
              const Icon = item.icon;
              const active = route === item.route;
              return (
                <button
                  key={item.route}
                  type="button"
                  onClick={() => navigateTo(item.route)}
                  className={`flex min-h-[42px] w-full items-center gap-3 rounded-xl px-3 py-2 text-xs font-semibold transition ${
                    active
                      ? "bg-gradient-to-r from-[#9353FF]/30 to-[#38BDF8]/20 text-white border border-[#9353FF]/50"
                      : "text-[#A5B4D4] hover:bg-[#131B38]/70 hover:text-white"
                  }`}
                >
                  <Icon className={`h-4 w-4 ${active ? "text-[#38BDF8]" : ""}`} />
                  <span>{item.label}</span>
                </button>
              );
            })}
          </div>
        </nav>

        <button
          type="button"
          onClick={() => navigateTo("profile")}
          className="mt-3 flex items-center gap-2.5 rounded-2xl border border-[#2B3766] bg-[#0C1226] p-2.5 text-left hover:border-[#9353FF]"
        >
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-[#131B38] text-[#38BDF8]">
            <UserIcon className="h-4 w-4" />
          </div>
          <div className="min-w-0 flex-1">
            <p className="truncate text-xs font-bold text-white">{user.displayName}</p>
            <p className="truncate text-[10px] text-[#7E8DB5]">
              {user.mode === "firebase" ? "Firebase Sync" : "Browser Studio"}
            </p>
          </div>
        </button>
      </aside>

      {/* Mobile Top Bar */}
      <header className="sticky top-0 z-30 flex items-center justify-between border-b border-[#2B3766]/70 bg-[#06070E]/90 px-4 py-3 backdrop-blur-xl md:hidden">
        <button
          type="button"
          onClick={() => navigateTo("dashboard")}
          className="flex items-center gap-2.5 text-left"
        >
          <BrandLogo size={36} />
          <div>
            <p className="font-display text-xs font-bold text-white">
              FREE HAUSA AI
            </p>
            <p className="text-[10px] font-semibold text-[#38BDF8]">
              CHAT VIDEO GENERATOR
            </p>
          </div>
        </button>
        <button
          type="button"
          onClick={() => setMobileMenuOpen((v) => !v)}
          aria-label="Open studio navigation"
          className="flex h-10 w-10 items-center justify-center rounded-xl border border-[#2B3766] bg-[#0C1226] text-white"
        >
          {mobileMenuOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
        </button>
      </header>

      {/* Mobile Full Navigation Drawer */}
      {mobileMenuOpen && (
        <div className="fixed inset-x-0 top-[61px] bottom-16 z-40 overflow-y-auto border-b border-[#2B3766] bg-[#06070E]/98 p-4 backdrop-blur-2xl md:hidden">
          <div className="grid grid-cols-2 gap-2.5">
            {NAV_ITEMS.map((item) => {
              const Icon = item.icon;
              const active = route === item.route;
              return (
                <button
                  key={item.route}
                  type="button"
                  onClick={() => navigateTo(item.route)}
                  className={`flex min-h-[52px] items-center gap-2.5 rounded-2xl border p-3 text-left text-xs font-semibold ${
                    active
                      ? "border-[#9353FF] bg-[#9353FF]/20 text-white"
                      : "border-[#2B3766] bg-[#0C1226] text-[#D0DBFF]"
                  }`}
                >
                  <Icon className="h-4 w-4 shrink-0 text-[#38BDF8]" />
                  <span>{item.label}</span>
                </button>
              );
            })}
          </div>
        </div>
      )}

      {/* Main Content Area */}
      <main className="mx-auto max-w-7xl px-4 pt-5 pb-24 sm:px-6 md:pl-72 md:pb-12 lg:px-10 lg:pl-72">
        {route === "dashboard" && (
          <DashboardView
            user={user}
            providers={providers}
            recentProjects={projects}
            onNavigate={navigateTo}
            onToast={setToast}
          />
        )}
        {route === "chat" && (
          <ChatView
            user={user}
            defaultLanguage={settings.languageMode}
            autoSpeakReplies={settings.autoSpeakReplies}
            onProjectSaved={() => void refreshLibrary(user)}
            onToast={setToast}
          />
        )}
        {route === "video" && (
          <VideoStudioView
            user={user}
            defaultAspectRatio={settings.defaultAspectRatio}
            providers={providers}
            onProjectSaved={() => void refreshLibrary(user)}
            onDownloadSaved={() => void refreshLibrary(user)}
            onToast={setToast}
          />
        )}
        {route === "image" && (
          <ImageStudioView
            user={user}
            defaultAspectRatio={settings.defaultAspectRatio}
            onProjectSaved={() => void refreshLibrary(user)}
            onDownloadSaved={() => void refreshLibrary(user)}
            onToast={setToast}
          />
        )}
        {route === "music" && (
          <MusicStudioView
            user={user}
            providers={providers}
            onProjectSaved={() => void refreshLibrary(user)}
            onDownloadSaved={() => void refreshLibrary(user)}
            onToast={setToast}
          />
        )}
        {route === "photo_editor" && (
          <PhotoEditorView
            user={user}
            onProjectSaved={() => void refreshLibrary(user)}
            onDownloadSaved={() => void refreshLibrary(user)}
            onToast={setToast}
          />
        )}
        {route === "video_editor" && (
          <VideoEditorView
            user={user}
            onDownloadSaved={() => void refreshLibrary(user)}
            onToast={setToast}
          />
        )}
        {route === "projects" && (
          <ProjectsView
            projects={projects}
            onDelete={async (id) => {
              await removeProject(user, id);
              await refreshLibrary(user);
              setToast("Deleted project.");
            }}
            onToast={setToast}
          />
        )}
        {route === "downloads" && (
          <DownloadsView
            downloads={downloads}
            onDelete={async (id) => {
              await removeDownload(user, id);
              await refreshLibrary(user);
              setToast("Removed download entry.");
            }}
          />
        )}
        {route === "profile" && (
          <ProfileView
            user={user}
            projectCount={projects.length}
            downloadCount={downloads.length}
            onSignOut={handleSignOut}
            onToast={setToast}
          />
        )}
        {route === "settings" && (
          <SettingsView
            settings={settings}
            providers={providers}
            onUpdateSettings={handleUpdateSettings}
          />
        )}
      </main>

      {/* Mobile Bottom Tab Bar */}
      <nav className="fixed inset-x-0 bottom-0 z-30 flex items-center justify-around border-t border-[#2B3766]/80 bg-[#06070E]/95 px-2 py-1.5 backdrop-blur-2xl md:hidden">
        {NAV_ITEMS.filter((i) => MOBILE_TABS.includes(i.route)).map((item) => {
          const Icon = item.icon;
          const active = route === item.route;
          return (
            <button
              key={item.route}
              type="button"
              onClick={() => navigateTo(item.route)}
              className={`flex min-h-[48px] flex-1 flex-col items-center justify-center gap-0.5 rounded-xl text-[10px] font-semibold ${
                active ? "text-[#38BDF8]" : "text-[#8E9DC2]"
              }`}
            >
              <Icon className="h-5 w-5" />
              <span>{item.label.split(" ")[0]}</span>
            </button>
          );
        })}
        <button
          type="button"
          onClick={() => setMobileMenuOpen((v) => !v)}
          className={`flex min-h-[48px] flex-1 flex-col items-center justify-center gap-0.5 rounded-xl text-[10px] font-semibold ${
            !MOBILE_TABS.includes(route) ? "text-[#9353FF]" : "text-[#8E9DC2]"
          }`}
        >
          <Menu className="h-5 w-5" />
          <span>Studios</span>
        </button>
      </nav>

      <ToastBanner text={toast} onClose={() => setToast(null)} />
    </div>
  );
}
