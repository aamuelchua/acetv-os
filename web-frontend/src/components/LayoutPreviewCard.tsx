import React from 'react';
import type { LayoutStyle } from '../types';

export const LAYOUT_META: Array<{
  id: LayoutStyle;
  name: string;
  category: 'Minimal' | 'Classic' | 'Complications';
  desc: string;
}> = [
  {
    id: 'MINIMAL_ZEN',
    name: 'Minimal Zen',
    category: 'Minimal',
    desc: 'Ultra-clean corner clock & maximum 4K wallpaper space',
  },
  {
    id: 'CINEMA_GALLERY',
    name: 'Cinema Gallery',
    category: 'Minimal',
    desc: 'Art-frame view with a single floating time & weather pill',
  },
  {
    id: 'CLASSIC_RIGHT',
    name: 'Classic Forecast',
    category: 'Classic',
    desc: 'Clock & 5-day forecast on the right, greeting on the left',
  },
  {
    id: 'LOCKSCREEN_LEFT',
    name: 'Apple Lock Screen',
    category: 'Classic',
    desc: 'Large thin left clock & inline weather',
  },
  {
    id: 'DEPTH_CENTER',
    name: 'Apple Depth Clock',
    category: 'Classic',
    desc: 'Centered clock behind wallpaper foreground',
  },
  {
    id: 'AMBIENT_SPLIT',
    name: 'Smart Home Split',
    category: 'Complications',
    desc: 'Clock paired with Calendar Up Next & forecast',
  },
  {
    id: 'COMPLICATIONS_DASH',
    name: 'Complications Hub',
    category: 'Complications',
    desc: 'Modular pills for weather, next event, reminders & notes',
  },
  {
    id: 'BENTO_COMMAND',
    name: 'Bento Command',
    category: 'Complications',
    desc: '3-card glass bento dashboard for clock, weather & agenda',
  },
];

export const LayoutMiniPreview: React.FC<{ styleId: LayoutStyle }> = ({ styleId }) => {
  return (
    <div className="relative w-full aspect-video rounded-xl overflow-hidden bg-gradient-to-b from-slate-700/80 via-slate-800/80 to-slate-950 border border-white/15 p-2 flex flex-col justify-between">
      {/* Top Band */}
      {styleId === 'MINIMAL_ZEN' && (
        <div className="flex items-start justify-between">
          <div className="flex gap-1">
            <span className="w-2.5 h-2.5 rounded-full bg-white/30" />
            <span className="w-2.5 h-2.5 rounded-full bg-white/20" />
          </div>
          <div className="text-right">
            <div className="text-[11px] font-extralight leading-none text-white/95">9:41</div>
            <div className="w-8 h-1 rounded-full bg-white/35 mt-1 ml-auto" />
          </div>
        </div>
      )}

      {styleId === 'CINEMA_GALLERY' && (
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-1">
            <span className="w-2.5 h-2.5 rounded-full bg-white/30" />
            <span className="w-2.5 h-2.5 rounded-full bg-white/20" />
          </div>
          <div className="px-2 py-0.5 rounded-full bg-white/15 border border-white/20 text-[8px] text-white/90 font-medium">
            29° · 9:41
          </div>
        </div>
      )}

      {styleId === 'CLASSIC_RIGHT' && (
        <div className="flex items-start justify-between">
          <div className="space-y-1">
            <div className="flex gap-1">
              <span className="w-2.5 h-2.5 rounded-full bg-white/30" />
              <span className="w-2.5 h-2.5 rounded-full bg-white/20" />
            </div>
            <div className="w-14 h-1.5 rounded-full bg-white/50" />
          </div>
          <div className="flex flex-col items-end gap-1">
            <div className="text-[11px] font-light leading-none text-white">9:41</div>
            <div className="w-16 h-6 rounded-md bg-white/15 border border-white/15 flex items-center justify-around px-1">
              {[0, 1, 2, 3, 4].map((i) => (
                <span key={i} className="w-1.5 h-3 rounded-sm bg-white/45" />
              ))}
            </div>
          </div>
        </div>
      )}

      {styleId === 'LOCKSCREEN_LEFT' && (
        <div className="flex items-start justify-between">
          <div className="space-y-0.5">
            <div className="w-10 h-1 rounded-full bg-white/45" />
            <div className="text-[16px] font-extralight leading-none text-white">9:41</div>
            <div className="w-12 h-1 rounded-full bg-white/60" />
          </div>
          <div className="flex gap-1">
            <span className="w-2.5 h-2.5 rounded-full bg-white/30" />
            <span className="w-2.5 h-2.5 rounded-full bg-white/20" />
          </div>
        </div>
      )}

      {styleId === 'DEPTH_CENTER' && (
        <div className="relative flex-1 flex flex-col items-center justify-center">
          <div className="w-12 h-1 rounded-full bg-white/50 mb-0.5" />
          <div className="text-[22px] font-bold leading-none text-white tracking-tight">9:41</div>
          <svg
            viewBox="0 0 120 26"
            className="w-full h-5 -mt-2.5 pointer-events-none"
            preserveAspectRatio="none"
          >
            <path
              d="M0,26 L0,16 Q25,4 48,14 T92,7 L120,16 L120,26 Z"
              fill="#0b1324"
              fillOpacity="0.92"
            />
          </svg>
        </div>
      )}

      {styleId === 'AMBIENT_SPLIT' && (
        <div className="flex items-start justify-between gap-2">
          <div className="space-y-1">
            <div className="flex gap-1">
              <span className="w-2.5 h-2.5 rounded-full bg-white/30" />
              <span className="w-2.5 h-2.5 rounded-full bg-white/20" />
            </div>
            <div className="text-[13px] font-light leading-none text-white">9:41</div>
            <div className="w-12 h-1 rounded-full bg-white/45" />
          </div>
          <div className="w-16 h-10 rounded-lg bg-white/15 border border-white/20 p-1.5 space-y-1">
            <div className="w-8 h-1 rounded-full bg-white/70" />
            <div className="w-12 h-1 rounded-full bg-white/40" />
            <div className="w-10 h-1 rounded-full bg-white/30" />
          </div>
        </div>
      )}

      {styleId === 'COMPLICATIONS_DASH' && (
        <div className="space-y-1.5">
          <div className="flex items-center justify-between">
            <div className="flex gap-1">
              <span className="w-2.5 h-2.5 rounded-full bg-white/30" />
              <span className="w-2.5 h-2.5 rounded-full bg-white/20" />
            </div>
            <div className="text-[11px] font-light leading-none text-white">9:41</div>
          </div>
          <div className="grid grid-cols-3 gap-1">
            {[0, 1, 2].map((i) => (
              <div
                key={i}
                className="h-5 rounded-md bg-white/15 border border-white/20 px-1 flex items-center gap-1"
              >
                <span className="w-2 h-2 rounded-full bg-white/50 shrink-0" />
                <span className="w-full h-1 rounded-full bg-white/40" />
              </div>
            ))}
          </div>
        </div>
      )}

      {styleId === 'BENTO_COMMAND' && (
        <div className="space-y-1.5">
          <div className="flex items-center gap-1">
            <span className="w-2 h-2 rounded-full bg-white/30" />
            <span className="w-10 h-1 rounded-full bg-white/45" />
          </div>
          <div className="grid grid-cols-3 gap-1">
            <div className="h-9 rounded-lg bg-white/15 border border-white/20 p-1 flex flex-col justify-between">
              <div className="w-5 h-0.5 bg-white/40" />
              <div className="text-[9px] font-semibold text-white leading-none">9:41</div>
            </div>
            <div className="h-9 rounded-lg bg-white/15 border border-white/20 p-1 flex flex-col justify-between">
              <div className="text-[8px] text-white/90 leading-none">29°</div>
              <div className="flex justify-between">
                {[0, 1, 2, 3].map((i) => (
                  <span key={i} className="w-1 h-2 bg-white/40 rounded-sm" />
                ))}
              </div>
            </div>
            <div className="h-9 rounded-lg bg-white/15 border border-white/20 p-1 space-y-1">
              <div className="w-8 h-1 rounded-full bg-white/60" />
              <div className="w-10 h-1 rounded-full bg-white/35" />
              <div className="w-6 h-1 rounded-full bg-white/30" />
            </div>
          </div>
        </div>
      )}

      {/* Bottom Favourites Row */}
      <div className="grid grid-cols-5 gap-1 pt-1">
        {['bg-sky-500/60', 'bg-amber-500/60', 'bg-indigo-500/60', 'bg-emerald-500/60', 'bg-rose-500/60'].map(
          (bg, i) => (
            <div
              key={i}
              className={`h-3 rounded ${bg} ${i === 0 ? 'ring-1 ring-white' : ''}`}
            />
          )
        )}
      </div>
    </div>
  );
};
