export type LayoutStyle =
  | 'MINIMAL_ZEN'
  | 'CINEMA_GALLERY'
  | 'CLASSIC_RIGHT'
  | 'LOCKSCREEN_LEFT'
  | 'DEPTH_CENTER'
  | 'AMBIENT_SPLIT'
  | 'COMPLICATIONS_DASH'
  | 'BENTO_COMMAND';

export type ClockStyle = 'ULTRA_LIGHT' | 'CLASSIC' | 'BOLD_MODERN' | 'ROUNDED_DIGITAL';
export type ClockSize = 'COMPACT' | 'MEDIUM' | 'LARGE';
export type GlassIntensity = 'CLEAR' | 'FROSTED' | 'SOLID_DARK';
export type NowPlayingStyle =
  | 'MINIMAL_TEXT'
  | 'COMPACT_PILL'
  | 'FLOATING_CARD'
  | 'VINYL_ART'
  | 'HIDDEN';

export type ThemePreset =
  | 'LIQUID_GLASS_DARK'
  | 'LIQUID_GLASS_LIGHT'
  | 'MIDNIGHT_OLED'
  | 'SUNSET_WARM'
  | 'OCEAN_MIST';

export interface AppleCloudConfig {
  enabled: boolean;
  appleId: string;
  appSpecificPassword: string;
  webcalUrl: string;
  syncCalendar: boolean;
  syncReminders: boolean;
  syncContacts: boolean;
  lastSyncedAt?: string;
  lastSyncStatus?: string;
}

export interface CalendarFeedConfig {
  id: string;
  name: string;
  url: string;
  provider: 'apple' | 'google' | 'outlook' | 'ics';
  enabled: boolean;
}

export interface ProfileIntegrations {
  calendarFeeds: CalendarFeedConfig[];
  pinnedNote: string;
  homeAssistantUrl: string;
  homeAssistantToken: string;
  rssFeedName: string;
  rssFeedUrl: string;
}

export interface UserProfile {
  id: string;
  name: string;
  tvTitle: string;
  avatarEmoji: string;
  avatarPhotoUrl?: string;
  accentColor: string;
  layoutStyle: LayoutStyle;
  themePreset: ThemePreset;
  clockStyle?: ClockStyle;
  clockSize?: ClockSize;
  glassIntensity?: GlassIntensity;
  use24HourClock: boolean;
  showClock?: boolean;
  showGreeting?: boolean;
  showWeatherComplication?: boolean;
  show7DayForecast: boolean;
  showAgendaWidget: boolean;
  showRemindersComplication?: boolean;
  showInputsBar: boolean;
  showPhotoCaption?: boolean;
  showContinueWatching?: boolean;
  favouritesColumns?: number;
  wallpaperDimming?: number;
  temperatureUnit: 'C' | 'F';
  weatherCity: string;
  weatherLat: number;
  weatherLon: number;
  wallpaperPhotoId: string;
  screensaverFolder?: string;
  screensaverCollage?: boolean;
  screensaverTimeoutMinutes: number;
  screensaverIntervalSeconds: number;
  screensaverKenBurns: boolean;
  screensaverShowClock: boolean;
  nowPlayingStyle?: NowPlayingStyle;
  autoSlideshowOnMusic?: boolean;
  keepAceVisualsOnMusic?: boolean;
  pinnedAppPackages: string[];
  knownDeviceIps?: string[];
  appleCloud: AppleCloudConfig;
  integrations?: ProfileIntegrations;
}

export interface PhotoFolder {
  id: string;
  name: string;
  ownerProfileId: string; // "" for built-in Landscapes
  isPublic: boolean;
  collageEnabled: boolean;
  createdAt?: string;
}

export interface PhotoItem {
  id: string;
  filename: string;
  caption: string;
  location: string;
  folder?: string;
  folderIds?: string[];
  uploadedBy?: string;
  profileId: string; // "" means built-in landscape
  includeInScreensaver: boolean;
  uploadedAt: string;
  url: string;
  width?: number;
  height?: number;
}

export interface CalendarEvent {
  id: string;
  title: string;
  startTime: string;
  endTime: string;
  location: string;
  isAllDay: boolean;
  calendarName: string;
  source: string;
  profileId?: string;
}

export interface ReminderItem {
  id: string;
  title: string;
  dueDate: string;
  completed: boolean;
  listName: string;
  priority: number;
  source: string;
  profileId?: string;
}

export interface ContactItem {
  id: string;
  fullName: string;
  nickname: string;
  email: string;
  phone: string;
  birthday: string;
  source: string;
  profileId?: string;
}

export interface ProfileDataBucket {
  events: CalendarEvent[];
  reminders: ReminderItem[];
  contacts: ContactItem[];
}

export interface InstalledApp {
  packageName: string;
  label: string;
  isTvApp: boolean;
  iconUrl: string;
}

export interface TvInputItem {
  id: string;
  label: string;
  customLabel: string;
  type: string;
  connected: boolean;
}

export interface NowPlayingInfo {
  speakerConnected: boolean;
  isPlaying: boolean;
  isPaused: boolean;
  title: string;
  artist: string;
  album: string;
  artworkUrl: string;
  source: string;
  sourceLabel: string;
  speakerName: string;
  volume: number;
  muted: boolean;
  durationSec?: number;
  positionSec?: number;
  updatedAtMs?: number;
}

export interface TvStatus {
  deviceName: string;
  tvModel: string;
  ipAddress: string;
  serverPort: number;
  activeProfileId: string;
  screensaverActive: boolean;
  sleepTimerMinutes: number;
  weatherSummary: string;
  weatherTemp: string;
  onboardingCompleted?: boolean;
  onboardingStep?: number;
  appVersion: string;
}
