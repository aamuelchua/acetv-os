export type LayoutStyle = 'CLASSIC_RIGHT' | 'LOCKSCREEN_LEFT' | 'DEPTH_CENTER' | 'AMBIENT_SPLIT';
export type ThemePreset = 'LIQUID_GLASS_DARK' | 'LIQUID_GLASS_LIGHT' | 'MIDNIGHT_OLED' | 'SUNSET_WARM' | 'OCEAN_MIST';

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

export interface UserProfile {
  id: string;
  name: string;
  tvTitle: string;
  avatarEmoji: string;
  avatarPhotoUrl?: string;
  accentColor: string;
  layoutStyle: LayoutStyle;
  themePreset: ThemePreset;
  use24HourClock: boolean;
  show7DayForecast: boolean;
  showAgendaWidget: boolean;
  showInputsBar: boolean;
  temperatureUnit: 'C' | 'F';
  weatherCity: string;
  weatherLat: number;
  weatherLon: number;
  wallpaperPhotoId: string;
  screensaverFolder?: string;
  screensaverTimeoutMinutes: number;
  screensaverIntervalSeconds: number;
  screensaverKenBurns: boolean;
  screensaverShowClock: boolean;
  pinnedAppPackages: string[];
  appleCloud: AppleCloudConfig;
}

export interface PhotoItem {
  id: string;
  filename: string;
  caption: string;
  location: string;
  folder?: string;
  uploadedBy?: string;
  profileId: string; // "" means shared across all profiles
  includeInScreensaver: boolean;
  uploadedAt: string;
  url: string;
}

export interface CalendarEvent {
  id: string;
  title: string;
  startTime: string;
  endTime: string;
  location: string;
  isAllDay: boolean;
  calendarName: string;
  source: 'icloud' | 'webcal' | 'local';
}

export interface ReminderItem {
  id: string;
  title: string;
  dueDate: string;
  completed: boolean;
  listName: string;
  priority: number;
  source: 'icloud' | 'local';
}

export interface ContactItem {
  id: string;
  fullName: string;
  nickname: string;
  email: string;
  phone: string;
  birthday: string;
  source: 'icloud' | 'local';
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
