import type {
  CalendarEvent,
  ContactItem,
  InstalledApp,
  NowPlayingInfo,
  PhotoFolder,
  PhotoItem,
  ProfileDataBucket,
  ReminderItem,
  TvInputItem,
  TvStatus,
  UserProfile,
} from '../types';
import { extractExifGps, parseGpsString, reverseGeocode } from '../utils/exifGps';

export interface FullTvState {
  status: TvStatus;
  profiles: UserProfile[];
  photos: PhotoItem[];
  folders?: PhotoFolder[];
  apps: InstalledApp[];
  inputs: TvInputItem[];
  events: CalendarEvent[];
  reminders: ReminderItem[];
  contacts: ContactItem[];
  profileData?: Record<string, ProfileDataBucket>;
  nowPlaying?: NowPlayingInfo;
  clientIp?: string;
  matchedProfileId?: string;
  isDemoMode: boolean;
}

const DEMO_STATE: FullTvState = {
  isDemoMode: true,
  status: {
    deviceName: 'Living Room TV',
    tvModel: 'SONY KD-55X9500H',
    ipAddress: '192.168.53.225',
    serverPort: 8080,
    activeProfileId: 'default-primary',
    screensaverActive: false,
    sleepTimerMinutes: 0,
    weatherSummary: 'Mostly Clear',
    weatherTemp: '29°C',
    onboardingCompleted: true,
    onboardingStep: 0,
    appVersion: '1.0.0',
  },
  profiles: [
    {
      id: 'default-primary',
      name: 'John',
      tvTitle: 'ACE TV',
      avatarEmoji: 'person',
      accentColor: '#38BDF8',
      layoutStyle: 'CLASSIC_RIGHT',
      themePreset: 'LIQUID_GLASS_DARK',
      use24HourClock: false,
      show7DayForecast: true,
      showAgendaWidget: true,
      showInputsBar: true,
      temperatureUnit: 'C',
      weatherCity: 'Singapore',
      weatherLat: 1.3521,
      weatherLon: 103.8198,
      wallpaperPhotoId: 'builtin-atacama',
      screensaverTimeoutMinutes: 5,
      screensaverIntervalSeconds: 20,
      screensaverKenBurns: true,
      screensaverShowClock: true,
      pinnedAppPackages: [
        'com.google.android.youtube.tv',
        'com.netflix.ninja',
        'com.amazon.amazonvideo.livingroom',
        'com.apple.atve.androidtv.appletv',
        'com.disney.disneyplus',
      ],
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
    },
    {
      id: 'profile-guest',
      name: 'Family & Guests',
      tvTitle: 'Living Room',
      avatarEmoji: 'home',
      accentColor: '#A78BFA',
      layoutStyle: 'LOCKSCREEN_LEFT',
      themePreset: 'OCEAN_MIST',
      use24HourClock: true,
      show7DayForecast: false,
      showAgendaWidget: false,
      showInputsBar: true,
      temperatureUnit: 'C',
      weatherCity: 'Singapore',
      weatherLat: 1.3521,
      weatherLon: 103.8198,
      wallpaperPhotoId: 'builtin-twilight',
      screensaverTimeoutMinutes: 3,
      screensaverIntervalSeconds: 15,
      screensaverKenBurns: true,
      screensaverShowClock: true,
      pinnedAppPackages: [
        'com.google.android.youtube.tv',
        'com.netflix.ninja',
        'com.spotify.tv.android',
      ],
      appleCloud: {
        enabled: false,
        appleId: '',
        appSpecificPassword: '',
        webcalUrl: '',
        syncCalendar: false,
        syncReminders: false,
        syncContacts: false,
      },
    },
  ],
  folders: [
    {
      id: 'builtin-landscapes',
      name: 'Landscapes',
      ownerProfileId: '',
      isPublic: true,
      collageEnabled: false,
      createdAt: 'Built-in',
    },
  ],
  photos: [
    {
      id: 'builtin-atacama',
      filename: 'atacama.jpg',
      caption: 'Valle de la Luna',
      location: 'Atacama Desert, Chile',
      folder: 'Landscapes',
      folderIds: ['builtin-landscapes'],
      profileId: '',
      includeInScreensaver: true,
      uploadedAt: 'Built-in',
      url: 'https://images.unsplash.com/photo-1509316975850-ff9c5deb0cd9?w=1920&q=80',
      width: 1920,
      height: 1080,
    },
    {
      id: 'builtin-twilight',
      filename: 'twilight.jpg',
      caption: 'Alpine Twilight Lake',
      location: 'Queenstown, New Zealand',
      folder: 'Landscapes',
      folderIds: ['builtin-landscapes'],
      profileId: '',
      includeInScreensaver: true,
      uploadedAt: 'Built-in',
      url: 'https://images.unsplash.com/photo-1506744038136-46273834b3fb?w=1920&q=80',
      width: 1920,
      height: 1080,
    },
  ],
  apps: [
    { packageName: 'com.google.android.youtube.tv', label: 'YouTube', isTvApp: true, iconUrl: '' },
    { packageName: 'com.netflix.ninja', label: 'Netflix', isTvApp: true, iconUrl: '' },
    { packageName: 'com.amazon.amazonvideo.livingroom', label: 'Prime Video', isTvApp: true, iconUrl: '' },
    { packageName: 'com.apple.atve.androidtv.appletv', label: 'Apple TV+', isTvApp: true, iconUrl: '' },
    { packageName: 'com.disney.disneyplus', label: 'Disney+', isTvApp: true, iconUrl: '' },
    { packageName: 'com.spotify.tv.android', label: 'Spotify', isTvApp: true, iconUrl: '' },
    { packageName: 'org.videolan.vlc', label: 'VLC', isTvApp: true, iconUrl: '' },
  ],
  inputs: [
    { id: 'hdmi1', label: 'HDMI 1', customLabel: 'PlayStation 5', type: 'HDMI', connected: true },
    { id: 'hdmi2', label: 'HDMI 2', customLabel: 'Mac Studio', type: 'HDMI', connected: true },
    { id: 'hdmi3', label: 'HDMI 3 (eARC)', customLabel: 'Sony HT-A9', type: 'HDMI', connected: true },
    { id: 'hdmi4', label: 'HDMI 4', customLabel: 'Nintendo Switch', type: 'HDMI', connected: false },
  ],
  events: [
    {
      id: 'demo-ev-1',
      title: 'Family Dinner',
      startTime: '19:30',
      endTime: '21:00',
      location: 'Home',
      isAllDay: false,
      calendarName: 'Personal',
      source: 'local',
    },
    {
      id: 'demo-ev-2',
      title: 'Movie Night — Dune: Part Two',
      startTime: '21:15',
      endTime: '23:45',
      location: 'Living Room',
      isAllDay: false,
      calendarName: 'Home',
      source: 'local',
    },
  ],
  reminders: [
    {
      id: 'demo-rem-1',
      title: 'Upload family vacation photos to TV screensaver',
      dueDate: 'Today',
      completed: false,
      listName: 'Home',
      priority: 1,
      source: 'local',
    },
    {
      id: 'demo-rem-2',
      title: 'Connect iCloud Calendar & Contacts',
      dueDate: 'Today',
      completed: false,
      listName: 'ACE TV',
      priority: 2,
      source: 'local',
    },
  ],
  contacts: [
    {
      id: 'demo-c-1',
      fullName: 'John Doe',
      nickname: 'John',
      email: 'john@icloud.com',
      phone: '',
      birthday: 'Nov 20',
      source: 'local',
      profileId: 'default-primary',
    },
  ],
  profileData: {
    'default-primary': {
      events: [
        {
          id: 'demo-ev-1',
          title: 'Family Dinner',
          startTime: '19:30',
          endTime: '21:00',
          location: 'Home',
          isAllDay: false,
          calendarName: 'Personal',
          source: 'local',
          profileId: 'default-primary',
        },
        {
          id: 'demo-ev-2',
          title: 'Movie Night — Dune: Part Two',
          startTime: '21:15',
          endTime: '23:45',
          location: 'Living Room',
          isAllDay: false,
          calendarName: 'Home',
          source: 'local',
          profileId: 'default-primary',
        },
      ],
      reminders: [
        {
          id: 'demo-rem-1',
          title: 'Upload family vacation photos to TV screensaver',
          dueDate: 'Today',
          completed: false,
          listName: 'Home',
          priority: 1,
          source: 'local',
          profileId: 'default-primary',
        },
        {
          id: 'demo-rem-2',
          title: 'Connect iCloud Calendar & Contacts',
          dueDate: 'Today',
          completed: false,
          listName: 'ACE TV',
          priority: 2,
          source: 'local',
          profileId: 'default-primary',
        },
      ],
      contacts: [
        {
          id: 'demo-c-1',
          fullName: 'John Doe',
          nickname: 'John',
          email: 'john@icloud.com',
          phone: '',
          birthday: 'Nov 20',
          source: 'local',
          profileId: 'default-primary',
        },
      ],
    },
    'profile-guest': {
      events: [],
      reminders: [],
      contacts: [],
    },
  },
};

let demoStore: FullTvState = structuredClone(DEMO_STATE);

async function apiFetch<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(path, {
    cache: 'no-store',
    ...init,
    headers: {
      ...(init?.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
      ...(init?.headers || {}),
    },
  });
  if (!res.ok) {
    throw new Error(`HTTP ${res.status}: ${await res.text()}`);
  }
  return res.json();
}

export interface AdminFullState {
  status: TvStatus;
  profiles: UserProfile[];
  photos: PhotoItem[];
  folders: PhotoFolder[];
  inputs: TvInputItem[];
  nowPlaying?: NowPlayingInfo;
  clientIp?: string;
  isDemoMode: boolean;
}

export interface AdminBulkPhotoRequest {
  photoIds: string[];
  ownerProfileId?: string;
  addFolderIds?: string[];
  removeFolderIds?: string[];
  location?: string;
  includeInScreensaver?: boolean;
  delete?: boolean;
}

export const tvApi = {
  async getAdminState(): Promise<AdminFullState> {
    try {
      const data = await apiFetch<Omit<AdminFullState, 'isDemoMode'>>('/api/admin/state');
      return { ...data, isDemoMode: false };
    } catch {
      return structuredClone({
        status: demoStore.status,
        profiles: demoStore.profiles,
        photos: demoStore.photos,
        folders: demoStore.folders || [],
        inputs: demoStore.inputs,
        nowPlaying: demoStore.nowPlaying,
        clientIp: '127.0.0.1',
        isDemoMode: true,
      });
    }
  },

  async adminBulkPhotos(req: AdminBulkPhotoRequest, isDemo: boolean): Promise<void> {
    if (isDemo) {
      const set = new Set(req.photoIds);
      if (req.delete) {
        demoStore.photos = demoStore.photos.filter((p) => !set.has(p.id));
        return;
      }
      const rem = new Set(req.removeFolderIds || []);
      const add = req.addFolderIds || [];
      const ownerObj = req.ownerProfileId
        ? demoStore.profiles.find((p) => p.id === req.ownerProfileId)
        : undefined;
      demoStore.photos = demoStore.photos.map((p) => {
        if (!set.has(p.id)) return p;
        const nextIds = Array.from(
          new Set([...(p.folderIds || []).filter((fid) => !rem.has(fid)), ...add])
        );
        return {
          ...p,
          profileId: req.ownerProfileId !== undefined ? req.ownerProfileId : p.profileId,
          uploadedBy: ownerObj ? ownerObj.name : p.uploadedBy,
          folderIds: nextIds,
          location: req.location !== undefined ? req.location : p.location,
          includeInScreensaver:
            req.includeInScreensaver !== undefined
              ? req.includeInScreensaver
              : p.includeInScreensaver,
        };
      });
      return;
    }
    await apiFetch('/api/admin/photos/bulk', {
      method: 'POST',
      body: JSON.stringify(req),
    });
  },

  async adminDeleteFolder(id: string, isDemo: boolean): Promise<void> {
    if (isDemo) {
      demoStore.folders = (demoStore.folders || []).filter((f) => f.id !== id);
      demoStore.photos = demoStore.photos.map((p) => ({
        ...p,
        folderIds: (p.folderIds || []).filter((fid) => fid !== id),
      }));
      return;
    }
    await apiFetch(`/api/admin/folders/${encodeURIComponent(id)}`, { method: 'DELETE' });
  },

  async adminManageProfileIp(
    action: 'bind' | 'unbind',
    profileId: string,
    ip: string,
    isDemo: boolean
  ): Promise<void> {
    if (isDemo) {
      demoStore.profiles = demoStore.profiles.map((p) => {
        const ips = p.knownDeviceIps || [];
        if (action === 'unbind' && p.id === profileId) {
          return { ...p, knownDeviceIps: ips.filter((x) => x !== ip) };
        }
        if (action === 'bind') {
          if (p.id === profileId) {
            return { ...p, knownDeviceIps: Array.from(new Set([...ips, ip])) };
          }
          return { ...p, knownDeviceIps: ips.filter((x) => x !== ip) };
        }
        return p;
      });
      return;
    }
    await apiFetch('/api/admin/profiles/ips', {
      method: 'POST',
      body: JSON.stringify({ action, profileId, ip }),
    });
  },
  async getState(profileId?: string): Promise<FullTvState> {
    try {
      const qs = profileId ? `?profileId=${encodeURIComponent(profileId)}` : '';
      const data = await apiFetch<Omit<FullTvState, 'isDemoMode'>>(`/api/state${qs}`);
      return { ...data, isDemoMode: false };
    } catch {
      const pid = profileId || demoStore.status.activeProfileId;
      const bucket = demoStore.profileData?.[pid] || { events: [], reminders: [], contacts: [] };
      return structuredClone({
        ...demoStore,
        events: bucket.events,
        reminders: bucket.reminders,
        contacts: bucket.contacts,
      });
    }
  },

  async saveProfile(profile: UserProfile, isDemo: boolean): Promise<UserProfile> {
    if (isDemo) {
      const idx = demoStore.profiles.findIndex((p) => p.id === profile.id);
      if (idx >= 0) demoStore.profiles[idx] = profile;
      else demoStore.profiles.push(profile);
      return profile;
    }
    return apiFetch('/api/profiles', { method: 'POST', body: JSON.stringify(profile) });
  },

  async deleteProfile(id: string, isDemo: boolean): Promise<void> {
    if (isDemo) {
      demoStore.profiles = demoStore.profiles.filter((p) => p.id !== id);
      if (demoStore.status.activeProfileId === id && demoStore.profiles[0]) {
        demoStore.status.activeProfileId = demoStore.profiles[0].id;
      }
      return;
    }
    await apiFetch(`/api/profiles/${encodeURIComponent(id)}`, { method: 'DELETE' });
  },

  async setActiveProfile(id: string, isDemo: boolean): Promise<void> {
    if (isDemo) {
      demoStore.status.activeProfileId = id;
      return;
    }
    await apiFetch('/api/profiles/active', { method: 'POST', body: JSON.stringify({ profileId: id }) });
  },

  async uploadProfileAvatar(profileId: string, file: File, isDemo: boolean): Promise<string> {
    // Center-crop to a crisp 512x512 square JPEG so selfies frame cleanly & upload fast
    const base64 = await new Promise<string>((resolve, reject) => {
      const img = new Image();
      const objUrl = URL.createObjectURL(file);
      img.onload = () => {
        try {
          const size = 320;
          const canvas = document.createElement('canvas');
          canvas.width = size;
          canvas.height = size;
          const ctx = canvas.getContext('2d')!;
          const side = Math.min(img.width, img.height);
          const sx = (img.width - side) / 2;
          const sy = (img.height - side) / 2;
          ctx.drawImage(img, sx, sy, side, side, 0, 0, size, size);
          const dataUrl = canvas.toDataURL('image/jpeg', 0.82);
          URL.revokeObjectURL(objUrl);
          resolve(dataUrl.split(',')[1]);
        } catch (err) {
          URL.revokeObjectURL(objUrl);
          reject(err);
        }
      };
      img.onerror = (e) => {
        URL.revokeObjectURL(objUrl);
        reject(e);
      };
      img.src = objUrl;
    });

    if (isDemo) {
      const url = `data:image/jpeg;base64,${base64}`;
      const p = demoStore.profiles.find((x) => x.id === profileId);
      if (p) p.avatarPhotoUrl = url;
      return url;
    }

    const res = await apiFetch<{ ok: boolean; avatarPhotoUrl: string }>(
      `/api/profiles/${encodeURIComponent(profileId)}/avatar`,
      { method: 'POST', body: JSON.stringify({ dataBase64: base64 }) }
    );
    return res.avatarPhotoUrl;
  },

  async getNowPlaying(isDemo: boolean): Promise<NowPlayingInfo | null> {
    if (isDemo) return demoStore.nowPlaying || null;
    try {
      return await apiFetch<NowPlayingInfo>('/api/now-playing');
    } catch {
      return null;
    }
  },

  async saveFolder(folder: PhotoFolder, isDemo: boolean): Promise<PhotoFolder> {
    if (isDemo) {
      const list = demoStore.folders || [];
      const next = { ...folder, id: folder.id || `folder-${Date.now()}` };
      const idx = list.findIndex((f) => f.id === next.id);
      if (idx >= 0) list[idx] = next;
      else list.push(next);
      demoStore.folders = list;
      return next;
    }
    return apiFetch('/api/folders', { method: 'POST', body: JSON.stringify(folder) });
  },

  async deleteFolder(id: string, profileId: string, isDemo: boolean): Promise<void> {
    if (isDemo) {
      demoStore.folders = (demoStore.folders || []).filter((f) => f.id !== id);
      demoStore.photos = demoStore.photos.map((p) => ({
        ...p,
        folderIds: (p.folderIds || []).filter((fid) => fid !== id),
      }));
      return;
    }
    await apiFetch(`/api/folders/${encodeURIComponent(id)}?profileId=${encodeURIComponent(profileId)}`, {
      method: 'DELETE',
    });
  },

  async batchUpdatePhotoFolders(
    payload: {
      photoIds: string[];
      addFolderIds?: string[];
      removeFolderIds?: string[];
      profileId: string;
    },
    isDemo: boolean
  ): Promise<void> {
    if (isDemo) {
      const idSet = new Set(payload.photoIds);
      const remSet = new Set(payload.removeFolderIds || []);
      const addList = payload.addFolderIds || [];
      demoStore.photos = demoStore.photos.map((p) => {
        if (!idSet.has(p.id)) return p;
        const nextIds = Array.from(
          new Set([...(p.folderIds || []).filter((fid) => !remSet.has(fid)), ...addList])
        );
        return { ...p, folderIds: nextIds };
      });
      return;
    }
    await apiFetch('/api/photos/batch-folders', {
      method: 'POST',
      body: JSON.stringify({
        photoIds: payload.photoIds,
        addFolderIds: payload.addFolderIds || [],
        removeFolderIds: payload.removeFolderIds || [],
        profileId: payload.profileId,
      }),
    });
  },

  async uploadPhoto(
    file: File,
    meta: {
      caption: string;
      location: string;
      folder: string;
      folderIds?: string[];
      uploadedBy: string;
      profileId: string;
      includeInScreensaver: boolean;
    },
    isDemo: boolean
  ): Promise<PhotoItem> {
    // 1) Resolve location: if user typed GPS coords OR photo has EXIF GPS, reverse-geocode into real place name
    let resolvedLocation = meta.location.trim();
    const typedGps = parseGpsString(resolvedLocation);
    if (typedGps) {
      const place = await reverseGeocode(typedGps.lat, typedGps.lon);
      if (place) resolvedLocation = place;
    } else if (!resolvedLocation) {
      const exifGps = await extractExifGps(file);
      if (exifGps) {
        const place = await reverseGeocode(exifGps.lat, exifGps.lon);
        if (place) resolvedLocation = place;
      }
    }

    // 2) Resize large phone photos cleanly to max 1920px on the longest edge (preserves portrait aspect ratio!)
    const { base64, width, height } = await new Promise<{ base64: string; width: number; height: number }>(
      (resolve, reject) => {
        const img = new Image();
        const objUrl = URL.createObjectURL(file);
        img.onload = () => {
          try {
            const maxEdge = 1920;
            const scale = Math.min(1, maxEdge / Math.max(img.width, img.height));
            const w = Math.max(1, Math.round(img.width * scale));
            const h = Math.max(1, Math.round(img.height * scale));
            const canvas = document.createElement('canvas');
            canvas.width = w;
            canvas.height = h;
            const ctx = canvas.getContext('2d')!;
            ctx.drawImage(img, 0, 0, w, h);
            const dataUrl = canvas.toDataURL('image/jpeg', 0.85);
            URL.revokeObjectURL(objUrl);
            resolve({ base64: dataUrl.split(',')[1], width: w, height: h });
          } catch (err) {
            URL.revokeObjectURL(objUrl);
            reject(err);
          }
        };
        img.onerror = (e) => {
          URL.revokeObjectURL(objUrl);
          reject(e);
        };
        img.src = objUrl;
      }
    );

    const dedupedFolderIds = Array.from(new Set((meta.folderIds || []).filter(Boolean)));

    if (isDemo) {
      const item: PhotoItem = {
        id: `photo-${Date.now()}-${Math.floor(Math.random() * 1000)}`,
        filename: file.name,
        caption: meta.caption.trim(),
        location: resolvedLocation,
        folder: meta.folder.trim(),
        folderIds: dedupedFolderIds,
        uploadedBy: meta.uploadedBy || 'You',
        profileId: meta.profileId,
        includeInScreensaver: meta.includeInScreensaver,
        uploadedAt: new Date().toLocaleDateString(),
        url: `data:image/jpeg;base64,${base64}`,
        width,
        height,
      };
      demoStore.photos.unshift(item);
      return item;
    }

    return apiFetch('/api/photos/upload', {
      method: 'POST',
      body: JSON.stringify({
        filename: file.name.replace(/\.[^.]+$/, '') + '.jpg',
        mimeType: 'image/jpeg',
        dataBase64: base64,
        ...meta,
        folderIds: dedupedFolderIds,
        location: resolvedLocation,
        width,
        height,
      }),
    });
  },

  async updatePhoto(photo: PhotoItem, isDemo: boolean): Promise<void> {
    if (isDemo) {
      const idx = demoStore.photos.findIndex((p) => p.id === photo.id);
      if (idx >= 0) demoStore.photos[idx] = photo;
      return;
    }
    await apiFetch(`/api/photos/${encodeURIComponent(photo.id)}`, {
      method: 'PUT',
      body: JSON.stringify(photo),
    });
  },

  async deletePhoto(id: string, isDemo: boolean): Promise<void> {
    if (isDemo) {
      demoStore.photos = demoStore.photos.filter((p) => p.id !== id);
      return;
    }
    await apiFetch(`/api/photos/${encodeURIComponent(id)}`, { method: 'DELETE' });
  },

  async syncAppleCloud(profileId: string, isDemo: boolean): Promise<{ ok: boolean; message: string }> {
    if (isDemo) {
      return { ok: true, message: 'Demo mode: Connect to your Sony TV to perform live iCloud CalDAV/CardDAV sync.' };
    }
    return apiFetch('/api/apple/sync', { method: 'POST', body: JSON.stringify({ profileId }) });
  },

  async addLocalReminder(
    title: string,
    dueDate: string,
    profileId: string,
    isDemo: boolean
  ): Promise<void> {
    if (isDemo) {
      if (!demoStore.profileData) demoStore.profileData = {};
      const bucket = demoStore.profileData[profileId] || { events: [], reminders: [], contacts: [] };
      bucket.reminders.unshift({
        id: `rem-${Date.now()}`,
        title,
        dueDate: dueDate || 'Today',
        completed: false,
        listName: 'ACE TV',
        priority: 1,
        source: 'local',
        profileId,
      });
      demoStore.profileData[profileId] = bucket;
      return;
    }
    await apiFetch('/api/reminders', {
      method: 'POST',
      body: JSON.stringify({ title, dueDate, profileId }),
    });
  },

  async toggleReminder(id: string, profileId: string, isDemo: boolean): Promise<void> {
    if (isDemo) {
      const bucket = demoStore.profileData?.[profileId];
      const r = bucket?.reminders.find((x) => x.id === id);
      if (r) r.completed = !r.completed;
      return;
    }
    await apiFetch(`/api/reminders/${encodeURIComponent(id)}/toggle`, {
      method: 'POST',
      body: JSON.stringify({ profileId }),
    });
  },

  async deleteReminder(id: string, profileId: string, isDemo: boolean): Promise<void> {
    if (isDemo) {
      const bucket = demoStore.profileData?.[profileId];
      if (bucket) {
        bucket.reminders = bucket.reminders.filter((x) => x.id !== id);
      }
      return;
    }
    await apiFetch(`/api/reminders/${encodeURIComponent(id)}`, { method: 'DELETE' });
  },

  async launchApp(packageName: string, isDemo: boolean): Promise<void> {
    if (isDemo) return;
    await apiFetch('/api/apps/launch', { method: 'POST', body: JSON.stringify({ packageName }) });
  },

  async switchInput(inputId: string, isDemo: boolean): Promise<void> {
    if (isDemo) return;
    await apiFetch('/api/inputs/switch', { method: 'POST', body: JSON.stringify({ inputId }) });
  },

  async renameInput(inputId: string, customLabel: string, isDemo: boolean): Promise<void> {
    if (isDemo) {
      const item = demoStore.inputs.find((i) => i.id === inputId);
      if (item) item.customLabel = customLabel;
      return;
    }
    await apiFetch('/api/inputs/rename', { method: 'POST', body: JSON.stringify({ inputId, customLabel }) });
  },

  async updateOnboarding(
    payload: { step?: number; completed?: boolean },
    isDemo: boolean
  ): Promise<void> {
    if (isDemo) {
      if (payload.step !== undefined) demoStore.status.onboardingStep = payload.step;
      if (payload.completed !== undefined) demoStore.status.onboardingCompleted = payload.completed;
      return;
    }
    await apiFetch('/api/onboarding', { method: 'POST', body: JSON.stringify(payload) });
  },

  async resetAll(isDemo: boolean): Promise<void> {
    if (isDemo) {
      demoStore = structuredClone(DEMO_STATE);
      demoStore.status.onboardingCompleted = false;
      return;
    }
    await apiFetch('/api/reset', { method: 'POST', body: '{}' });
  },

  async controlSpeaker(
    action: 'PAUSE' | 'NEXT' | 'PREV' | 'VOL_UP' | 'VOL_DOWN' | 'MUTE',
    isDemo?: boolean
  ): Promise<NowPlayingInfo | null> {
    if (isDemo) return null;
    const res = await apiFetch<{ ok: boolean; nowPlaying?: NowPlayingInfo }>('/api/speaker/control', {
      method: 'POST',
      body: JSON.stringify({ action }),
    });
    return res.nowPlaying || null;
  },

  async sendRemoteCommand(command: string, value?: string | number, isDemo?: boolean): Promise<void> {
    if (isDemo) {
      if (command === 'SCREENSAVER_START') demoStore.status.screensaverActive = true;
      if (command === 'SCREENSAVER_STOP') demoStore.status.screensaverActive = false;
      if (command === 'SLEEP_TIMER' && typeof value === 'number') demoStore.status.sleepTimerMinutes = value;
      return;
    }
    await apiFetch('/api/remote', { method: 'POST', body: JSON.stringify({ command, value }) });
  },

  async searchCity(query: string): Promise<Array<{ name: string; country: string; latitude: number; longitude: number }>> {
    if (!query.trim()) return [];
    const res = await fetch(
      `https://geocoding-api.open-meteo.com/v1/search?name=${encodeURIComponent(query)}&count=5&language=en&format=json`
    );
    const data = await res.json();
    return (data.results || []).map((r: any) => ({
      name: r.admin1 ? `${r.name}, ${r.admin1}` : r.name,
      country: r.country || '',
      latitude: r.latitude,
      longitude: r.longitude,
    }));
  },
};
