import React, { useEffect, useRef, useState } from 'react';
import { Home, User, Sparkles, Check, Plus, Camera, X, Shield } from 'lucide-react';
import type { PhotoItem, UserProfile } from '../types';

interface Props {
  profiles: UserProfile[];
  photos: PhotoItem[];
  activeTvProfileId: string;
  matchedByIpProfileId?: string;
  onSelectProfile: (profileId: string) => Promise<void>;
  onCreateProfile: (payload: {
    name: string;
    accentColor: string;
    avatarFile?: File;
  }) => Promise<void>;
  onOpenAdmin?: () => void;
}

const ACCENTS = ['#38BDF8', '#A78BFA', '#34D399', '#F59E0B', '#FB7185', '#60A5FA'];

function isFamilyProfile(p: UserProfile): boolean {
  return (
    p.name.toLowerCase().includes('family') ||
    p.name.toLowerCase().includes('guest') ||
    p.tvTitle.toLowerCase().includes('living')
  );
}

export const ProfileGate: React.FC<Props> = ({
  profiles,
  photos,
  activeTvProfileId,
  matchedByIpProfileId,
  onSelectProfile,
  onCreateProfile,
  onOpenAdmin,
}) => {
  const [selectingId, setSelectingId] = useState<string | null>(null);
  const [bgIndex, setBgIndex] = useState(0);

  // New Profile creation modal state
  const [creatingOpen, setCreatingOpen] = useState(false);
  const [newName, setNewName] = useState('');
  const [newAccent, setNewAccent] = useState(ACCENTS[0]);
  const [avatarFile, setAvatarFile] = useState<File | undefined>(undefined);
  const [avatarPreview, setAvatarPreview] = useState<string>('');
  const [submittingNew, setSubmittingNew] = useState(false);
  const fileInputRef = useRef<HTMLInputElement>(null);

  const backdropPhotos = photos.filter((p) => p.url).slice(0, 8);

  useEffect(() => {
    if (backdropPhotos.length <= 1) return;
    const timer = setInterval(() => {
      setBgIndex((i) => (i + 1) % backdropPhotos.length);
    }, 6500);
    return () => clearInterval(timer);
  }, [backdropPhotos.length]);

  const handlePick = async (id: string) => {
    if (selectingId) return;
    setSelectingId(id);
    try {
      await onSelectProfile(id);
    } finally {
      setSelectingId(null);
    }
  };

  const handleAvatarChoose = (file?: File) => {
    if (!file) return;
    setAvatarFile(file);
    const url = URL.createObjectURL(file);
    setAvatarPreview(url);
  };

  const handleCreateSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = newName.trim();
    if (!trimmed || submittingNew) return;
    setSubmittingNew(true);
    try {
      await onCreateProfile({
        name: trimmed,
        accentColor: newAccent,
        avatarFile,
      });
      setCreatingOpen(false);
      setNewName('');
      setAvatarFile(undefined);
      setAvatarPreview('');
    } finally {
      setSubmittingNew(false);
    }
  };

  return (
    <div className="relative min-h-[100dvh] w-full overflow-hidden flex flex-col items-center justify-center px-6 py-12 bg-[#040711] text-white">
      {/* Rotating ambient home photos backdrop */}
      {backdropPhotos.map((photo, idx) => (
        <div
          key={photo.id}
          className={`absolute inset-0 bg-cover bg-center transition-opacity duration-[1800ms] ease-out scale-105 ${
            idx === bgIndex ? 'opacity-45' : 'opacity-0'
          }`}
          style={{ backgroundImage: `url("${photo.url}")` }}
        />
      ))}

      {/* Cinematic frosted vignette */}
      <div
        className="absolute inset-0 pointer-events-none"
        style={{
          background:
            'radial-gradient(circle at 50% 35%, rgba(8,13,26,0.45) 0%, rgba(4,7,17,0.86) 65%, rgba(3,5,12,0.96) 100%)',
        }}
      />

      {/* Subtle Admin Console shortcut in top-right */}
      {onOpenAdmin && (
        <button
          type="button"
          onClick={onOpenAdmin}
          className="absolute top-5 right-5 z-20 px-3.5 py-2 rounded-full bg-white/[0.08] hover:bg-white/15 border border-white/15 backdrop-blur-xl text-xs font-medium text-white/80 hover:text-white flex items-center gap-1.5 transition"
        >
          <Shield className="w-3.5 h-3.5 text-sky-300" />
          Admin Console
        </button>
      )}

      {/* Foreground Content */}
      <div className="relative z-10 w-full max-w-3xl flex flex-col items-center text-center space-y-10">
        <div className="space-y-3">
          <div className="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full bg-white/[0.08] border border-white/15 backdrop-blur-xl text-[11px] font-medium tracking-widest uppercase text-white/80">
            <Sparkles className="w-3.5 h-3.5 text-sky-300" />
            ACE TV OS
          </div>
          <h1 className="text-4xl sm:text-5xl font-extralight tracking-tight text-white">
            Welcome Home
          </h1>
          <p className="text-sm sm:text-base text-white/65 max-w-md mx-auto">
            Choose your profile or create a new one to personalise your TV, photos, and controls.
          </p>
        </div>

        {/* Netflix-style Profile Cards Grid + Add Profile */}
        <div className="flex flex-wrap items-start justify-center gap-6 sm:gap-8 w-full">
          {profiles.map((p) => {
            const isSelecting = selectingId === p.id;
            const isActiveOnTv = p.id === activeTvProfileId;
            const isIpMatch = p.id === matchedByIpProfileId;
            return (
              <button
                key={p.id}
                type="button"
                disabled={Boolean(selectingId)}
                onClick={() => handlePick(p.id)}
                className="group flex flex-col items-center gap-3.5 w-32 sm:w-36 focus:outline-none transition-transform duration-200 hover:scale-105 active:scale-95 disabled:opacity-60"
              >
                <div
                  className="relative w-28 h-28 sm:w-32 sm:h-32 rounded-[28px] overflow-hidden flex items-center justify-center bg-white/[0.08] backdrop-blur-2xl border-2 transition-all duration-200 shadow-2xl group-hover:shadow-[0_0_32px_rgba(255,255,255,0.22)]"
                  style={{
                    borderColor: isSelecting ? '#ffffff' : `${p.accentColor || '#38BDF8'}88`,
                  }}
                >
                  {p.avatarPhotoUrl ? (
                    <img
                      src={p.avatarPhotoUrl}
                      alt={p.name}
                      className="w-full h-full object-cover transition-transform duration-300 group-hover:scale-105"
                    />
                  ) : (
                    <div
                      className="w-full h-full flex items-center justify-center"
                      style={{
                        background: `linear-gradient(135deg, ${p.accentColor || '#38BDF8'}33, rgba(15,23,42,0.8))`,
                      }}
                    >
                      {isFamilyProfile(p) ? (
                        <Home className="w-11 h-11 text-white/90" />
                      ) : (
                        <User className="w-11 h-11 text-white/90" />
                      )}
                    </div>
                  )}

                  {isSelecting && (
                    <div className="absolute inset-0 bg-black/55 backdrop-blur-sm flex items-center justify-center">
                      <Check className="w-8 h-8 text-white animate-pulse" />
                    </div>
                  )}
                </div>

                <div className="space-y-1">
                  <div className="text-base font-medium text-white/90 group-hover:text-white truncate max-w-[140px]">
                    {p.name}
                  </div>
                  {(isIpMatch || isActiveOnTv) && (
                    <div className="text-[10px] font-medium text-sky-300/90 tracking-wide">
                      {isIpMatch ? 'Recognised Device' : 'Active on TV'}
                    </div>
                  )}
                </div>
              </button>
            );
          })}

          {/* Add New Profile Card */}
          <button
            type="button"
            onClick={() => setCreatingOpen(true)}
            className="group flex flex-col items-center gap-3.5 w-32 sm:w-36 focus:outline-none transition-transform duration-200 hover:scale-105 active:scale-95"
          >
            <div className="w-28 h-28 sm:w-32 sm:h-32 rounded-[28px] flex items-center justify-center bg-white/[0.05] hover:bg-white/[0.12] backdrop-blur-2xl border-2 border-dashed border-white/25 group-hover:border-white/60 transition-all duration-200">
              <Plus className="w-10 h-10 text-white/70 group-hover:text-white transition" />
            </div>
            <div className="text-base font-medium text-white/75 group-hover:text-white">
              Add Profile
            </div>
          </button>
        </div>

        <p className="text-xs text-white/45 max-w-sm">
          Saved locally on this phone — next time you open ACE TV, your profile will sign in and switch the TV automatically.
        </p>
      </div>

      {/* Create Profile Modal */}
      {creatingOpen && (
        <div
          className="fixed inset-0 z-50 bg-black/75 backdrop-blur-xl flex items-center justify-center p-4"
          onClick={() => !submittingNew && setCreatingOpen(false)}
        >
          <form
            onSubmit={handleCreateSubmit}
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-md rounded-3xl bg-[#0c1222]/95 border border-white/15 p-6 sm:p-7 space-y-6 shadow-2xl"
          >
            <div className="flex items-center justify-between">
              <div>
                <h2 className="text-lg font-semibold text-white">Create Your Profile</h2>
                <p className="text-xs text-white/55 mt-0.5">
                  Sets up your own private photos, folders, layout &amp; TV preferences.
                </p>
              </div>
              <button
                type="button"
                onClick={() => setCreatingOpen(false)}
                className="p-2 rounded-full hover:bg-white/10 text-white/65 hover:text-white"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            {/* Avatar Picker */}
            <div className="flex flex-col items-center gap-3">
              <button
                type="button"
                onClick={() => fileInputRef.current?.click()}
                className="relative w-24 h-24 rounded-full overflow-hidden flex items-center justify-center border-2 transition group"
                style={{ borderColor: newAccent }}
              >
                {avatarPreview ? (
                  <img src={avatarPreview} alt="Avatar preview" className="w-full h-full object-cover" />
                ) : (
                  <div
                    className="w-full h-full flex items-center justify-center"
                    style={{ background: `linear-gradient(135deg, ${newAccent}40, rgba(15,23,42,0.9))` }}
                  >
                    <User className="w-10 h-10 text-white/85" />
                  </div>
                )}
                <div className="absolute inset-0 bg-black/45 opacity-0 group-hover:opacity-100 flex items-center justify-center transition">
                  <Camera className="w-5 h-5 text-white" />
                </div>
              </button>
              <input
                ref={fileInputRef}
                type="file"
                accept="image/*"
                className="hidden"
                onChange={(e) => handleAvatarChoose(e.target.files?.[0])}
              />
              <button
                type="button"
                onClick={() => fileInputRef.current?.click()}
                className="text-xs text-sky-300 hover:text-sky-200 font-medium"
              >
                {avatarPreview ? 'Change profile photo' : 'Add optional photo'}
              </button>
            </div>

            {/* Name Input */}
            <div className="space-y-1.5">
              <label className="text-xs font-medium text-white/70">Profile Name</label>
              <input
                autoFocus
                required
                className="glass-input w-full rounded-2xl px-4 py-3 text-sm"
                placeholder="e.g. Sarah, Alex, Kids…"
                value={newName}
                onChange={(e) => setNewName(e.target.value)}
              />
            </div>

            {/* Accent Color */}
            <div className="space-y-2">
              <label className="text-xs font-medium text-white/70">Accent Color</label>
              <div className="flex items-center gap-2.5">
                {ACCENTS.map((c) => (
                  <button
                    key={c}
                    type="button"
                    onClick={() => setNewAccent(c)}
                    className={`w-8 h-8 rounded-full transition flex items-center justify-center ${
                      newAccent === c ? 'ring-2 ring-white scale-110' : 'opacity-70 hover:opacity-100'
                    }`}
                    style={{ backgroundColor: c }}
                  >
                    {newAccent === c && <Check className="w-4 h-4 text-slate-950 stroke-[3]" />}
                  </button>
                ))}
              </div>
            </div>

            <div className="flex items-center justify-end gap-2.5 pt-2">
              <button
                type="button"
                disabled={submittingNew}
                onClick={() => setCreatingOpen(false)}
                className="px-4 py-2.5 rounded-full glass-pill text-xs font-medium"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={!newName.trim() || submittingNew}
                className="px-5 py-2.5 rounded-full bg-white text-slate-950 font-semibold text-xs hover:bg-white/90 disabled:opacity-40 transition"
              >
                {submittingNew ? 'Creating…' : 'Create & Sign In'}
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
};
