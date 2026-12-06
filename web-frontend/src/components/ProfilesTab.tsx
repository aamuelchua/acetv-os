import React, { useEffect, useRef, useState } from 'react';
import {
  Plus,
  Trash2,
  Check,
  Search,
  Sparkles,
  Camera,
  User,
  Home,
  Film,
  Gamepad2,
  Music,
  Tv,
  Moon,
  Coffee,
  Compass,
} from 'lucide-react';
import type {
  ClockSize,
  ClockStyle,
  GlassIntensity,
  NowPlayingStyle,
  ThemePreset,
  UserProfile,
} from '../types';
import { tvApi } from '../api/client';
import { LAYOUT_META, LayoutMiniPreview } from './LayoutPreviewCard';

interface Props {
  profiles: UserProfile[];
  activeProfileId: string;
  isDemoMode: boolean;
  onSaveProfile: (profile: UserProfile) => Promise<void>;
  onDeleteProfile: (id: string) => Promise<void>;
  onActivateProfile: (id: string) => Promise<void>;
  onAvatarUploaded: () => Promise<void>;
  onResetAll: () => Promise<void>;
}

const CLOCK_STYLES: Array<{ id: ClockStyle; label: string }> = [
  { id: 'ULTRA_LIGHT', label: 'Ultra Light' },
  { id: 'CLASSIC', label: 'Classic' },
  { id: 'BOLD_MODERN', label: 'Bold Modern' },
  { id: 'ROUNDED_DIGITAL', label: 'Digital Mono' },
];

const CLOCK_SIZES: Array<{ id: ClockSize; label: string }> = [
  { id: 'COMPACT', label: 'Compact' },
  { id: 'MEDIUM', label: 'Medium' },
  { id: 'LARGE', label: 'Large' },
];

const GLASS_INTENSITIES: Array<{ id: GlassIntensity; label: string }> = [
  { id: 'CLEAR', label: 'Clear Glass' },
  { id: 'FROSTED', label: 'Frosted Liquid' },
  { id: 'SOLID_DARK', label: 'Solid Dark' },
];

const NOW_PLAYING_STYLES: Array<{ id: NowPlayingStyle; name: string; desc: string }> = [
  { id: 'MINIMAL_TEXT', name: 'Minimalist Text', desc: 'Single floating line, no box' },
  { id: 'COMPACT_PILL', name: 'Compact Pill', desc: 'Slim pill with tiny artwork' },
  { id: 'FLOATING_CARD', name: 'Glass Card', desc: 'Medium card with source & vol' },
  { id: 'VINYL_ART', name: 'Album Showcase', desc: 'Large hero cover artwork' },
  { id: 'HIDDEN', name: 'Hidden', desc: 'Music only, zero overlay' },
];

const THEME_OPTIONS: Array<{ id: ThemePreset; name: string; swatch: string }> = [
  { id: 'LIQUID_GLASS_DARK', name: 'Liquid Glass Dark', swatch: 'from-slate-800 to-sky-900' },
  { id: 'LIQUID_GLASS_LIGHT', name: 'Liquid Glass Frost', swatch: 'from-slate-200 to-sky-200' },
  { id: 'MIDNIGHT_OLED', name: 'Midnight OLED', swatch: 'from-black to-indigo-950' },
  { id: 'SUNSET_WARM', name: 'Desert Sunset', swatch: 'from-amber-700 to-rose-900' },
  { id: 'OCEAN_MIST', name: 'Alpine Mist', swatch: 'from-cyan-800 to-blue-950' },
];

const AVATAR_ICONS: Array<{
  id: string;
  label: string;
  icon: React.ComponentType<{ className?: string }>;
}> = [
  { id: 'person', label: 'Person', icon: User },
  { id: 'home', label: 'Home', icon: Home },
  { id: 'film', label: 'Cinema', icon: Film },
  { id: 'game', label: 'Gaming', icon: Gamepad2 },
  { id: 'music', label: 'Music', icon: Music },
  { id: 'tv', label: 'TV', icon: Tv },
  { id: 'sparkles', label: 'Ambient', icon: Sparkles },
  { id: 'moon', label: 'Night', icon: Moon },
  { id: 'coffee', label: 'Lounge', icon: Coffee },
  { id: 'compass', label: 'Explore', icon: Compass },
];

const ACCENTS = ['#38BDF8', '#A78BFA', '#34D399', '#F59E0B', '#FB7185', '#60A5FA'];

export const ProfilesTab: React.FC<Props> = ({
  profiles,
  activeProfileId,
  isDemoMode,
  onSaveProfile,
  onDeleteProfile,
  onActivateProfile,
  onAvatarUploaded,
  onResetAll,
}) => {
  const [selectedId, setSelectedId] = useState<string>(activeProfileId);
  const current = profiles.find((p) => p.id === selectedId) || profiles[0];
  const [draft, setDraft] = useState<UserProfile>(current);
  const draftRef = useRef<UserProfile>(current);
  const avatarInputRef = useRef<HTMLInputElement>(null);
  const selfieInputRef = useRef<HTMLInputElement>(null);
  const [uploadingAvatar, setUploadingAvatar] = useState(false);
  const [cityQuery, setCityQuery] = useState('');
  const [cityResults, setCityResults] = useState<
    Array<{ name: string; country: string; latitude: number; longitude: number }>
  >([]);

  useEffect(() => {
    setSelectedId(activeProfileId);
  }, [activeProfileId]);

  useEffect(() => {
    setDraft(current);
    draftRef.current = current;
  }, [current]);

  const applyImmediate = (patch: Partial<UserProfile>) => {
    const next = { ...draftRef.current, ...patch };
    draftRef.current = next;
    setDraft(next);
    void onSaveProfile(next);
  };

  const handleAvatarFile = async (file: File | undefined) => {
    if (!file) return;
    setUploadingAvatar(true);
    try {
      const url = await tvApi.uploadProfileAvatar(draft.id, file, isDemoMode);
      setDraft((prev) => ({ ...prev, avatarPhotoUrl: url }));
      await onAvatarUploaded();
    } catch (err) {
      console.error('Avatar upload failed:', err);
      alert('Could not upload profile photo. Please try a JPG or PNG image.');
    } finally {
      setUploadingAvatar(false);
    }
  };

  const createNewProfile = async () => {
    const newProfile: UserProfile = {
      ...current,
      id: `profile-${Date.now()}`,
      name: 'New Profile',
      tvTitle: 'ACE TV',
      avatarEmoji: 'person',
      avatarPhotoUrl: '',
      accentColor: '#34D399',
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
    await onSaveProfile(newProfile);
    setSelectedId(newProfile.id);
  };

  const handleCitySearch = async () => {
    if (!cityQuery.trim()) return;
    const results = await tvApi.searchCity(cityQuery);
    setCityResults(results);
  };

  return (
    <div className="space-y-5">
      {/* Profile Selector Strip */}
      <div className="glass-panel rounded-3xl p-5 space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="font-semibold text-base">Profiles</h2>
          <button
            onClick={createNewProfile}
            className="px-3.5 py-1.5 rounded-full glass-pill hover:bg-white/15 text-xs font-medium flex items-center gap-1.5 transition"
          >
            <Plus className="w-3.5 h-3.5" /> Add Profile
          </button>
        </div>

        <div className="flex gap-2.5 overflow-x-auto pb-1">
          {profiles.map((p) => {
            const isSelected = p.id === draft.id;
            const isActive = p.id === activeProfileId;
            return (
              <button
                key={p.id}
                onClick={() => {
                  setSelectedId(p.id);
                  if (p.id !== activeProfileId) {
                    void onActivateProfile(p.id);
                  }
                }}
                className={`px-3.5 py-2.5 rounded-2xl border flex items-center gap-2.5 shrink-0 transition ${
                  isSelected
                    ? 'bg-white/15 border-white'
                    : 'bg-white/[0.04] border-white/10 hover:bg-white/[0.08]'
                }`}
              >
                <span className="w-8 h-8 rounded-full bg-white/10 border border-white/20 overflow-hidden flex items-center justify-center text-xs font-semibold shrink-0">
                  {p.avatarPhotoUrl ? (
                    <img src={p.avatarPhotoUrl} alt={p.name} className="w-full h-full object-cover" />
                  ) : (
                    <User className="w-4 h-4 text-white/80" />
                  )}
                </span>
                <div className="text-left">
                  <div className="text-xs font-semibold leading-tight">{p.name}</div>
                  {isActive && <div className="text-[10px] text-white/60">Active on TV</div>}
                </div>
              </button>
            );
          })}
        </div>
      </div>

      {/* Instant-Apply Profile Editor (no Save button needed!) */}
      <div className="glass-panel rounded-3xl p-5 sm:p-6 space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-4 border-b border-white/10 pb-4">
          <div className="flex items-center gap-4">
            <button
              type="button"
              onClick={() => avatarInputRef.current?.click()}
              title="Upload Profile Photo"
              className="relative w-16 h-16 rounded-full overflow-hidden flex items-center justify-center border border-white/25 hover:border-white transition group shrink-0 bg-white/10"
            >
              {draft.avatarPhotoUrl ? (
                <img
                  src={draft.avatarPhotoUrl}
                  alt={draft.name}
                  className="w-full h-full object-cover"
                />
              ) : (
                <User className="w-7 h-7 text-white/80" />
              )}
              <div className="absolute inset-0 bg-black/50 opacity-0 group-hover:opacity-100 flex items-center justify-center transition">
                <Camera className="w-5 h-5 text-white" />
              </div>
            </button>

            <input
              ref={avatarInputRef}
              type="file"
              accept="image/*"
              className="hidden"
              onChange={(e) => handleAvatarFile(e.target.files?.[0])}
            />
            <input
              ref={selfieInputRef}
              type="file"
              accept="image/*"
              capture="user"
              className="hidden"
              onChange={(e) => handleAvatarFile(e.target.files?.[0])}
            />

            <div className="space-y-1.5">
              <h3 className="font-semibold text-lg leading-tight">{draft.name}</h3>
              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  disabled={uploadingAvatar}
                  onClick={() => selfieInputRef.current?.click()}
                  className="px-3 py-1 rounded-full bg-white text-slate-950 hover:bg-white/90 text-xs font-semibold flex items-center gap-1.5 transition"
                >
                  <Camera className="w-3.5 h-3.5" />
                  {uploadingAvatar ? 'Uploading…' : 'Take Selfie'}
                </button>
                <button
                  type="button"
                  disabled={uploadingAvatar}
                  onClick={() => avatarInputRef.current?.click()}
                  className="px-3 py-1 rounded-full glass-pill hover:bg-white/15 text-xs font-medium transition"
                >
                  Choose Photo
                </button>
              </div>
            </div>
          </div>

          <div className="flex items-center gap-2">
            {draft.id !== activeProfileId && (
              <button
                onClick={() => onActivateProfile(draft.id)}
                className="px-3.5 py-2 rounded-full bg-white text-slate-950 font-semibold text-xs"
              >
                Use on TV
              </button>
            )}
            {profiles.length > 1 && (
              <button
                onClick={() => onDeleteProfile(draft.id)}
                className="p-2 rounded-full bg-white/5 hover:bg-rose-500/25 border border-white/10 text-white/70 hover:text-rose-200 transition"
                title="Delete Profile"
              >
                <Trash2 className="w-4 h-4" />
              </button>
            )}
          </div>
        </div>

        {/* Identity (auto-saves on blur / Enter) */}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label className="text-xs text-white/60 block mb-1.5">Profile Name</label>
            <input
              className="glass-input w-full rounded-2xl px-3.5 py-2.5 text-sm"
              value={draft.name}
              onChange={(e) => setDraft({ ...draft, name: e.target.value })}
              onBlur={() => void onSaveProfile(draft)}
              onKeyDown={(e) => e.key === 'Enter' && void onSaveProfile(draft)}
            />
          </div>
          <div>
            <label className="text-xs text-white/60 block mb-1.5">TV Title</label>
            <input
              className="glass-input w-full rounded-2xl px-3.5 py-2.5 text-sm"
              value={draft.tvTitle}
              onChange={(e) => setDraft({ ...draft, tvTitle: e.target.value })}
              onBlur={() => void onSaveProfile(draft)}
              onKeyDown={(e) => e.key === 'Enter' && void onSaveProfile(draft)}
              placeholder="e.g. ACE TV, Living Room"
            />
          </div>
        </div>

        {/* Icon & Accent */}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label className="text-xs text-white/60 block mb-1.5">Icon</label>
            <div className="flex flex-wrap gap-1.5">
              {AVATAR_ICONS.map(({ id, label, icon: Icon }) => (
                <button
                  key={id}
                  type="button"
                  title={label}
                  onClick={() => applyImmediate({ avatarEmoji: id })}
                  className={`w-9 h-9 rounded-xl flex items-center justify-center border transition ${
                    draft.avatarEmoji === id
                      ? 'bg-white text-slate-950 border-white'
                      : 'bg-white/5 text-white/80 border-white/10 hover:bg-white/15'
                  }`}
                >
                  <Icon className="w-4 h-4" />
                </button>
              ))}
            </div>
          </div>
          <div>
            <label className="text-xs text-white/60 block mb-1.5">Accent Glow</label>
            <div className="flex flex-wrap gap-2">
              {ACCENTS.map((c) => (
                <button
                  key={c}
                  type="button"
                  onClick={() => applyImmediate({ accentColor: c })}
                  className="w-8 h-8 rounded-full flex items-center justify-center border-2 transition"
                  style={{
                    backgroundColor: c,
                    borderColor: draft.accentColor === c ? '#ffffff' : 'transparent',
                  }}
                >
                  {draft.accentColor === c && <Check className="w-4 h-4 text-slate-950" />}
                </button>
              ))}
            </div>
          </div>
        </div>

        {/* Layout Style with Visual Mini-Previews (Minimal -> Complications) */}
        <div className="space-y-2.5">
          <div className="flex items-center justify-between">
            <label className="text-xs text-white/60">
              Home Screen Layout (Minimal → Complications)
            </label>
            <span className="text-[11px] text-white/45">8 styles</span>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            {LAYOUT_META.map((opt) => (
              <button
                key={opt.id}
                type="button"
                onClick={() => applyImmediate({ layoutStyle: opt.id })}
                className={`p-3 rounded-2xl text-left border transition space-y-2.5 ${
                  draft.layoutStyle === opt.id
                    ? 'bg-white/15 border-white'
                    : 'bg-white/[0.04] border-white/10 hover:bg-white/[0.08]'
                }`}
              >
                <LayoutMiniPreview styleId={opt.id} />
                <div>
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-medium text-sm">{opt.name}</span>
                    <span className="text-[10px] px-2 py-0.5 rounded-full bg-white/10 text-white/75">
                      {opt.category}
                    </span>
                  </div>
                  <div className="text-[11px] text-white/55 mt-0.5 leading-relaxed">{opt.desc}</div>
                </div>
              </button>
            ))}
          </div>
        </div>

        {/* Clock & Glass Customization Studio */}
        <div className="space-y-4 pt-2 border-t border-white/10">
          <div className="text-xs font-semibold text-white/75 uppercase tracking-wider">
            Clock, Glass &amp; Wallpaper Studio
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="text-xs text-white/60 block mb-1.5">Clock Typography</label>
              <div className="grid grid-cols-2 gap-1.5">
                {CLOCK_STYLES.map((c) => {
                  const active = (draft.clockStyle || 'ULTRA_LIGHT') === c.id;
                  return (
                    <button
                      key={c.id}
                      type="button"
                      onClick={() => applyImmediate({ clockStyle: c.id })}
                      className={`px-3 py-2 rounded-xl text-xs font-medium border transition ${
                        active
                          ? 'bg-white text-slate-950 border-white'
                          : 'bg-white/[0.04] text-white/80 border-white/10 hover:bg-white/10'
                      }`}
                    >
                      {c.label}
                    </button>
                  );
                })}
              </div>
            </div>

            <div className="space-y-3">
              <div>
                <label className="text-xs text-white/60 block mb-1.5">Clock Size</label>
                <div className="grid grid-cols-3 gap-1.5">
                  {CLOCK_SIZES.map((s) => {
                    const active = (draft.clockSize || 'MEDIUM') === s.id;
                    return (
                      <button
                        key={s.id}
                        type="button"
                        onClick={() => applyImmediate({ clockSize: s.id })}
                        className={`px-2.5 py-2 rounded-xl text-xs font-medium border transition ${
                          active
                            ? 'bg-white text-slate-950 border-white'
                            : 'bg-white/[0.04] text-white/80 border-white/10 hover:bg-white/10'
                        }`}
                      >
                        {s.label}
                      </button>
                    );
                  })}
                </div>
              </div>

              <div>
                <label className="text-xs text-white/60 block mb-1.5">Glass Surface</label>
                <div className="grid grid-cols-3 gap-1.5">
                  {GLASS_INTENSITIES.map((g) => {
                    const active = (draft.glassIntensity || 'FROSTED') === g.id;
                    return (
                      <button
                        key={g.id}
                        type="button"
                        onClick={() => applyImmediate({ glassIntensity: g.id })}
                        className={`px-2 py-2 rounded-xl text-[11px] font-medium border transition ${
                          active
                            ? 'bg-white text-slate-950 border-white'
                            : 'bg-white/[0.04] text-white/80 border-white/10 hover:bg-white/10'
                        }`}
                      >
                        {g.label}
                      </button>
                    );
                  })}
                </div>
              </div>
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div className="glass-row rounded-2xl p-3.5 space-y-2">
              <div className="flex items-center justify-between text-xs">
                <span className="font-medium text-white/85">Wallpaper Dimming</span>
                <span className="text-white/60">
                  {Math.round((draft.wallpaperDimming ?? 0.35) * 100)}%
                </span>
              </div>
              <input
                type="range"
                min={0}
                max={75}
                step={5}
                value={Math.round((draft.wallpaperDimming ?? 0.35) * 100)}
                onChange={(e) => {
                  const val = Number(e.target.value) / 100;
                  const next = { ...draftRef.current, wallpaperDimming: val };
                  draftRef.current = next;
                  setDraft(next);
                }}
                onPointerUp={() => void onSaveProfile(draftRef.current)}
                onMouseUp={() => void onSaveProfile(draftRef.current)}
                onTouchEnd={() => void onSaveProfile(draftRef.current)}
                className="w-full accent-white cursor-pointer"
              />
            </div>

            <div className="glass-row rounded-2xl p-3.5 space-y-2">
              <div className="flex items-center justify-between text-xs">
                <span className="font-medium text-white/85">Favourites Row Density</span>
                <span className="text-white/60">{draft.favouritesColumns ?? 6} apps</span>
              </div>
              <div className="grid grid-cols-3 gap-1.5">
                {[4, 5, 6].map((n) => (
                  <button
                    key={n}
                    type="button"
                    onClick={() => applyImmediate({ favouritesColumns: n })}
                    className={`py-1.5 rounded-xl text-xs font-medium border transition ${
                      (draft.favouritesColumns ?? 6) === n
                        ? 'bg-white text-slate-950 border-white'
                        : 'bg-white/[0.04] text-white/75 border-white/10'
                    }`}
                  >
                    {n} tiles
                  </button>
                ))}
              </div>
            </div>
          </div>
        </div>

        {/* Glass Theme (instant apply) */}
        <div>
          <label className="text-xs text-white/60 block mb-2">Glass Theme</label>
          <div className="grid grid-cols-2 sm:grid-cols-5 gap-2">
            {THEME_OPTIONS.map((t) => (
              <button
                key={t.id}
                type="button"
                onClick={() => applyImmediate({ themePreset: t.id })}
                className={`p-2.5 rounded-2xl border text-left transition ${
                  draft.themePreset === t.id
                    ? 'border-white bg-white/15'
                    : 'border-white/10 bg-white/[0.04] hover:bg-white/[0.08]'
                }`}
              >
                <div className={`h-7 rounded-xl bg-gradient-to-br ${t.swatch} mb-1.5 border border-white/20`} />
                <div className="text-[11px] font-medium truncate">{t.name}</div>
              </button>
            ))}
          </div>
        </div>

        {/* Weather Location */}
        <div className="space-y-2">
          <label className="text-xs text-white/60 block">
            Weather Location ({draft.weatherCity})
          </label>
          <div className="flex gap-2">
            <input
              className="glass-input flex-1 rounded-2xl px-3.5 py-2 text-sm"
              placeholder="Search city (e.g. Singapore, Tokyo, Sydney)…"
              value={cityQuery}
              onChange={(e) => setCityQuery(e.target.value)}
              onKeyDown={(e) => e.key === 'Enter' && handleCitySearch()}
            />
            <button
              type="button"
              onClick={handleCitySearch}
              className="px-4 py-2 rounded-2xl glass-pill text-xs font-medium flex items-center gap-1.5"
            >
              <Search className="w-3.5 h-3.5" /> Find
            </button>
          </div>
          {cityResults.length > 0 && (
            <div className="flex flex-wrap gap-2 pt-1">
              {cityResults.map((c, idx) => (
                <button
                  key={idx}
                  type="button"
                  onClick={() => {
                    applyImmediate({
                      weatherCity: c.name,
                      weatherLat: c.latitude,
                      weatherLon: c.longitude,
                    });
                    setCityResults([]);
                    setCityQuery('');
                  }}
                  className="text-xs px-3 py-1.5 rounded-full bg-white/15 hover:bg-white/25"
                >
                  {c.name}, {c.country}
                </button>
              ))}
            </div>
          )}
        </div>

        {/* AirPlay & Music Now Playing Style */}
        <div className="space-y-2.5 pt-2 border-t border-white/10">
          <div className="flex items-center justify-between">
            <div className="text-xs font-semibold text-white/75 uppercase tracking-wider">
              AirPlay &amp; Music Now Playing Style
            </div>
            <span className="text-[11px] text-white/45">Home &amp; Slideshow</span>
          </div>
          <div className="grid grid-cols-2 sm:grid-cols-3 gap-2">
            {NOW_PLAYING_STYLES.map((opt) => {
              const active = (draft.nowPlayingStyle || 'COMPACT_PILL') === opt.id;
              return (
                <button
                  key={opt.id}
                  type="button"
                  onClick={() => applyImmediate({ nowPlayingStyle: opt.id })}
                  className={`p-3 rounded-2xl border text-left transition space-y-1 ${
                    active
                      ? 'bg-white/15 border-white'
                      : 'bg-white/[0.04] border-white/10 hover:bg-white/[0.08]'
                  }`}
                >
                  <div className="text-xs font-semibold text-white">{opt.name}</div>
                  <div className="text-[11px] text-white/55 leading-snug">{opt.desc}</div>
                </button>
              );
            })}
          </div>
        </div>

        {/* Modular Complications & Display Toggles */}
        <div className="space-y-2.5">
          <div className="text-xs font-semibold text-white/75 uppercase tracking-wider">
            Modular Widgets &amp; Complications
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
            {[
              { key: 'showClock', label: 'Show Clock', fallback: true },
              { key: 'use24HourClock', label: '24-Hour Clock', fallback: false },
              { key: 'showGreeting', label: 'Personal Greeting', fallback: true },
              { key: 'showWeatherComplication', label: 'Weather Complication', fallback: true },
              { key: 'show7DayForecast', label: '5-Day Weather Forecast', fallback: true },
              { key: 'showAgendaWidget', label: 'Calendar Up Next Card', fallback: true },
              { key: 'showRemindersComplication', label: 'Reminders Complication', fallback: true },
              { key: 'showInputsBar', label: 'HDMI Inputs Shortcut', fallback: true },
              { key: 'showContinueWatching', label: 'Continue Watching Row', fallback: true },
              { key: 'showPhotoCaption', label: 'Wallpaper Location Caption', fallback: true },
              { key: 'screensaverKenBurns', label: 'Screensaver Motion', fallback: true },
              { key: 'screensaverShowClock', label: 'Clock on Screensaver', fallback: true },
              { key: 'autoSlideshowOnMusic', label: 'Auto-Slideshow on Music', fallback: true },
              { key: 'keepAceVisualsOnMusic', label: 'Keep ACE Visuals on Music', fallback: true },
            ].map(({ key, label, fallback }) => {
              const raw = (draft as any)[key];
              const val = raw === undefined ? fallback : Boolean(raw);
              return (
                <button
                  key={key}
                  type="button"
                  onClick={() => applyImmediate({ [key]: !val } as Partial<UserProfile>)}
                  className="flex items-center justify-between p-3.5 rounded-2xl glass-row text-left"
                >
                  <span className="text-xs font-medium">{label}</span>
                  <span
                    className={`w-9 h-5 rounded-full p-0.5 transition flex items-center ${
                      val ? 'bg-white justify-end' : 'bg-white/20 justify-start'
                    }`}
                  >
                    <span
                      className={`w-4 h-4 rounded-full ${val ? 'bg-slate-950' : 'bg-white'}`}
                    />
                  </span>
                </button>
              );
            })}
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
          <div>
            <label className="text-xs text-white/60 block mb-1">Temperature Unit</label>
            <select
              className="glass-input w-full rounded-2xl px-3 py-2 text-sm"
              value={draft.temperatureUnit}
              onChange={(e) =>
                applyImmediate({ temperatureUnit: e.target.value as 'C' | 'F' })
              }
            >
              <option value="C">Celsius (°C)</option>
              <option value="F">Fahrenheit (°F)</option>
            </select>
          </div>
          <div>
            <label className="text-xs text-white/60 block mb-1">Screensaver Idle</label>
            <select
              className="glass-input w-full rounded-2xl px-3 py-2 text-sm"
              value={draft.screensaverTimeoutMinutes}
              onChange={(e) =>
                applyImmediate({ screensaverTimeoutMinutes: Number(e.target.value) })
              }
            >
              <option value={0}>Off</option>
              <option value={1}>1 minute</option>
              <option value={3}>3 minutes</option>
              <option value={5}>5 minutes</option>
              <option value={10}>10 minutes</option>
              <option value={15}>15 minutes</option>
            </select>
          </div>
          <div>
            <label className="text-xs text-white/60 block mb-1">Slide Interval</label>
            <select
              className="glass-input w-full rounded-2xl px-3 py-2 text-sm"
              value={draft.screensaverIntervalSeconds}
              onChange={(e) =>
                applyImmediate({ screensaverIntervalSeconds: Number(e.target.value) })
              }
            >
              <option value={10}>10 seconds</option>
              <option value={20}>20 seconds</option>
              <option value={30}>30 seconds</option>
              <option value={60}>60 seconds</option>
            </select>
          </div>
        </div>

        {/* Reset Everything From Start */}
        <div className="pt-4 border-t border-white/10 flex flex-wrap items-center justify-between gap-3">
          <div>
            <div className="text-sm font-medium text-white">Reset ACE TV</div>
            <div className="text-xs text-white/50">
              Clear all profiles, uploaded photos &amp; restart the setup wizard from scratch.
            </div>
          </div>
          <button
            type="button"
            onClick={() => {
              if (window.confirm('Reset ACE TV to factory defaults and restart setup?')) {
                void onResetAll();
              }
            }}
            className="px-4 py-2 rounded-full bg-rose-500/20 hover:bg-rose-500/35 border border-rose-400/40 text-rose-200 text-xs font-semibold transition"
          >
            Restart From Start
          </button>
        </div>
      </div>
    </div>
  );
};
