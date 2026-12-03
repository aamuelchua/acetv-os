import React from 'react';
import {
  Sparkles,
  Moon,
  Monitor,
  Cloud,
  User,
  Home,
  Check,
  Calendar,
  SlidersHorizontal,
  ChevronRight,
  Music,
  Pause,
  Play,
  SkipBack,
  SkipForward,
  Volume2,
  VolumeX,
} from 'lucide-react';
import type { FullTvState } from '../api/client';
import type { CalendarEvent, PhotoItem, UserProfile } from '../types';

interface Props {
  state: FullTvState;
  activeProfile: UserProfile;
  events: CalendarEvent[];
  photos: PhotoItem[];
  onActivateProfile: (id: string) => void;
  onSwitchInput: (id: string) => void;
  onCommand: (cmd: string, value?: string | number) => void;
  onSpeakerControl: (action: 'PAUSE' | 'NEXT' | 'PREV' | 'VOL_UP' | 'VOL_DOWN' | 'MUTE') => void;
  onOpenCalendar: () => void;
  onOpenProfileEditor: () => void;
}

function isFamilyProfile(p: UserProfile): boolean {
  return (
    p.name.toLowerCase().includes('family') ||
    p.name.toLowerCase().includes('guest') ||
    p.tvTitle.toLowerCase().includes('living')
  );
}

export const DashboardTab: React.FC<Props> = ({
  state,
  activeProfile,
  events,
  photos,
  onActivateProfile,
  onSwitchInput,
  onCommand,
  onSpeakerControl,
  onOpenCalendar,
  onOpenProfileEditor,
}) => {
  const np = state.nowPlaying;
  const showNowPlaying = Boolean(np && np.title && (np.isPlaying || np.isPaused));
  const activePhoto =
    photos.find((p) => p.id === activeProfile.wallpaperPhotoId) ||
    photos[0];

  const connectedInputs = state.inputs.filter((i) => i.connected);
  const visibleInputs = connectedInputs.length > 0 ? connectedInputs : state.inputs;

  return (
    <div className="space-y-5">
      {/* Cinematic Live TV Hero Preview */}
      <div className="glass-panel rounded-3xl overflow-hidden">
        <div
          className="relative h-52 sm:h-60 bg-cover bg-center flex flex-col justify-between p-5"
          style={{
            backgroundImage: activePhoto
              ? `linear-gradient(180deg, rgba(6,9,19,0.42), rgba(6,9,19,0.22) 45%, rgba(6,9,19,0.82)), url("${activePhoto.url}")`
              : 'linear-gradient(135deg, #0b1120, #1e293b)',
          }}
        >
          <div className="flex items-start justify-between gap-4">
            <button
              onClick={onOpenProfileEditor}
              className="glass-pill rounded-full pl-1.5 pr-3.5 py-1 flex items-center gap-2 text-xs font-medium hover:bg-white/15 transition"
            >
              <span className="w-6 h-6 rounded-full bg-white/15 overflow-hidden flex items-center justify-center shrink-0">
                {activeProfile.avatarPhotoUrl ? (
                  <img
                    src={activeProfile.avatarPhotoUrl}
                    alt={activeProfile.name}
                    className="w-full h-full object-cover"
                  />
                ) : isFamilyProfile(activeProfile) ? (
                  <Home className="w-3.5 h-3.5 text-white/90" />
                ) : (
                  <User className="w-3.5 h-3.5 text-white/90" />
                )}
              </span>
              <span>{activeProfile.name}</span>
              <SlidersHorizontal className="w-3 h-3 text-white/60" />
            </button>

            <div className="text-right">
              <div className="text-3xl font-extralight tracking-tight leading-none">
                {new Date().toLocaleTimeString([], {
                  hour: '2-digit',
                  minute: '2-digit',
                  hour12: !activeProfile.use24HourClock,
                })}
              </div>
              <div className="text-xs text-white/80 flex items-center justify-end gap-1.5 mt-1">
                <Cloud className="w-3.5 h-3.5 text-white/80" />
                <span>
                  {state.status.weatherTemp} · {state.status.weatherSummary}
                </span>
              </div>
            </div>
          </div>

          <div className="flex items-end justify-between gap-3">
            <div>
              <div className="text-sm font-medium text-white">
                {activeProfile.tvTitle}
              </div>
              <div className="text-[11px] text-white/65">
                {activePhoto
                  ? [activePhoto.location, activePhoto.caption].filter(Boolean).join(' · ') || 'Ambient Wallpaper'
                  : 'Ambient Wallpaper'}
              </div>
            </div>

            <div className="flex items-center gap-2">
              <button
                onClick={() =>
                  onCommand(
                    state.status.screensaverActive ? 'SCREENSAVER_STOP' : 'SCREENSAVER_START'
                  )
                }
                className="glass-pill px-3 py-1.5 rounded-full text-xs font-medium flex items-center gap-1.5 hover:bg-white/20 transition"
              >
                <Sparkles className="w-3.5 h-3.5" />
                {state.status.screensaverActive ? 'Wake' : 'Screensaver'}
              </button>
              <button
                onClick={() =>
                  onCommand('SLEEP_TIMER', state.status.sleepTimerMinutes > 0 ? 0 : 30)
                }
                className="glass-pill px-3 py-1.5 rounded-full text-xs font-medium flex items-center gap-1.5 hover:bg-white/20 transition"
              >
                <Moon className="w-3.5 h-3.5" />
                {state.status.sleepTimerMinutes > 0 ? `${state.status.sleepTimerMinutes}m` : 'Sleep'}
              </button>
            </div>
          </div>
        </div>
      </div>

      {/* Live Home Speaker (Sony HT-A9) Now Playing Card */}
      {showNowPlaying && np && (
        <div className="glass-panel rounded-3xl p-4 sm:p-5 flex flex-col gap-3.5">
          <div className="flex items-center gap-3.5">
            <div className="w-14 h-14 rounded-2xl bg-white/10 border border-white/15 overflow-hidden flex items-center justify-center shrink-0">
              {np.artworkUrl ? (
                <img src={np.artworkUrl} alt={np.title} className="w-full h-full object-cover" />
              ) : (
                <Music className="w-6 h-6 text-white/80" />
              )}
            </div>
            <div className="min-w-0 flex-1">
              <div className="text-[11px] text-sky-300 font-medium truncate">
                {np.sourceLabel} · {np.speakerName}
                {np.volume >= 0 ? (np.muted ? ' · Muted' : ` · Vol ${np.volume}`) : ''}
              </div>
              <div className="text-sm font-semibold text-white truncate">{np.title}</div>
              {(np.artist || np.album) && (
                <div className="text-xs text-white/60 truncate">
                  {[np.artist, np.album].filter(Boolean).join(' · ')}
                </div>
              )}
            </div>
          </div>

          <div className="flex items-center justify-between gap-2 pt-2 border-t border-white/10">
            <div className="flex items-center gap-1.5">
              <button
                onClick={() => onSpeakerControl('PREV')}
                className="p-2 rounded-full glass-pill hover:bg-white/20 transition"
                title="Previous track"
              >
                <SkipBack className="w-4 h-4" />
              </button>
              <button
                onClick={() => onSpeakerControl('PAUSE')}
                className="px-4 py-2 rounded-full bg-white text-slate-950 font-semibold text-xs flex items-center gap-1.5"
                title={np.isPaused ? 'Resume' : 'Pause'}
              >
                {np.isPaused ? <Play className="w-3.5 h-3.5" /> : <Pause className="w-3.5 h-3.5" />}
                {np.isPaused ? 'Play' : 'Pause'}
              </button>
              <button
                onClick={() => onSpeakerControl('NEXT')}
                className="p-2 rounded-full glass-pill hover:bg-white/20 transition"
                title="Next track"
              >
                <SkipForward className="w-4 h-4" />
              </button>
            </div>
            <div className="flex items-center gap-1.5">
              <button
                onClick={() => onSpeakerControl('MUTE')}
                className="p-2 rounded-full glass-pill hover:bg-white/20 transition"
                title="Mute speaker"
              >
                {np.muted ? <VolumeX className="w-4 h-4 text-rose-300" /> : <Volume2 className="w-4 h-4" />}
              </button>
              <button
                onClick={() => onSpeakerControl('VOL_DOWN')}
                className="px-2.5 py-1.5 rounded-full glass-pill hover:bg-white/20 text-xs font-semibold"
              >
                −
              </button>
              <button
                onClick={() => onSpeakerControl('VOL_UP')}
                className="px-2.5 py-1.5 rounded-full glass-pill hover:bg-white/20 text-xs font-semibold"
              >
                +
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Horizontal Who's Watching Strip (mirrors TV Control Center!) */}
      <div className="glass-panel rounded-3xl p-5 space-y-3.5">
        <div className="flex items-center justify-between">
          <h2 className="text-sm font-semibold text-white/90">Who&apos;s Watching</h2>
          <button
            onClick={onOpenProfileEditor}
            className="text-xs text-white/60 hover:text-white flex items-center gap-1 transition"
          >
            Personalise <ChevronRight className="w-3.5 h-3.5" />
          </button>
        </div>

        <div className="flex gap-3 overflow-x-auto pb-1">
          {state.profiles.map((p) => {
            const isActive = p.id === activeProfile.id;
            return (
              <button
                key={p.id}
                onClick={() => onActivateProfile(p.id)}
                className={`flex flex-col items-center gap-2 px-4 py-3 rounded-2xl border shrink-0 min-w-[96px] transition ${
                  isActive
                    ? 'bg-white/15 border-white/60'
                    : 'bg-white/[0.04] border-white/10 hover:bg-white/[0.08]'
                }`}
              >
                <div className="relative">
                  <div className="w-12 h-12 rounded-full bg-white/10 border border-white/20 overflow-hidden flex items-center justify-center">
                    {p.avatarPhotoUrl ? (
                      <img
                        src={p.avatarPhotoUrl}
                        alt={p.name}
                        className="w-full h-full object-cover"
                      />
                    ) : isFamilyProfile(p) ? (
                      <Home className="w-5 h-5 text-white/85" />
                    ) : (
                      <User className="w-5 h-5 text-white/85" />
                    )}
                  </div>
                  {isActive && (
                    <span className="absolute -bottom-0.5 -right-0.5 w-4 h-4 rounded-full bg-white text-slate-950 flex items-center justify-center">
                      <Check className="w-2.5 h-2.5 stroke-[3]" />
                    </span>
                  )}
                </div>
                <span className="text-xs font-medium truncate max-w-[84px]">{p.name}</span>
              </button>
            );
          })}
        </div>
      </div>

      {/* Quick Calendar & Inputs Row */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        {/* Up Next / Calendar Sync Shortcut */}
        <button
          onClick={onOpenCalendar}
          className="glass-panel rounded-3xl p-5 text-left space-y-3 hover:border-white/25 transition"
        >
          <div className="flex items-center justify-between">
            <span className="text-sm font-semibold flex items-center gap-2">
              <Calendar className="w-4 h-4 text-white/85" />
              Up Next · {activeProfile.name}
            </span>
            <ChevronRight className="w-4 h-4 text-white/45" />
          </div>
          {events.length > 0 ? (
            <div className="space-y-1.5">
              {events.slice(0, 2).map((ev) => (
                <div key={ev.id} className="text-xs text-white/90 truncate">
                  {ev.title}{' '}
                  <span className="text-white/50">
                    · {ev.isAllDay ? 'All Day' : ev.startTime}
                  </span>
                </div>
              ))}
            </div>
          ) : (
            <p className="text-xs text-white/55">
              Tap to connect {activeProfile.name}&apos;s Apple, Google, or Outlook calendar &amp; reminders.
            </p>
          )}
        </button>

        {/* HDMI Inputs */}
        <div className="glass-panel rounded-3xl p-5 space-y-3">
          <div className="flex items-center justify-between">
            <span className="text-sm font-semibold flex items-center gap-2">
              <Monitor className="w-4 h-4 text-white/85" />
              Inputs
            </span>
            <span className="text-[11px] text-white/45">Tap to switch</span>
          </div>
          <div className="grid grid-cols-2 gap-2">
            {visibleInputs.map((inp) => (
              <button
                key={inp.id}
                onClick={() => onSwitchInput(inp.id)}
                className="glass-row rounded-2xl px-3 py-2.5 text-left"
              >
                <div className="text-xs font-medium truncate">
                  {inp.customLabel || inp.label}
                </div>
                {inp.customLabel && (
                  <div className="text-[10px] text-white/45">{inp.label}</div>
                )}
              </button>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
};
