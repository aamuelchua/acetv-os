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
  Users,
  Shield,
} from 'lucide-react';
import { tvApi, type FullTvState } from './api/client';
import type { ContactItem, PhotoFolder, PhotoItem, UserProfile } from './types';
import { DashboardTab } from './components/DashboardTab';
import { ProfilesTab } from './components/ProfilesTab';
import { PhotosTab } from './components/PhotosTab';
import { AppleSyncTab } from './components/AppleSyncTab';
import { DockAppsTab } from './components/DockAppsTab';
import { RemoteTab } from './components/RemoteTab';
import { PwaInstallBanner } from './components/PwaInstallBanner';
import { OnboardingWizard } from './components/OnboardingWizard';
import { ProfileGate } from './components/ProfileGate';
import { AdminView } from './components/AdminView';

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
  const [showProfileGate, setShowProfileGate] = useState<boolean>(false);
  const [showAdmin, setShowAdmin] = useState<boolean>(
    () =>
      window.location.pathname.endsWith('/admin') ||
      new URLSearchParams(window.location.search).get('admin') === '1'
  );
  const [sessionProfileId, setSessionProfileId] = useState<string>(() => {
    const params = new URLSearchParams(window.location.search);
    const fromQr = params.get('profile');
    const sessionToken = params.get('session');
    if (sessionToken) localStorage.setItem('acetv_session_token', sessionToken);
    if (fromQr) {
      localStorage.setItem('acetv_saved_profile_id', fromQr);
      return fromQr;
    }
    return localStorage.getItem('acetv_saved_profile_id') || '';
  });
  const initialAutoSwitchDone = React.useRef(false);

  const notify = (msg: string) => {
    setToast(msg);
    setTimeout(() => setToast(''), 2800);
  };

  const refresh = useCallback(async (overrideProfileId?: string) => {
    const savedId = overrideProfileId || localStorage.getItem('acetv_saved_profile_id') || '';
    const data = await tvApi.getState(savedId || undefined);
    setState(data);

    const params = new URLSearchParams(window.location.search);
    const qrProfile = params.get('profile');
    if (qrProfile && data.profiles.some((p) => p.id === qrProfile)) {
      localStorage.setItem('acetv_saved_profile_id', qrProfile);
      setSessionProfileId(qrProfile);
      setShowProfileGate(false);
      await tvApi.setActiveProfile(qrProfile, data.isDemoMode);
      const refreshed = await tvApi.getState(qrProfile);
      setState(refreshed);
      window.history.replaceState({}, '', window.location.pathname);
      initialAutoSwitchDone.current = true;
      return;
    }

    const effectiveSaved = overrideProfileId || localStorage.getItem('acetv_saved_profile_id') || '';
    const validSaved = effectiveSaved && data.profiles.some((p) => p.id === effectiveSaved);

    if (!validSaved) {
      // No locally saved profile on this phone yet -> show Netflix-style Welcome Home profile gate!
      setSessionProfileId('');
      setShowProfileGate(true);
      return;
    }

    setSessionProfileId(effectiveSaved);
    setShowProfileGate(false);

    // On first load with a saved local profile, automatically switch TV to this user & bind phone IP
    if (!initialAutoSwitchDone.current) {
      initialAutoSwitchDone.current = true;
      if (data.status.activeProfileId !== effectiveSaved) {
        await tvApi.setActiveProfile(effectiveSaved, data.isDemoMode);
        const refreshed = await tvApi.getState(effectiveSaved);
        setState(refreshed);
      } else if (!data.isDemoMode) {
        // Still bind/refresh phone IP silently even if TV is already on this profile
        void tvApi.setActiveProfile(effectiveSaved, false);
      }
    }
  }, []);

  useEffect(() => {
    refresh();
  }, [refresh]);

  // Live 2-second Now Playing sync so AirPlay / HT-A9 music on Web never lags or desyncs from TV
  useEffect(() => {
    if (!state || state.isDemoMode) return;
    const timer = setInterval(async () => {
      const fresh = await tvApi.getNowPlaying(false);
      if (fresh) {
        setState((prev) => (prev ? { ...prev, nowPlaying: fresh } : prev));
      }
    }, 2000);
    return () => clearInterval(timer);
  }, [state?.isDemoMode]);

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

  // Strictly isolate events, reminders, contacts, and personal photos to activeProfile
  const activeBucket = state.profileData?.[activeProfile.id];
  const activeEvents = activeBucket
    ? activeBucket.events
    : activeProfile.id === state.status.activeProfileId
      ? state.events
      : [];
  const activeReminders = activeBucket
    ? activeBucket.reminders
    : activeProfile.id === state.status.activeProfileId
      ? state.reminders
      : [];
  const activeContacts = activeBucket
    ? activeBucket.contacts
    : activeProfile.id === state.status.activeProfileId
      ? state.contacts
      : [];
  const activeFolders = state.folders || [];
  const activePhotos = state.photos;

  const handleSaveProfile = async (profile: UserProfile) => {
    try {
      await tvApi.saveProfile(profile, state.isDemoMode);
      await refresh(profile.id);
      notify(`Saved ${profile.name}`);
    } catch (err) {
      console.error('Failed to save profile:', err);
      notify('Could not save settings — check TV connection');
    }
  };

  const handleDeleteProfile = async (id: string) => {
    try {
      await tvApi.deleteProfile(id, state.isDemoMode);
      await refresh();
      notify('Profile removed');
    } catch (err) {
      console.error('Failed to delete profile:', err);
      notify('Could not remove profile');
    }
  };

  const handleActivateProfile = async (id: string) => {
    try {
      setSessionProfileId(id);
      localStorage.setItem('acetv_saved_profile_id', id);
      setShowProfileGate(false);
      await tvApi.setActiveProfile(id, state.isDemoMode);
      await refresh(id);
      const found = state.profiles.find((p) => p.id === id);
      notify(`Switched TV to ${found?.name || 'profile'}`);
    } catch (err) {
      console.error('Failed to switch profile:', err);
      notify('Could not switch profile on TV');
    }
  };

  const handleUploadPhotos = async (
    files: FileList,
    meta: {
      caption: string;
      location: string;
      folder: string;
      folderIds: string[];
      uploadedBy: string;
      profileId: string;
      includeInScreensaver: boolean;
    }
  ) => {
    for (const file of Array.from(files)) {
      await tvApi.uploadPhoto(file, meta, state.isDemoMode);
    }
    await refresh(activeProfile.id);
    notify(`Uploaded ${files.length} photo${files.length > 1 ? 's' : ''}`);
  };

  const handleSaveFolder = async (folder: PhotoFolder): Promise<PhotoFolder> => {
    const saved = await tvApi.saveFolder(folder, state.isDemoMode);
    await refresh(activeProfile.id);
    notify(`Saved folder "${saved.name}"`);
    return saved;
  };

  const handleDeleteFolder = async (folderId: string) => {
    await tvApi.deleteFolder(folderId, activeProfile.id, state.isDemoMode);
    await refresh(activeProfile.id);
    notify('Folder deleted');
  };

  const handleBatchFolders = async (payload: {
    photoIds: string[];
    addFolderIds?: string[];
    removeFolderIds?: string[];
  }) => {
    await tvApi.batchUpdatePhotoFolders(
      { ...payload, profileId: activeProfile.id },
      state.isDemoMode
    );
    await refresh(activeProfile.id);
    notify('Updated photo folders');
  };

  const handleSetWallpaper = async (photoId: string) => {
    await handleSaveProfile({ ...activeProfile, wallpaperPhotoId: photoId });
  };

  const handleSetScreensaverFolder = async (folderId: string) => {
    await handleSaveProfile({ ...activeProfile, screensaverFolder: folderId });
    const folderName = activeFolders.find((f) => f.id === folderId)?.name;
    notify(folderName ? `Screensaver set to "${folderName}"` : 'Screensaver set to My Photos');
  };

  const handleTogglePersonalCollage = async (enabled: boolean) => {
    await handleSaveProfile({ ...activeProfile, screensaverCollage: enabled });
    notify(enabled ? 'Collage Mode enabled' : 'Collage Mode disabled');
  };

  const handleUpdatePhoto = async (photo: PhotoItem) => {
    await tvApi.updatePhoto(photo, state.isDemoMode);
    await refresh(activeProfile.id);
    notify('Photo updated');
  };

  const handleDeletePhoto = async (id: string) => {
    await tvApi.deletePhoto(id, state.isDemoMode);
    await refresh(activeProfile.id);
    notify('Photo deleted');
  };

  const handleCreateProfileFromContact = async (c: ContactItem) => {
    const newProfile: UserProfile = {
      ...activeProfile,
      id: `profile-${Date.now()}`,
      name: c.nickname || c.fullName.split(' ')[0],
      tvTitle: `${c.nickname || c.fullName.split(' ')[0]}'s TV`,
      avatarEmoji: 'person',
      avatarPhotoUrl: '',
      accentColor: '#A78BFA',
      appleCloud: {
        enabled: false,
        appleId: c.email || '',
        appSpecificPassword: '',
        webcalUrl: '',
        syncCalendar: true,
        syncReminders: true,
        syncContacts: true,
        lastSyncStatus: 'Not configured yet',
      },
      integrations: {
        calendarFeeds: [],
        pinnedNote: '',
        homeAssistantUrl: '',
        homeAssistantToken: '',
        rssFeedName: '',
        rssFeedUrl: '',
      },
    };
    await handleSaveProfile(newProfile);
  };

  const handleCreateProfileFromGate = async (payload: {
    name: string;
    accentColor: string;
    avatarFile?: File;
  }) => {
    const newId = `profile-${Date.now()}`;
    const newProfile: UserProfile = {
      ...activeProfile,
      id: newId,
      name: payload.name,
      tvTitle: `${payload.name}'s TV`,
      avatarEmoji: 'person',
      avatarPhotoUrl: '',
      accentColor: payload.accentColor,
      screensaverFolder: '',
      screensaverCollage: false,
      knownDeviceIps: [],
      appleCloud: {
        enabled: false,
        appleId: '',
        appSpecificPassword: '',
        webcalUrl: '',
        syncCalendar: true,
        syncReminders: true,
        syncContacts: true,
        lastSyncStatus: 'Not configured yet',
      },
      integrations: {
        calendarFeeds: [],
        pinnedNote: '',
        homeAssistantUrl: '',
        homeAssistantToken: '',
        rssFeedName: '',
        rssFeedUrl: '',
      },
    };
    await tvApi.saveProfile(newProfile, state.isDemoMode);
    if (payload.avatarFile) {
      try {
        await tvApi.uploadProfileAvatar(newId, payload.avatarFile, state.isDemoMode);
      } catch (err) {
        console.error('Optional avatar upload failed:', err);
      }
    }
    await handleActivateProfile(newId);
  };

  const showOnboarding =
    forceOnboard || state.status.onboardingCompleted === false;

  if (showAdmin) {
    return (
      <AdminView
        onClose={() => {
          setShowAdmin(false);
          if (window.location.pathname.endsWith('/admin') || window.location.search.includes('admin=1')) {
            window.history.replaceState({}, '', '/');
          }
          void refresh(activeProfile.id);
        }}
        onChanged={async () => {
          await refresh(activeProfile.id);
        }}
      />
    );
  }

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

  if (showProfileGate) {
    return (
      <ProfileGate
        profiles={state.profiles}
        photos={state.photos}
        activeTvProfileId={state.status.activeProfileId}
        matchedByIpProfileId={state.matchedProfileId}
        onSelectProfile={handleActivateProfile}
        onCreateProfile={handleCreateProfileFromGate}
        onOpenAdmin={() => setShowAdmin(true)}
      />
    );
  }

  return (
    <div className="min-h-[100dvh] pb-28">
      {/* Sticky Frosted Top Header (respects iOS/Android notch & Dynamic Island safe area) */}
      <header className="sticky top-0 z-30 pt-safe bg-[#060913]/85 backdrop-blur-2xl border-b border-white/[0.08]">
        <div className="max-w-3xl mx-auto px-safe sm:px-6 h-16 flex items-center justify-between gap-3">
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
              onClick={() => setShowAdmin(true)}
              className="w-9 h-9 rounded-full glass-pill flex items-center justify-center hover:bg-white/15 transition"
              title="Admin Console"
            >
              <Shield className="w-4 h-4 text-sky-300" />
            </button>
            <button
              onClick={() => setShowProfileGate(true)}
              className="w-9 h-9 rounded-full glass-pill flex items-center justify-center hover:bg-white/15 transition"
              title="Switch Profile"
            >
              <Users className="w-4 h-4 text-white/85" />
            </button>
            <button
              onClick={() => void refresh(activeProfile.id)}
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
            events={activeEvents}
            photos={activePhotos}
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
            onSpeakerControl={async (action) => {
              const updated = await tvApi.controlSpeaker(action, state.isDemoMode);
              if (updated) {
                setState((prev) => (prev ? { ...prev, nowPlaying: updated } : prev));
              }
              setTimeout(async () => {
                const followUp = await tvApi.getNowPlaying(state.isDemoMode);
                if (followUp) {
                  setState((prev) => (prev ? { ...prev, nowPlaying: followUp } : prev));
                }
              }, 750);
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
              localStorage.removeItem('acetv_saved_profile_id');
              setSessionProfileId('');
              setForceOnboard(true);
              await refresh();
            }}
          />
        )}

        {tab === 'photos' && (
          <PhotosTab
            photos={activePhotos}
            folders={activeFolders}
            profiles={state.profiles}
            activeProfile={activeProfile}
            onUpload={handleUploadPhotos}
            onSaveFolder={handleSaveFolder}
            onDeleteFolder={handleDeleteFolder}
            onBatchFolders={handleBatchFolders}
            onSetWallpaper={handleSetWallpaper}
            onSetScreensaverFolder={handleSetScreensaverFolder}
            onTogglePersonalCollage={handleTogglePersonalCollage}
            onUpdatePhoto={handleUpdatePhoto}
            onDelete={handleDeletePhoto}
          />
        )}

        {tab === 'calendar' && (
          <AppleSyncTab
            activeProfile={activeProfile}
            events={activeEvents}
            reminders={activeReminders}
            contacts={activeContacts}
            onSaveProfile={handleSaveProfile}
            onSyncApple={async () => {
              const res = await tvApi.syncAppleCloud(activeProfile.id, state.isDemoMode);
              await refresh();
              notify(res.message);
            }}
            onAddReminder={async (title, due) => {
              await tvApi.addLocalReminder(title, due, activeProfile.id, state.isDemoMode);
              await refresh();
              notify(`Reminder added for ${activeProfile.name}`);
            }}
            onToggleReminder={async (id) => {
              await tvApi.toggleReminder(id, activeProfile.id, state.isDemoMode);
              await refresh();
            }}
            onDeleteReminder={async (id) => {
              await tvApi.deleteReminder(id, activeProfile.id, state.isDemoMode);
              await refresh();
              notify('Reminder removed');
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
