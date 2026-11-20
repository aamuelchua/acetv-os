import React from 'react';
import {
  ChevronUp,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  Home,
  ArrowLeft,
  Sparkles,
  MonitorPlay,
  Settings,
  Volume2,
  VolumeX,
} from 'lucide-react';

interface Props {
  onCommand: (cmd: string, value?: string | number) => void;
}

export const RemoteTab: React.FC<Props> = ({ onCommand }) => {
  return (
    <div className="max-w-md mx-auto glass-panel rounded-[2.5rem] p-8 space-y-8">
      <div className="text-center">
        <h2 className="font-semibold text-base">ACE TV Remote</h2>
        <p className="text-xs text-slate-400 mt-0.5">Control your Sony Bravia over Wi-Fi</p>
      </div>

      {/* Apple TV style circular D-Pad */}
      <div className="relative w-56 h-56 mx-auto rounded-full bg-white/[0.06] border border-white/15 shadow-inner flex items-center justify-center">
        <button
          onClick={() => onCommand('DPAD_UP')}
          className="absolute top-3 left-1/2 -translate-x-1/2 p-3 rounded-full hover:bg-white/15 active:scale-95 transition"
        >
          <ChevronUp className="w-6 h-6" />
        </button>
        <button
          onClick={() => onCommand('DPAD_DOWN')}
          className="absolute bottom-3 left-1/2 -translate-x-1/2 p-3 rounded-full hover:bg-white/15 active:scale-95 transition"
        >
          <ChevronDown className="w-6 h-6" />
        </button>
        <button
          onClick={() => onCommand('DPAD_LEFT')}
          className="absolute left-3 top-1/2 -translate-y-1/2 p-3 rounded-full hover:bg-white/15 active:scale-95 transition"
        >
          <ChevronLeft className="w-6 h-6" />
        </button>
        <button
          onClick={() => onCommand('DPAD_RIGHT')}
          className="absolute right-3 top-1/2 -translate-y-1/2 p-3 rounded-full hover:bg-white/15 active:scale-95 transition"
        >
          <ChevronRight className="w-6 h-6" />
        </button>
        <button
          onClick={() => onCommand('DPAD_CENTER')}
          className="w-20 h-20 rounded-full bg-white/15 hover:bg-sky-500/30 border border-white/25 font-semibold text-sm active:scale-95 transition"
        >
          OK
        </button>
      </div>

      {/* Action Buttons */}
      <div className="grid grid-cols-3 gap-3">
        {[
          { cmd: 'BACK', label: 'Back', icon: ArrowLeft },
          { cmd: 'HOME', label: 'Home', icon: Home },
          { cmd: 'OPEN_INPUTS', label: 'Inputs', icon: MonitorPlay },
          { cmd: 'SCREENSAVER_START', label: 'Ambient', icon: Sparkles },
          { cmd: 'OPEN_CONTROL_CENTER', label: 'Control', icon: Settings },
          { cmd: 'VOLUME_MUTE', label: 'Mute', icon: VolumeX },
        ].map(({ cmd, label, icon: Icon }) => (
          <button
            key={cmd}
            onClick={() => onCommand(cmd)}
            className="p-3.5 rounded-2xl bg-white/[0.06] hover:bg-white/[0.12] border border-white/10 flex flex-col items-center gap-1.5 text-xs active:scale-95 transition"
          >
            <Icon className="w-4 h-4 text-sky-300" />
            <span>{label}</span>
          </button>
        ))}
      </div>

      <div className="flex items-center justify-center gap-3">
        <button
          onClick={() => onCommand('VOLUME_DOWN')}
          className="flex-1 py-3 rounded-2xl bg-white/[0.06] hover:bg-white/[0.12] border border-white/10 text-xs font-medium flex items-center justify-center gap-1.5"
        >
          <Volume2 className="w-4 h-4" /> Vol −
        </button>
        <button
          onClick={() => onCommand('VOLUME_UP')}
          className="flex-1 py-3 rounded-2xl bg-white/[0.06] hover:bg-white/[0.12] border border-white/10 text-xs font-medium flex items-center justify-center gap-1.5"
        >
          <Volume2 className="w-4 h-4" /> Vol +
        </button>
      </div>
    </div>
  );
};
