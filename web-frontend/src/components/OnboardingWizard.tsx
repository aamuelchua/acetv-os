import React, { useRef, useState } from 'react';
import {
  User,
  Camera,
  Palette,
  Monitor,
  Calendar,
  ArrowRight,
  ArrowLeft,
  Check,
  Search,
} from 'lucide-react';
import type { LayoutStyle, ThemePreset, TvInputItem, UserProfile } from '../types';
import { tvApi } from '../api/client';
import { LAYOUT_META, LayoutMiniPreview } from './LayoutPreviewCard';

interface Props {
  profile: UserProfile;
  inputs: TvInputItem[];
  isDemoMode: boolean;
  onSaveProfile: (p: UserProfile) => Promise<void>;
  onRenameInput: (id: string, label: string) => Promise<void>;
  onFinish: () => Promise<void>;
  onRefresh: () => Promise<void>;
}

const LAYOUTS: Array<{ id: LayoutStyle; name: string; desc: string }> = [
  { id: 'CLASSIC_RIGHT', name: 'Classic Forecast', desc: 'Clock & 5-day forecast on the right' },
  { id: 'LOCKSCREEN_LEFT', name: 'Apple Lock Screen', desc: 'Large thin left clock & inline weather' },
  { id: 'DEPTH_CENTER', name: 'Apple Depth Clock', desc: 'Monumental centered depth-effect clock' },
  { id: 'AMBIENT_SPLIT', name: 'Smart Home Split', desc: 'Clock paired with Calendar Up Next card' },
];

const THEMES: Array<{ id: ThemePreset; name: string; swatch: string }> = [
  { id: 'LIQUID_GLASS_DARK', name: 'Liquid Glass Dark', swatch: 'from-slate-800 to-sky-900' },
  { id: 'LIQUID_GLASS_LIGHT', name: 'Liquid Glass Frost', swatch: 'from-slate-200 to-sky-200' },
  { id: 'MIDNIGHT_OLED', name: 'Midnight OLED', swatch: 'from-black to-indigo-950' },
  { id: 'SUNSET_WARM', name: 'Desert Sunset', swatch: 'from-amber-700 to-rose-900' },
  { id: 'OCEAN_MIST', name: 'Alpine Mist', swatch: 'from-cyan-800 to-blue-950' },
];

export const OnboardingWizard: React.FC<Props> = ({
  profile,
  inputs,
  isDemoMode,
  onSaveProfile,
  onRenameInput,
  onFinish,
  onRefresh,
}) => {
  const [step, setStep] = useState<number>(1);
  const [draft, setDraft] = useState<UserProfile>(profile);
  const [inputLabels, setInputLabels] = useState<Record<string, string>>(
    Object.fromEntries(inputs.map((i) => [i.id, i.customLabel || '']))
  );
  const [cityQuery, setCityQuery] = useState('');
  const [cities, setCities] = useState<
    Array<{ name: string; country: string; latitude: number; longitude: number }>
  >([]);
  const [busy, setBusy] = useState(false);

  const fileRef = useRef<HTMLInputElement>(null);
  const selfieRef = useRef<HTMLInputElement>(null);

  const syncStepToTv = async (nextStep: number) => {
    setStep(nextStep);
    await tvApi.updateOnboarding({ step: nextStep }, isDemoMode).catch(() => {});
  };

  const handleAvatar = async (file: File | undefined) => {
    if (!file) return;
    setBusy(true);
    try {
      const url = await tvApi.uploadProfileAvatar(draft.id, file, isDemoMode);
      setDraft((prev) => ({ ...prev, avatarPhotoUrl: url }));
      await onRefresh();
    } finally {
      setBusy(false);
    }
  };

  const handleNext = async () => {
    setBusy(true);
    try {
      if (step === 1 || step === 2) {
        await onSaveProfile(draft);
        await syncStepToTv(step + 1);
      } else if (step === 3) {
        for (const inp of inputs) {
          const val = (inputLabels[inp.id] ?? '').trim();
          if (val !== (inp.customLabel || '')) {
            await onRenameInput(inp.id, val);
          }
        }
        await syncStepToTv(4);
      } else {
        await onSaveProfile(draft);
        if (draft.appleCloud.webcalUrl.trim()) {
          await tvApi.syncAppleCloud(draft.id, isDemoMode).catch(() => {});
        }
        await tvApi.updateOnboarding({ step: 4, completed: true }, isDemoMode);
        await onFinish();
      }
    } finally {
      setBusy(false);
    }
  };

  const searchCity = async () => {
    if (!cityQuery.trim()) return;
    const res = await tvApi.searchCity(cityQuery);
    setCities(res);
  };

  return (
    <div className="min-h-[100dvh] pt-safe pb-safe flex items-center justify-center p-4 sm:p-6">
      <div className="w-full max-w-lg glass-panel rounded-[2rem] p-6 sm:p-8 space-y-6">
        {/* Progress Dots */}
        <div className="flex items-center justify-between">
          <div className="text-xs font-medium text-white/55">
            Step {step} of 4 · ACE TV Setup
          </div>
          <div className="flex gap-1.5">
            {[1, 2, 3, 4].map((s) => (
              <span
                key={s}
                className={`h-1.5 rounded-full transition-all ${
                  s === step ? 'w-6 bg-white' : s < step ? 'w-3 bg-white/70' : 'w-3 bg-white/20'
                }`}
              />
            ))}
          </div>
        </div>

        {/* STEP 1: Profile & Face Photo */}
        {step === 1 && (
          <div className="space-y-5">
            <div className="space-y-1">
              <h1 className="text-2xl font-semibold tracking-tight flex items-center gap-2.5">
                <User className="w-6 h-6 text-white/90" />
                Who&apos;s using this TV?
              </h1>
              <p className="text-xs text-white/55">
                Your name and photo personalise your TV greeting and Control Center.
              </p>
            </div>

            <div className="flex items-center gap-4">
              <div className="w-16 h-16 rounded-full bg-white/10 border border-white/20 overflow-hidden flex items-center justify-center shrink-0">
                {draft.avatarPhotoUrl ? (
                  <img src={draft.avatarPhotoUrl} alt={draft.name} className="w-full h-full object-cover" />
                ) : (
                  <User className="w-7 h-7 text-white/75" />
                )}
              </div>
              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  onClick={() => selfieRef.current?.click()}
                  className="px-3.5 py-2 rounded-full bg-white text-slate-950 font-semibold text-xs flex items-center gap-1.5"
                >
                  <Camera className="w-3.5 h-3.5" /> Take Selfie
                </button>
                <button
                  type="button"
                  onClick={() => fileRef.current?.click()}
                  className="px-3.5 py-2 rounded-full glass-pill text-xs font-medium"
                >
                  Choose Photo
                </button>
              </div>
              <input
                ref={selfieRef}
                type="file"
                accept="image/*"
                capture="user"
                className="hidden"
                onChange={(e) => handleAvatar(e.target.files?.[0])}
              />
              <input
                ref={fileRef}
                type="file"
                accept="image/*"
                className="hidden"
                onChange={(e) => handleAvatar(e.target.files?.[0])}
              />
            </div>

            <div className="space-y-3">
              <div>
                <label className="text-xs text-white/60 block mb-1.5">Your Name</label>
                <input
                  className="glass-input w-full rounded-2xl px-4 py-3 text-sm"
                  value={draft.name}
                  onChange={(e) => setDraft({ ...draft, name: e.target.value })}
                  placeholder="e.g. John"
                />
              </div>
              <div>
                <label className="text-xs text-white/60 block mb-1.5">TV Name</label>
                <input
                  className="glass-input w-full rounded-2xl px-4 py-3 text-sm"
                  value={draft.tvTitle}
                  onChange={(e) => setDraft({ ...draft, tvTitle: e.target.value })}
                  placeholder="e.g. Living Room TV"
                />
              </div>
            </div>
          </div>
        )}

        {/* STEP 2: Layout & Theme */}
        {step === 2 && (
          <div className="space-y-5">
            <div className="space-y-1">
              <h1 className="text-2xl font-semibold tracking-tight flex items-center gap-2.5">
                <Palette className="w-6 h-6 text-white/90" />
                Choose your style
              </h1>
              <p className="text-xs text-white/55">
                Pick a Home Screen layout and frosted glass theme. You can change this anytime.
              </p>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
              {LAYOUT_META.map((l) => (
                <button
                  key={l.id}
                  onClick={() => setDraft({ ...draft, layoutStyle: l.id })}
                  className={`p-3 rounded-2xl border text-left transition space-y-2 ${
                    draft.layoutStyle === l.id
                      ? 'bg-white/15 border-white'
                      : 'bg-white/[0.04] border-white/10 hover:bg-white/[0.08]'
                  }`}
                >
                  <LayoutMiniPreview styleId={l.id} />
                  <div>
                    <div className="text-sm font-semibold">{l.name}</div>
                    <div className="text-[11px] text-white/55 mt-0.5">{l.desc}</div>
                  </div>
                </button>
              ))}
            </div>

            <div>
              <label className="text-xs text-white/60 block mb-2">Glass Theme</label>
              <div className="grid grid-cols-2 sm:grid-cols-3 gap-2">
                {THEMES.map((t) => (
                  <button
                    key={t.id}
                    onClick={() => setDraft({ ...draft, themePreset: t.id })}
                    className={`p-2.5 rounded-2xl border text-left transition ${
                      draft.themePreset === t.id
                        ? 'border-white bg-white/15'
                        : 'border-white/10 bg-white/[0.04]'
                    }`}
                  >
                    <div className={`h-6 rounded-lg bg-gradient-to-br ${t.swatch} mb-1.5 border border-white/20`} />
                    <div className="text-[11px] font-medium truncate">{t.name}</div>
                  </button>
                ))}
              </div>
            </div>
          </div>
        )}

        {/* STEP 3: Rename HDMI Inputs */}
        {step === 3 && (
          <div className="space-y-5">
            <div className="space-y-1">
              <h1 className="text-2xl font-semibold tracking-tight flex items-center gap-2.5">
                <Monitor className="w-6 h-6 text-white/90" />
                Name your HDMI inputs
              </h1>
              <p className="text-xs text-white/55">
                Give friendly names to devices plugged into your TV (optional).
              </p>
            </div>

            <div className="space-y-2.5">
              {inputs.map((inp) => (
                <div key={inp.id} className="glass-row rounded-2xl p-3 flex items-center gap-3">
                  <span className="text-xs font-semibold text-white/75 w-24 shrink-0">
                    {inp.label}
                  </span>
                  <input
                    className="glass-input flex-1 rounded-xl px-3 py-2 text-sm"
                    placeholder="e.g. PlayStation 5, Apple TV, Mac"
                    value={inputLabels[inp.id] ?? ''}
                    onChange={(e) =>
                      setInputLabels({ ...inputLabels, [inp.id]: e.target.value })
                    }
                  />
                </div>
              ))}
            </div>
          </div>
        )}

        {/* STEP 4: Weather & Optional Apple Calendar */}
        {step === 4 && (
          <div className="space-y-5">
            <div className="space-y-1">
              <h1 className="text-2xl font-semibold tracking-tight flex items-center gap-2.5">
                <Calendar className="w-6 h-6 text-white/90" />
                Weather &amp; Calendar
              </h1>
              <p className="text-xs text-white/55">
                Set your local weather city and optionally link your Apple Calendar.
              </p>
            </div>

            <div className="space-y-2">
              <label className="text-xs text-white/60 block">
                Weather City ({draft.weatherCity})
              </label>
              <div className="flex gap-2">
                <input
                  className="glass-input flex-1 rounded-2xl px-3.5 py-2.5 text-sm"
                  placeholder="Search city (e.g. Singapore, Tokyo)…"
                  value={cityQuery}
                  onChange={(e) => setCityQuery(e.target.value)}
                  onKeyDown={(e) => e.key === 'Enter' && searchCity()}
                />
                <button
                  type="button"
                  onClick={searchCity}
                  className="px-4 py-2 rounded-2xl glass-pill text-xs font-medium flex items-center gap-1.5"
                >
                  <Search className="w-3.5 h-3.5" /> Find
                </button>
              </div>
              {cities.length > 0 && (
                <div className="flex flex-wrap gap-2 pt-1">
                  {cities.map((c, idx) => (
                    <button
                      key={idx}
                      type="button"
                      onClick={() => {
                        setDraft({
                          ...draft,
                          weatherCity: c.name,
                          weatherLat: c.latitude,
                          weatherLon: c.longitude,
                        });
                        setCities([]);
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

            <div className="space-y-1.5">
              <label className="text-xs text-white/60 block">
                Optional: Apple Calendar Share Link (webcal:// or .ics)
              </label>
              <input
                className="glass-input w-full rounded-2xl px-3.5 py-2.5 text-sm"
                placeholder="webcal://p123-caldav.icloud.com/published/2/..."
                value={draft.appleCloud.webcalUrl}
                onChange={(e) =>
                  setDraft({
                    ...draft,
                    appleCloud: { ...draft.appleCloud, webcalUrl: e.target.value, enabled: true },
                  })
                }
              />
            </div>
          </div>
        )}

        {/* Footer Buttons */}
        <div className="flex items-center justify-between pt-2 border-t border-white/10">
          {step > 1 ? (
            <button
              type="button"
              onClick={() => syncStepToTv(step - 1)}
              className="px-4 py-2.5 rounded-full glass-pill text-xs font-medium flex items-center gap-1.5"
            >
              <ArrowLeft className="w-3.5 h-3.5" /> Back
            </button>
          ) : (
            <button
              type="button"
              onClick={async () => {
                await tvApi.updateOnboarding({ completed: true }, isDemoMode);
                await onFinish();
              }}
              className="text-xs text-white/50 hover:text-white/80"
            >
              Skip Setup
            </button>
          )}

          <button
            type="button"
            disabled={busy}
            onClick={handleNext}
            className="px-5 py-2.5 rounded-full bg-white text-slate-950 hover:bg-white/90 font-semibold text-xs flex items-center gap-1.5 transition"
          >
            {step < 4 ? (
              <>
                {busy ? 'Saving…' : 'Continue'} <ArrowRight className="w-3.5 h-3.5" />
              </>
            ) : (
              <>
                <Check className="w-3.5 h-3.5" /> {busy ? 'Finishing…' : 'Finish & Launch TV'}
              </>
            )}
          </button>
        </div>
      </div>
    </div>
  );
};
