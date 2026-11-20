import React, { useCallback, useEffect, useState } from 'react';
import {
  Home,
  Images,
  Calendar,
  LayoutGrid,
  Gamepad2,
  User,
  RefreshCw,
  ArrowLeft,
} from 'lucide-react';
import { tvApi, type FullTvState } from './api/client';
import type { ContactItem, PhotoItem, UserProfile } from './types';
import { DashboardTab } from './components/DashboardTab';
import { ProfilesTab } from './components/ProfilesTab';
import { PhotosTab } from './components/PhotosTab';
import { AppleSyncTab } from './components/AppleSyncTab';
import { DockAppsTab } from './components/DockAppsTab';
import { RemoteTab } from './components/RemoteTab';
import { PwaInstallBanner } from './components/PwaInstallBanner';
import { OnboardingWizard } from './components/OnboardingWizard';

type TabId = 'home' | 'photos' | 'calendar' | 'apps' | 'remote' | 'profiles';

const BOTTOM_TABS: Array<{
  id: Exclude<TabId, 'profiles'>;
  label: string;
  icon: React.ComponentType<{ className?: string }>;
  isCenterHero?: boolean;
}> = [
  { id: 'home', label: 'Home', icon: Home },
  { id: 'photos', label: 'Photos', icon: Images },
  { id: 'remote', label: 'Remote', icon: Gamepad2, isCenterHero: true },
  { id: 'calendar', label: 'Calendar', icon: Calendar },
  { id: 'apps', label: 'Apps', icon: LayoutGrid },
];

function getGreeting(name: string): string {
  const h = new Date().getHours();
  if (h >= 5 && h < 12) return `Good morning, ${name}`;
  if (h >= 12 && h < 18) return `Good afternoon, ${name}`;
  if (h >= 18 && h < 22) return `Good evening, ${name}`;
  return `Welcome back, ${name}`;
}

export default function App() {
  const [state, setState] = useState<FullTvState | null>(null);
  const [tab, setTab] = useState<TabId>('home');
  const [toast, setToast] = useState<string>('');
  const [forceOnboard, setForceOnboard] = useState<boolean>(
    () => new URLSearchParams(window.location.search).get('onboard') === '1'
  );
  const [sessionProfileId, setSessionProfileId] = useState<string>(() => {
    const params = new URLSearchParams(window.location.search);
    const fromQr = params.get('profile');
    const sessionToken = params.get('session');
    if (sessionToken) localStorage.setItem('acetv_session_token', sessionToken);
    if (fromQr) {
      localStorage.setItem('acetv_session_profile', fromQr);
      return fromQr;
    }
    return localStorage.getItem('acetv_session_profile') || '';
  });

  const notify = (msg: string) => {
    setToast(msg);
    setTimeout(() => setToast(''), 2800);
  };

  const refresh = useCallback(async () => {
    const data = await tvApi.getState();
    setState(data);
    const params = new URLSearchParams(window.location.search);
    const qrProfile = params.get('profile');
    if (qrProfile && data.profiles.some((p) => p.id === qrProfile)) {
      setSessionProfileId(qrProfile);
      if (data.status.activeProfileId !== qrProfile) {
        await tvApi.setActiveProfile(qrProfile, data.isDemoMode);
      }
      window.history.replaceState({}, '', window.location.pathname);
    }
  }, []);

  useEffect(() => {
    refresh();
  }, [refresh]);

  if (!state) {
    return (
      <div className="min-h-screen flex items-center justify-center text-white/50 text-sm">
        Connecting to ACE TV…
      </div>
    );
  }

  const activeProfile: UserProfile =
    state.profiles.find((p) => p.id === (sessionProfileId || state.status.activeProfileId)) ||
    state.profiles.find((p) => p.id === state.status.activeProfileId) ||
    state.profiles[0];

  const handleSaveProfile = async (profile: UserProfile) => {
    await tvApi.saveProfile(profile, state.isDemoMode);
    await refresh();
    notify(`Saved ${profile.name}`);
  };

  const handleDeleteProfile = async (id: string) => {
    await tvApi.deleteProfile(id, state.isDemoMode);
    await refresh();
    notify('Profile removed');
  };

  const handleActivateProfile = async (id: string) => {
    setSessionProfileId(id);
    localStorage.setItem('acetv_session_profile', id);
    await tvApi.setActiveProfile(id, state.isDemoMode);
    await refresh();
    const found = state.profiles.find((p) => p.id === id);
    notify(`Switched TV to ${found?.name || 'profile'}`);
  };

  const handleUploadPhotos = async (
    files: FileList,
    meta: {
      caption: string;
      location: string;
      folder: string;
      uploadedBy: string;
      profileId: string;
      includeInScreensaver: boolean;
    }
  ) => {
    for (const file of Array.from(files)) {
      await tvApi.uploadPhoto(file, meta, state.isDemoMode);
    }
    await refresh();
    notify(`Uploaded ${files.length} photo${files.length > 1 ? 's' : ''} to ${meta.folder}`);
  };

  const handleSetWallpaper = async (photoId: string) => {
    await handleSaveProfile({ ...activeProfile, wallpaperPhotoId: photoId });
  };

  const handleSetScreensaverFolder = async (folder: string) => {
    await handleSaveProfile({ ...activeProfile, screensaverFolder: folder });
    notify(folder ? `Screensaver set to "${folder}"` : 'Screensaver set to All Albums');
  };

  const handleUpdatePhoto = async (photo: PhotoItem) => {
    await tvApi.updatePhoto(photo, state.isDemoMode);
    await refresh();
    notify('Photo updated');
  };

  const handleDeletePhoto = async (id: string) => {
    await tvApi.deletePhoto(id, state.isDemoMode);
    await refresh();
    notify('Photo deleted');
  };

  const handleCreateProfileFromContact = async (c: ContactItem) => {
    const newProfile: UserProfile = {
      ...activeProfile,
      id: `profile-${Date.now()}`,
      name: c.nickname || c.fullName.split(' ')[0],
      tvTitle: `${c.nickname || c.fullName.split(' ')[0]}'s TV`,
      avatarEmoji: '',
      accentColor: '#A78BFA',
      appleCloud: {
        ...activeProfile.appleCloud,
        appleId: c.email || '',
        appSpecificPassword: '',
      },
    };
    await handleSaveProfile(newProfile);
  };

  const showOnboarding =
    forceOnboard || state.status.onboardingCompleted === false;

  if (showOnboarding) {
    return (
      <OnboardingWizard
        profile={activeProfile}
        inputs={state.inputs}
        isDemoMode={state.isDemoMode}
        onSaveProfile={handleSaveProfile}
        onRenameInput={async (id, label) => {
          await tvApi.renameInput(id, label, state.isDemoMode);
          await refresh();
        }}
        onRefresh={refresh}
        onFinish={async () => {
          setForceOnboard(false);
          window.history.replaceState({}, '', window.location.pathname);
          await refresh();
          notify('ACE TV is ready!');
        }}
      />
    );
  }

  return (
    <div className="min-h-screen pb-28">
      {/* Sticky Frosted Top Header */}
      <header className="sticky top-0 z-30 bg-[#060913]/85 backdrop-blur-2xl border-b border-white/[0.08]">
        <div className="max-w-3xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between gap-3">
          {tab === 'profiles' ? (
            <button
              onClick={() => setTab('home')}
              className="flex items-center gap-2 text-sm font-medium text-white/85 hover:text-white"
            >
              <ArrowLeft className="w-4 h-4" />
              <span>Personalise</span>
            </button>
          ) : (
            <div className="min-w-0">
              <div className="text-base font-semibold tracking-tight truncate">
                {getGreeting(activeProfile.name)}
              </div>
              <div className="text-[11px] text-white/50 flex items-center gap-1.5">
                <span
                  className={`w-1.5 h-1.5 rounded-full ${
                    state.isDemoMode ? 'bg-amber-400' : 'bg-white/80'
                  }`}
                />
                {state.isDemoMode ? 'Preview Mode' : activeProfile.tvTitle}
              </div>
            </div>
          )}

          <div className="flex items-center gap-2 shrink-0">
            <button
              onClick={refresh}
              className="w-9 h-9 rounded-full glass-pill flex items-center justify-center hover:bg-white/15 transition"
              title="Refresh"
            >
              <RefreshCw className="w-4 h-4 text-white/85" />
            </button>
            <button
              onClick={() => setTab(tab === 'profiles' ? 'home' : 'profiles')}
              className="w-9 h-9 rounded-full glass-pill overflow-hidden flex items-center justify-center hover:border-white/50 transition"
              title="Profiles & Themes"
            >
              {activeProfile.avatarPhotoUrl ? (
                <img
                  src={activeProfile.avatarPhotoUrl}
                  alt={activeProfile.name}
                  className="w-full h-full object-cover"
                />
              ) : (
                <User className="w-4 h-4 text-white/85" />
              )}
            </button>
          </div>
        </div>
      </header>

      {/* Main Content */}
      <main className="max-w-3xl mx-auto px-4 sm:px-6 pt-5">
        <PwaInstallBanner sessionProfileName={activeProfile.name} />

        {tab === 'home' && (
          <DashboardTab
            state={state}
            activeProfile={activeProfile}
            onActivateProfile={handleActivateProfile}
            onSwitchInput={async (id) => {
              await tvApi.switchInput(id, state.isDemoMode);
              notify('Switched TV input');
            }}
            onCommand={async (cmd, val) => {
              await tvApi.sendRemoteCommand(cmd, val, state.isDemoMode);
              await refresh();
              notify(`Sent ${cmd.toLowerCase().replace(/_/g, ' ')}`);
            }}
            onOpenCalendar={() => setTab('calendar')}
            onOpenProfileEditor={() => setTab('profiles')}
          />
        )}

        {tab === 'profiles' && (
          <ProfilesTab
            profiles={state.profiles}
            activeProfileId={activeProfile.id}
            isDemoMode={state.isDemoMode}
            onSaveProfile={handleSaveProfile}
            onDeleteProfile={handleDeleteProfile}
            onActivateProfile={handleActivateProfile}
            onAvatarUploaded={async () => {
              await refresh();
              notify('Profile picture updated');
            }}
            onResetAll={async () => {
              await tvApi.resetAll(state.isDemoMode);
              localStorage.removeItem('acetv_session_profile');
              setSessionProfileId('');
              setForceOnboard(true);
              await refresh();
            }}
          />
        )}

        {tab === 'photos' && (
          <PhotosTab
            photos={state.photos}
            profiles={state.profiles}
            activeProfile={activeProfile}
            onUpload={handleUploadPhotos}
            onSetWallpaper={handleSetWallpaper}
            onSetScreensaverFolder={handleSetScreensaverFolder}
            onUpdatePhoto={handleUpdatePhoto}
            onDelete={handleDeletePhoto}
          />
        )}

        {tab === 'calendar' && (
          <AppleSyncTab
            activeProfile={activeProfile}
            events={state.events}
            reminders={state.reminders}
            contacts={state.contacts}
            onSaveProfile={handleSaveProfile}
            onSyncApple={async () => {
              const res = await tvApi.syncAppleCloud(activeProfile.id, state.isDemoMode);
              await refresh();
              notify(res.message);
            }}
            onAddReminder={async (title, due) => {
              await tvApi.addLocalReminder(title, due, state.isDemoMode);
              await refresh();
              notify('Reminder added');
            }}
            onToggleReminder={async (id) => {
              await tvApi.toggleReminder(id, state.isDemoMode);
              await refresh();
            }}
            onCreateProfileFromContact={handleCreateProfileFromContact}
          />
        )}

        {tab === 'apps' && (
          <DockAppsTab
            activeProfile={activeProfile}
            apps={state.apps}
            inputs={state.inputs}
            onSaveProfile={handleSaveProfile}
            onLaunchApp={async (pkg) => {
              await tvApi.launchApp(pkg, state.isDemoMode);
              notify('Launched on TV');
            }}
            onSwitchInput={async (id) => {
              await tvApi.switchInput(id, state.isDemoMode);
              notify('Switched TV input');
            }}
            onRenameInput={async (id, label) => {
              await tvApi.renameInput(id, label, state.isDemoMode);
              await refresh();
              notify('Input label saved');
            }}
          />
        )}

        {tab === 'remote' && (
          <RemoteTab
            onCommand={async (cmd, val) => {
              await tvApi.sendRemoteCommand(cmd, val, state.isDemoMode);
            }}
          />
        )}
      </main>

      {/* Floating Apple-Style Bottom Tab Navigation Bar with Uniform Concentric Margin */}
      <nav className="fixed bottom-0 inset-x-0 z-40 px-4 pb-safe pt-5 pointer-events-none">
        <div className="max-w-lg mx-auto glass-tabbar rounded-full p-2 grid grid-cols-5 items-center gap-1 pointer-events-auto relative">
          {BOTTOM_TABS.map(({ id, label, icon: Icon, isCenterHero }) => {
            const active = tab === id;
            if (isCenterHero) {
              return (
                <div key={id} className="flex justify-center">
                  <button
                    onClick={() => setTab(id)}
                    aria-label={label}
                    className={`-mt-7 w-16 h-16 rounded-full flex flex-col items-center justify-center gap-1 border transition-all duration-200 shadow-2xl ${
                      active
                        ? 'bg-white text-slate-950 border-white scale-105 ring-4 ring-white/25'
                        : 'bg-[#12192B] text-white border-white/30 hover:bg-white/20 hover:scale-105'
                    }`}
                  >
                    <Icon className="w-6 h-6 stroke-[2.1]" />
                    <span className="text-[10px] font-semibold leading-none">{label}</span>
                  </button>
                </div>
              );
            }
            return (
              <button
                key={id}
                onClick={() => setTab(id)}
                className={`w-full py-2.5 rounded-full flex flex-col items-center justify-center gap-1 transition ${
                  active
                    ? 'bg-white text-slate-950'
                    : 'text-white/65 hover:text-white'
                }`}
              >
                <Icon className="w-5 h-5 stroke-[2]" />
                <span className="text-[11px] font-medium leading-none">{label}</span>
              </button>
            );
          })}
        </div>
      </nav>

      {/* Toast */}
      {toast && (
        <div className="fixed bottom-24 left-1/2 -translate-x-1/2 z-50 glass-tabbar rounded-full px-4 py-2 text-xs font-medium text-white whitespace-nowrap">
          {toast}
        </div>
      )}
    </div>
  );
}
