import React, { useState } from 'react';
import { AppWindow, ArrowUp, ArrowDown, Play, Monitor, Pin, PinOff } from 'lucide-react';
import type { InstalledApp, TvInputItem, UserProfile } from '../types';

interface Props {
  activeProfile: UserProfile;
  apps: InstalledApp[];
  inputs: TvInputItem[];
  onSaveProfile: (p: UserProfile) => Promise<void>;
  onLaunchApp: (pkg: string) => Promise<void>;
  onSwitchInput: (id: string) => Promise<void>;
  onRenameInput: (id: string, label: string) => Promise<void>;
}

export const DockAppsTab: React.FC<Props> = ({
  activeProfile,
  apps,
  inputs,
  onSaveProfile,
  onLaunchApp,
  onSwitchInput,
  onRenameInput,
}) => {
  const [search, setSearch] = useState('');
  const [inputEdits, setInputEdits] = useState<Record<string, string>>({});

  const pinned = activeProfile.pinnedAppPackages;

  const togglePin = async (pkg: string) => {
    const next = pinned.includes(pkg)
      ? pinned.filter((p) => p !== pkg)
      : [...pinned, pkg];
    await onSaveProfile({ ...activeProfile, pinnedAppPackages: next });
  };

  const movePin = async (idx: number, dir: -1 | 1) => {
    const target = idx + dir;
    if (target < 0 || target >= pinned.length) return;
    const next = [...pinned];
    [next[idx], next[target]] = [next[target], next[idx]];
    await onSaveProfile({ ...activeProfile, pinnedAppPackages: next });
  };

  const filteredApps = apps.filter(
    (a) =>
      a.label.toLowerCase().includes(search.toLowerCase()) ||
      a.packageName.toLowerCase().includes(search.toLowerCase())
  );

  return (
    <div className="space-y-5 overflow-x-hidden">
      {/* Favourites Order */}
      <div className="glass-panel rounded-3xl p-5 space-y-4">
        <div>
          <h2 className="font-semibold text-base flex items-center gap-2">
            <AppWindow className="w-4 h-4 text-white/85" />
            Favourites Order ({activeProfile.name})
          </h2>
          <p className="text-xs text-white/55 mt-0.5">
            Reorder favourite apps shown on your TV home screen.
          </p>
        </div>

        <div className="space-y-2.5">
          {pinned.map((pkg, idx) => {
            const app = apps.find((a) => a.packageName === pkg);
            return (
              <div
                key={pkg}
                className="glass-row rounded-2xl p-3 flex items-center justify-between gap-2 min-w-0"
              >
                <div className="flex items-center gap-3 min-w-0 flex-1">
                  <div className="w-9 h-9 rounded-xl bg-white/10 flex items-center justify-center text-xs font-bold overflow-hidden shrink-0">
                    {app?.iconUrl ? (
                      <img src={app.iconUrl} alt={app.label} className="w-full h-full object-cover" />
                    ) : (
                      (app?.label || pkg).slice(0, 2).toUpperCase()
                    )}
                  </div>
                  <div className="min-w-0 flex-1">
                    <div className="text-sm font-medium truncate">{app?.label || pkg}</div>
                    <div className="text-[11px] text-white/45 truncate">Slot #{idx + 1}</div>
                  </div>
                </div>
                <div className="flex items-center gap-1.5 shrink-0">
                  <button
                    onClick={() => movePin(idx, -1)}
                    className="p-2 rounded-xl bg-white/10 hover:bg-white/20"
                    aria-label="Move up"
                  >
                    <ArrowUp className="w-3.5 h-3.5" />
                  </button>
                  <button
                    onClick={() => movePin(idx, 1)}
                    className="p-2 rounded-xl bg-white/10 hover:bg-white/20"
                    aria-label="Move down"
                  >
                    <ArrowDown className="w-3.5 h-3.5" />
                  </button>
                  <button
                    onClick={() => togglePin(pkg)}
                    className="p-2 rounded-xl bg-white/10 hover:bg-rose-500/25 text-white/80 hover:text-rose-200"
                    aria-label="Unpin"
                  >
                    <PinOff className="w-3.5 h-3.5" />
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      </div>

      {/* HDMI Inputs Custom Names (mobile-safe stacked layout — zero overflow!) */}
      <div className="glass-panel rounded-3xl p-5 space-y-4">
        <h2 className="font-semibold text-base flex items-center gap-2">
          <Monitor className="w-4 h-4 text-white/85" />
          HDMI &amp; TV Inputs
        </h2>
        <div className="space-y-3">
          {inputs.map((inp) => {
            const val = inputEdits[inp.id] ?? inp.customLabel;
            return (
              <div
                key={inp.id}
                className="glass-row rounded-2xl p-3.5 space-y-2.5"
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="text-xs font-semibold text-white/75">{inp.label}</span>
                  <button
                    onClick={() => onSwitchInput(inp.id)}
                    className="px-3 py-1 rounded-full bg-white text-slate-950 font-semibold text-xs shrink-0"
                  >
                    Switch
                  </button>
                </div>
                <input
                  className="glass-input w-full rounded-xl px-3 py-2 text-sm"
                  placeholder="Friendly name (e.g. PS5, Apple TV)"
                  value={val}
                  onChange={(e) => setInputEdits({ ...inputEdits, [inp.id]: e.target.value })}
                  onBlur={() => void onRenameInput(inp.id, val)}
                  onKeyDown={(e) => e.key === 'Enter' && void onRenameInput(inp.id, val)}
                />
              </div>
            );
          })}
        </div>
      </div>

      {/* All Installed TV Apps */}
      <div className="glass-panel rounded-3xl p-5 space-y-4">
        <div className="space-y-2.5">
          <h2 className="font-semibold text-base">Installed TV Apps ({apps.length})</h2>
          <input
            className="glass-input w-full rounded-2xl px-3.5 py-2 text-sm"
            placeholder="Search installed apps…"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </div>

        <div className="space-y-2">
          {filteredApps.map((app) => {
            const isPinned = pinned.includes(app.packageName);
            return (
              <div
                key={app.packageName}
                className="glass-row rounded-2xl p-3 flex items-center justify-between gap-2 min-w-0"
              >
                <div className="min-w-0 flex-1">
                  <div className="text-sm font-medium truncate">{app.label}</div>
                </div>
                <div className="flex items-center gap-1.5 shrink-0">
                  <button
                    onClick={() => onLaunchApp(app.packageName)}
                    className="p-2 rounded-xl bg-white/10 hover:bg-white/20 text-white"
                    title="Launch on TV"
                  >
                    <Play className="w-3.5 h-3.5" />
                  </button>
                  <button
                    onClick={() => togglePin(app.packageName)}
                    className={`px-3 py-1.5 rounded-full text-xs font-medium flex items-center gap-1 transition ${
                      isPinned
                        ? 'bg-white text-slate-950'
                        : 'bg-white/10 hover:bg-white/20 text-white'
                    }`}
                  >
                    <Pin className="w-3 h-3" /> {isPinned ? 'Pinned' : 'Pin'}
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
};
