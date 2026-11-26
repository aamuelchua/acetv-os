import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  Upload,
  Trash2,
  Image as ImageIcon,
  Check,
  Sparkles,
  Folder,
  FolderPlus,
  MapPin,
  User,
  Pencil,
  X,
  Search,
  LocateFixed,
  Shuffle,
} from 'lucide-react';
import type { PhotoItem, UserProfile } from '../types';
import {
  reverseGeocode,
  searchLocations,
  type LocationSuggestion,
} from '../utils/exifGps';

interface Props {
  photos: PhotoItem[];
  profiles: UserProfile[];
  activeProfile: UserProfile;
  onUpload: (
    files: FileList,
    meta: {
      caption: string;
      location: string;
      folder: string;
      uploadedBy: string;
      profileId: string;
      includeInScreensaver: boolean;
    }
  ) => Promise<void>;
  onSetWallpaper: (photoId: string) => Promise<void>;
  onSetScreensaverFolder: (folder: string) => Promise<void>;
  onUpdatePhoto: (photo: PhotoItem) => Promise<void>;
  onDelete: (id: string) => Promise<void>;
}

interface LocationPickerProps {
  value: string;
  placeholder?: string;
  onSelect: (location: string) => void;
  onChangeText?: (text: string) => void;
}

const LocationPickerInput: React.FC<LocationPickerProps> = ({
  value,
  placeholder = 'Search city, place, or GPS…',
  onSelect,
  onChangeText,
}) => {
  const [query, setQuery] = useState(value);
  const [suggestions, setSuggestions] = useState<LocationSuggestion[]>([]);
  const [searching, setSearching] = useState(false);
  const [open, setOpen] = useState(false);
  const [locating, setLocating] = useState(false);

  useEffect(() => {
    setQuery(value);
  }, [value]);

  useEffect(() => {
    if (!open || query.trim().length < 2) {
      setSuggestions([]);
      return;
    }
    let cancelled = false;
    const timer = setTimeout(async () => {
      setSearching(true);
      const res = await searchLocations(query);
      if (!cancelled) {
        setSuggestions(res);
        setSearching(false);
      }
    }, 260);
    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [query, open]);

  const handleUseCurrentLocation = () => {
    if (!navigator.geolocation) return;
    setLocating(true);
    navigator.geolocation.getCurrentPosition(
      async (pos) => {
        const place = await reverseGeocode(pos.coords.latitude, pos.coords.longitude);
        setLocating(false);
        if (place) {
          setQuery(place);
          onChangeText?.(place);
          onSelect(place);
          setOpen(false);
        }
      },
      () => setLocating(false),
      { enableHighAccuracy: false, timeout: 8000 }
    );
  };

  const commitValue = (val: string) => {
    const trimmed = val.trim();
    setQuery(trimmed);
    onChangeText?.(trimmed);
    onSelect(trimmed);
    setOpen(false);
  };

  return (
    <div className="relative">
      <div className="flex items-center gap-1.5">
        <div className="relative flex-1 min-w-0">
          <Search className="w-3.5 h-3.5 text-white/45 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
          <input
            className="glass-input w-full rounded-2xl pl-8 pr-3 py-2 text-sm"
            placeholder={placeholder}
            value={query}
            onFocus={() => setOpen(true)}
            onChange={(e) => {
              const v = e.target.value;
              setQuery(v);
              onChangeText?.(v);
              setOpen(true);
            }}
            onKeyDown={(e) => {
              if (e.key === 'Enter') {
                e.preventDefault();
                commitValue(query);
              }
            }}
            onBlur={() => {
              // Slight delay so clicks on dropdown items fire first
              setTimeout(() => {
                setOpen(false);
                if (query.trim() !== value.trim()) {
                  onSelect(query.trim());
                }
              }, 180);
            }}
          />
        </div>
        <button
          type="button"
          onMouseDown={(e) => e.preventDefault()}
          onClick={handleUseCurrentLocation}
          className="p-2.5 rounded-2xl bg-white/[0.06] hover:bg-white/15 border border-white/12 text-white/75 hover:text-white transition shrink-0"
          title="Use current location"
        >
          <LocateFixed className={`w-4 h-4 ${locating ? 'animate-pulse text-sky-300' : ''}`} />
        </button>
      </div>

      {open && (suggestions.length > 0 || searching || query.trim().length >= 2) && (
        <div className="absolute left-0 right-0 mt-1.5 z-40 rounded-2xl bg-[#0d1324]/95 backdrop-blur-2xl border border-white/15 shadow-2xl overflow-hidden">
          {searching && (
            <div className="px-3.5 py-2.5 text-xs text-white/50">Searching locations…</div>
          )}
          {!searching &&
            suggestions.map((s) => (
              <button
                key={`${s.label}-${s.lat}-${s.lon}`}
                type="button"
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => commitValue(s.label)}
                className="w-full text-left px-3.5 py-2.5 hover:bg-white/10 transition flex items-center gap-2.5 border-b border-white/[0.06] last:border-b-0"
              >
                <MapPin className="w-3.5 h-3.5 text-white/60 shrink-0" />
                <div className="min-w-0">
                  <div className="text-xs font-medium text-white truncate">{s.label}</div>
                  {s.detail && (
                    <div className="text-[11px] text-white/45 truncate">{s.detail}</div>
                  )}
                </div>
              </button>
            ))}
          {!searching && query.trim().length >= 2 && (
            <button
              type="button"
              onMouseDown={(e) => e.preventDefault()}
              onClick={() => commitValue(query)}
              className="w-full text-left px-3.5 py-2.5 hover:bg-white/10 transition flex items-center gap-2 text-xs text-white/75"
            >
              <Check className="w-3.5 h-3.5 text-white/60 shrink-0" />
              <span className="truncate">Use &ldquo;{query.trim()}&rdquo;</span>
            </button>
          )}
        </div>
      )}
    </div>
  );
};

export const PhotosTab: React.FC<Props> = ({
  photos,
  activeProfile,
  onUpload,
  onSetWallpaper,
  onSetScreensaverFolder,
  onUpdatePhoto,
  onDelete,
}) => {
  const inputRef = useRef<HTMLInputElement>(null);
  const [selectedFolder, setSelectedFolder] = useState<string>(''); // "" = All
  const [customFolders, setCustomFolders] = useState<string[]>([]);
  const [newFolderName, setNewFolderName] = useState('');
  const [addingFolder, setAddingFolder] = useState(false);

  const [location, setLocation] = useState('');
  const [caption, setCaption] = useState('');
  const [uploadFolder, setUploadFolder] = useState('Shared');
  const [uploadScope, setUploadScope] = useState<'shared' | 'personal'>('shared');
  const [uploading, setUploading] = useState(false);

  // Per-photo inline editor state
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editName, setEditName] = useState('');
  const [editLocation, setEditLocation] = useState('');

  // Optional shuffle seed for browsing randomised order right in the companion app
  const [shuffleSeed, setShuffleSeed] = useState(0);

  const folders = useMemo(() => {
    const set = new Set<string>(['Shared', 'Landscapes', ...customFolders]);
    photos.forEach((p) => {
      if (p.folder) set.add(p.folder);
    });
    if (activeProfile.screensaverFolder) set.add(activeProfile.screensaverFolder);
    return Array.from(set);
  }, [photos, customFolders, activeProfile.screensaverFolder]);

  const filteredPhotos = useMemo(() => {
    const list = !selectedFolder
      ? [...photos]
      : photos.filter(
          (p) => (p.folder || 'Shared').toLowerCase() === selectedFolder.toLowerCase()
        );
    if (shuffleSeed === 0) return list;
    // Deterministic Fisher-Yates shuffle per seed press
    let s = shuffleSeed;
    for (let i = list.length - 1; i > 0; i--) {
      s = (s * 1664525 + 1013904223) % 4294967296;
      const j = s % (i + 1);
      [list[i], list[j]] = [list[j], list[i]];
    }
    return list;
  }, [photos, selectedFolder, shuffleSeed]);

  const activeSsFolder = activeProfile.screensaverFolder || '';

  const handleAddFolder = () => {
    const trimmed = newFolderName.trim();
    if (!trimmed) return;
    if (!folders.some((f) => f.toLowerCase() === trimmed.toLowerCase())) {
      setCustomFolders((prev) => [...prev, trimmed]);
    }
    setSelectedFolder(trimmed);
    setUploadFolder(trimmed);
    setNewFolderName('');
    setAddingFolder(false);
  };

  const handleFiles = async (files: FileList | null) => {
    if (!files || files.length === 0) return;
    setUploading(true);
    try {
      await onUpload(files, {
        caption,
        location,
        folder: selectedFolder || uploadFolder || 'Shared',
        uploadedBy: activeProfile.name,
        profileId: uploadScope === 'personal' ? activeProfile.id : '',
        includeInScreensaver: true,
      });
      setCaption('');
      setLocation('');
    } finally {
      setUploading(false);
    }
  };

  const openEditor = (photo: PhotoItem) => {
    if (editingId === photo.id) {
      setEditingId(null);
      return;
    }
    setEditingId(photo.id);
    setEditName(photo.caption || '');
    setEditLocation(photo.location || '');
  };

  return (
    <div className="space-y-5">
      {/* Folders Strip + Active Screensaver + Shuffle */}
      <div className="glass-panel rounded-3xl p-5 space-y-4">
        <div className="flex items-center justify-between gap-3">
          <div>
            <h2 className="font-semibold text-base flex items-center gap-2">
              <Folder className="w-4 h-4 text-white/85" />
              Photo Folders
            </h2>
            <p className="text-xs text-white/55 mt-0.5">
              Active Screensaver:{' '}
              <span className="text-white font-medium">
                {activeSsFolder || 'All Folders'}
              </span>{' '}
              · Randomised order
            </p>
          </div>
          <div className="flex items-center gap-2">
            <button
              onClick={() => setShuffleSeed((s) => s + 1)}
              className="p-2 rounded-full glass-pill hover:bg-white/15 transition"
              title="Shuffle photo order"
            >
              <Shuffle className="w-3.5 h-3.5 text-white/85" />
            </button>
            <button
              onClick={() => setAddingFolder(!addingFolder)}
              className="px-3 py-1.5 rounded-full glass-pill text-xs font-medium flex items-center gap-1.5 hover:bg-white/15 transition"
            >
              <FolderPlus className="w-3.5 h-3.5" /> New Folder
            </button>
          </div>
        </div>

        {addingFolder && (
          <div className="flex gap-2">
            <input
              className="glass-input flex-1 rounded-2xl px-3.5 py-2 text-sm"
              placeholder="Folder name (e.g. Japan Trip, Family)"
              value={newFolderName}
              onChange={(e) => setNewFolderName(e.target.value)}
              onKeyDown={(e) => e.key === 'Enter' && handleAddFolder()}
            />
            <button
              onClick={handleAddFolder}
              className="px-4 py-2 rounded-2xl bg-white text-slate-950 font-semibold text-xs"
            >
              Create
            </button>
          </div>
        )}

        <div className="flex gap-2 overflow-x-auto pb-1">
          <button
            onClick={() => setSelectedFolder('')}
            className={`px-3.5 py-1.5 rounded-full text-xs font-medium border whitespace-nowrap transition flex items-center gap-1.5 ${
              selectedFolder === ''
                ? 'bg-white text-slate-950 border-white'
                : 'bg-white/[0.05] text-white/75 border-white/10 hover:bg-white/10'
            }`}
          >
            All Photos
            {activeSsFolder === '' && <Sparkles className="w-3 h-3" />}
          </button>

          {folders.map((folder) => {
            const isSelected = selectedFolder === folder;
            const isSs = activeSsFolder.toLowerCase() === folder.toLowerCase();
            return (
              <button
                key={folder}
                onClick={() => {
                  setSelectedFolder(folder);
                  setUploadFolder(folder);
                }}
                className={`px-3.5 py-1.5 rounded-full text-xs font-medium border whitespace-nowrap transition flex items-center gap-1.5 ${
                  isSelected
                    ? 'bg-white text-slate-950 border-white'
                    : 'bg-white/[0.05] text-white/75 border-white/10 hover:bg-white/10'
                }`}
              >
                <Folder className="w-3 h-3" />
                {folder}
                {isSs && <Sparkles className="w-3 h-3" />}
              </button>
            );
          })}
        </div>

        {/* Set currently viewed folder as active screensaver */}
        <div className="flex items-center justify-between pt-1 border-t border-white/10">
          <span className="text-xs text-white/60">
            {selectedFolder
              ? `Viewing "${selectedFolder}" (${filteredPhotos.length})`
              : `All folders (${filteredPhotos.length})`}
          </span>
          <button
            onClick={() => onSetScreensaverFolder(selectedFolder)}
            className={`px-3.5 py-1.5 rounded-full text-xs font-medium flex items-center gap-1.5 transition ${
              activeSsFolder.toLowerCase() === selectedFolder.toLowerCase()
                ? 'bg-white/15 text-white border border-white/30'
                : 'bg-white text-slate-950 hover:bg-white/90'
            }`}
          >
            {activeSsFolder.toLowerCase() === selectedFolder.toLowerCase() ? (
              <>
                <Check className="w-3.5 h-3.5" /> Active Screensaver
              </>
            ) : (
              <>
                <Sparkles className="w-3.5 h-3.5" /> Use as Screensaver
              </>
            )}
          </button>
        </div>
      </div>

      {/* Upload Dropzone with Location Picker */}
      <div className="glass-panel rounded-3xl p-5 space-y-3.5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h3 className="font-semibold text-sm flex items-center gap-2">
            <Upload className="w-4 h-4 text-white/85" />
            Upload Photos as {activeProfile.name}
          </h3>
          <div className="flex items-center gap-1 p-1 rounded-full bg-white/[0.06] border border-white/10">
            <button
              type="button"
              onClick={() => setUploadScope('shared')}
              className={`px-3 py-1 rounded-full text-[11px] font-medium transition ${
                uploadScope === 'shared'
                  ? 'bg-white text-slate-950'
                  : 'text-white/70 hover:text-white'
              }`}
            >
              Shared
            </button>
            <button
              type="button"
              onClick={() => setUploadScope('personal')}
              className={`px-3 py-1 rounded-full text-[11px] font-medium transition ${
                uploadScope === 'personal'
                  ? 'bg-white text-slate-950'
                  : 'text-white/70 hover:text-white'
              }`}
            >
              Only {activeProfile.name}
            </button>
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
          <LocationPickerInput
            value={location}
            placeholder="Location (auto GPS or search…)"
            onChangeText={setLocation}
            onSelect={setLocation}
          />
          <input
            className="glass-input rounded-2xl px-3.5 py-2 text-sm"
            placeholder="Optional photo name"
            value={caption}
            onChange={(e) => setCaption(e.target.value)}
          />
          <select
            className="glass-input rounded-2xl px-3.5 py-2 text-sm"
            value={selectedFolder || uploadFolder}
            onChange={(e) => setUploadFolder(e.target.value)}
          >
            {folders.map((f) => (
              <option key={f} value={f}>
                Folder: {f}
              </option>
            ))}
          </select>
        </div>

        <div
          onClick={() => inputRef.current?.click()}
          onDragOver={(e) => e.preventDefault()}
          onDrop={(e) => {
            e.preventDefault();
            handleFiles(e.dataTransfer.files);
          }}
          className="border border-dashed border-white/25 hover:border-white/60 rounded-2xl p-6 text-center cursor-pointer transition bg-white/[0.02] hover:bg-white/[0.05]"
        >
          <input
            ref={inputRef}
            type="file"
            accept="image/*"
            multiple
            className="hidden"
            onChange={(e) => handleFiles(e.target.files)}
          />
          <ImageIcon className="w-6 h-6 text-white/80 mx-auto mb-1.5" />
          <p className="text-sm font-medium">
            {uploading ? 'Uploading to TV…' : 'Choose or drop 4K photos'}
          </p>
          <p className="text-[11px] text-white/45 mt-0.5">
            Stored directly on your TV · EXIF GPS auto-resolved to place names
          </p>
        </div>
      </div>

      {/* Photo Grid — Location First + Organise Folder + Edit Name & Location */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        {filteredPhotos.map((photo) => {
          const isWallpaper = activeProfile.wallpaperPhotoId === photo.id;
          const isEditing = editingId === photo.id;
          const primaryLocation = photo.location || photo.caption || 'No location';
          const uploader = photo.uploadedBy || 'Shared Library';

          return (
            <div
              key={photo.id}
              className="glass-panel rounded-3xl overflow-visible flex flex-col justify-between"
            >
              <div className="relative h-44 bg-slate-900 rounded-t-3xl overflow-hidden">
                <img
                  src={photo.url}
                  alt={primaryLocation}
                  className="w-full h-full object-cover"
                />
                {isWallpaper && (
                  <span className="absolute top-3 left-3 px-2.5 py-1 rounded-full text-[11px] font-semibold bg-white text-slate-950 flex items-center gap-1">
                    <Check className="w-3 h-3" /> Wallpaper
                  </span>
                )}
                {photo.profileId && (
                  <span className="absolute top-3 right-3 px-2.5 py-1 rounded-full text-[10px] font-semibold bg-black/65 backdrop-blur-md text-white border border-white/20">
                    Personal
                  </span>
                )}
              </div>

              <div className="p-4 space-y-3">
                <div className="space-y-1">
                  <div className="font-medium text-sm flex items-center gap-1.5 truncate">
                    <MapPin className="w-3.5 h-3.5 text-white/65 shrink-0" />
                    <span className="truncate">{primaryLocation}</span>
                  </div>
                  {photo.caption && photo.caption !== primaryLocation && (
                    <div className="text-xs text-white/75 truncate">{photo.caption}</div>
                  )}
                  <div className="text-xs text-white/50 flex items-center gap-1.5 truncate">
                    <User className="w-3 h-3 text-white/45 shrink-0" />
                    <span className="truncate">
                      Uploaded by {uploader}
                      {photo.uploadedAt && photo.uploadedAt !== 'Built-in'
                        ? ` · ${photo.uploadedAt}`
                        : ''}
                    </span>
                  </div>
                </div>

                {/* Inline Edit Panel: Rename + Location Picker (instant save) */}
                {isEditing && (
                  <div className="space-y-2.5 pt-2 border-t border-white/10">
                    <div>
                      <label className="text-[11px] text-white/55 block mb-1">
                        Photo Name
                      </label>
                      <input
                        className="glass-input w-full rounded-2xl px-3 py-2 text-sm"
                        placeholder="Give this photo a name…"
                        value={editName}
                        onChange={(e) => setEditName(e.target.value)}
                        onBlur={() => {
                          if (editName.trim() !== (photo.caption || '').trim()) {
                            onUpdatePhoto({ ...photo, caption: editName.trim() });
                          }
                        }}
                        onKeyDown={(e) => {
                          if (e.key === 'Enter') {
                            e.preventDefault();
                            onUpdatePhoto({ ...photo, caption: editName.trim() });
                          }
                        }}
                      />
                    </div>
                    <div>
                      <label className="text-[11px] text-white/55 block mb-1">
                        Location Picker
                      </label>
                      <LocationPickerInput
                        value={editLocation}
                        placeholder="Search location or GPS…"
                        onChangeText={setEditLocation}
                        onSelect={(loc) => {
                          setEditLocation(loc);
                          if (loc !== (photo.location || '')) {
                            onUpdatePhoto({ ...photo, location: loc });
                          }
                        }}
                      />
                    </div>
                  </div>
                )}

                {/* Organise Folder + Edit + Set Home + Delete */}
                <div className="flex items-center gap-2">
                  <select
                    className="glass-input rounded-xl px-2.5 py-1.5 text-xs flex-1 min-w-0"
                    value={photo.folder || 'Shared'}
                    onChange={(e) =>
                      onUpdatePhoto({ ...photo, folder: e.target.value })
                    }
                    title="Move to folder"
                  >
                    {folders.map((f) => (
                      <option key={f} value={f}>
                        {f}
                      </option>
                    ))}
                  </select>

                  <button
                    onClick={() => openEditor(photo)}
                    className={`p-1.5 rounded-xl border transition ${
                      isEditing
                        ? 'bg-white text-slate-950 border-white'
                        : 'bg-white/10 hover:bg-white/20 border-white/10 text-white/80'
                    }`}
                    title="Edit name & location"
                  >
                    {isEditing ? (
                      <X className="w-3.5 h-3.5" />
                    ) : (
                      <Pencil className="w-3.5 h-3.5" />
                    )}
                  </button>

                  <button
                    onClick={() => onSetWallpaper(photo.id)}
                    className={`px-3 py-1.5 rounded-xl text-xs font-medium border transition shrink-0 ${
                      isWallpaper
                        ? 'bg-white text-slate-950 border-white'
                        : 'bg-white/10 hover:bg-white/20 border-white/10'
                    }`}
                  >
                    {isWallpaper ? 'Wallpaper' : 'Set Home'}
                  </button>

                  <button
                    onClick={() => onDelete(photo.id)}
                    className="p-1.5 rounded-xl bg-white/5 hover:bg-rose-500/25 border border-white/10 text-white/70 hover:text-rose-200 transition shrink-0"
                    title={
                      photo.id.startsWith('builtin-')
                        ? 'Remove default image from screensaver'
                        : 'Delete photo'
                    }
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};
