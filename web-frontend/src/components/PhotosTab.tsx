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
  Globe,
  Lock,
  LayoutGrid,
  CheckSquare,
  Square,
  FolderInput,
  FolderMinus,
} from 'lucide-react';
import type { PhotoFolder, PhotoItem, UserProfile } from '../types';
import {
  reverseGeocode,
  searchLocations,
  type LocationSuggestion,
} from '../utils/exifGps';

interface Props {
  photos: PhotoItem[];
  folders: PhotoFolder[];
  profiles: UserProfile[];
  activeProfile: UserProfile;
  onUpload: (
    files: FileList,
    meta: {
      caption: string;
      location: string;
      folder: string;
      folderIds: string[];
      uploadedBy: string;
      profileId: string;
      includeInScreensaver: boolean;
    }
  ) => Promise<void>;
  onSaveFolder: (folder: PhotoFolder) => Promise<PhotoFolder>;
  onDeleteFolder: (folderId: string) => Promise<void>;
  onBatchFolders: (payload: {
    photoIds: string[];
    addFolderIds?: string[];
    removeFolderIds?: string[];
  }) => Promise<void>;
  onSetWallpaper: (photoId: string) => Promise<void>;
  onSetScreensaverFolder: (folderId: string) => Promise<void>;
  onTogglePersonalCollage: (enabled: boolean) => Promise<void>;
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

interface DragBox {
  startX: number;
  startY: number;
  curX: number;
  curY: number;
}

export const PhotosTab: React.FC<Props> = ({
  photos,
  folders,
  profiles,
  activeProfile,
  onUpload,
  onSaveFolder,
  onDeleteFolder,
  onBatchFolders,
  onSetWallpaper,
  onSetScreensaverFolder,
  onTogglePersonalCollage,
  onUpdatePhoto,
  onDelete,
}) => {
  const inputRef = useRef<HTMLInputElement>(null);
  const gridRef = useRef<HTMLDivElement>(null);
  const cardRefs = useRef<Record<string, HTMLDivElement | null>>({});

  // "" = Personal (All My Photos); otherwise a PhotoFolder.id
  const [selectedFolderId, setSelectedFolderId] = useState<string>('');
  const [newFolderName, setNewFolderName] = useState('');
  const [newFolderPublic, setNewFolderPublic] = useState(false);
  const [newFolderCollage, setNewFolderCollage] = useState(false);
  const [addingFolder, setAddingFolder] = useState(false);

  const [location, setLocation] = useState('');
  const [caption, setCaption] = useState('');
  const [uploadTargetFolderIds, setUploadTargetFolderIds] = useState<string[]>([]);
  const [uploading, setUploading] = useState(false);

  // Per-photo inline editor & folder checklist popover
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editName, setEditName] = useState('');
  const [editLocation, setEditLocation] = useState('');
  const [folderMenuPhotoId, setFolderMenuPhotoId] = useState<string | null>(null);

  // Box-select & mass organization state
  const [selectMode, setSelectMode] = useState(false);
  const [selectedPhotoIds, setSelectedPhotoIds] = useState<Set<string>>(new Set());
  const [dragBox, setDragBox] = useState<DragBox | null>(null);
  const [batchModalOpen, setBatchModalOpen] = useState(false);
  const [batchTargetFolders, setBatchTargetFolders] = useState<Set<string>>(new Set());

  const [shuffleSeed, setShuffleSeed] = useState(0);

  // Split folders cleanly by ownership
  const myFolders = useMemo(
    () => folders.filter((f) => f.ownerProfileId === activeProfile.id),
    [folders, activeProfile.id]
  );
  const familyPublicFolders = useMemo(
    () =>
      folders.filter(
        (f) => f.ownerProfileId !== '' && f.ownerProfileId !== activeProfile.id && f.isPublic
      ),
    [folders, activeProfile.id]
  );
  const builtinFolders = useMemo(
    () => folders.filter((f) => f.ownerProfileId === ''),
    [folders]
  );

  const activeFolderObj = useMemo(
    () => folders.find((f) => f.id === selectedFolderId) || null,
    [folders, selectedFolderId]
  );

  const isOwnerOfSelectedFolder =
    activeFolderObj !== null && activeFolderObj.ownerProfileId === activeProfile.id;

  const ownerNameOf = (profileId: string) =>
    profiles.find((p) => p.id === profileId)?.name || 'Family';

  const activeSsFolderId = activeProfile.screensaverFolder || '';
  const activeSsFolderObj = folders.find(
    (f) => f.id === activeSsFolderId || f.name.toLowerCase() === activeSsFolderId.toLowerCase()
  );

  // Reset folder selection if it no longer exists (e.g. after switching profile or deleting folder)
  useEffect(() => {
    if (selectedFolderId && !folders.some((f) => f.id === selectedFolderId)) {
      setSelectedFolderId('');
    }
    setSelectedPhotoIds(new Set());
    setSelectMode(false);
  }, [activeProfile.id, folders, selectedFolderId]);

  const isOwnedPhoto = (p: PhotoItem) =>
    p.profileId === activeProfile.id ||
    (Boolean(p.uploadedBy) &&
      p.uploadedBy!.trim().toLowerCase() === activeProfile.name.trim().toLowerCase());

  const filteredPhotos = useMemo(() => {
    let list: PhotoItem[];
    if (!selectedFolderId) {
      // Personal view: all photos owned by activeProfile (plus built-ins if user has none yet)
      const mine = photos.filter((p) => isOwnedPhoto(p));
      list = mine.length > 0 ? [...mine] : photos.filter((p) => !p.profileId);
    } else if (activeFolderObj) {
      list = photos.filter(
        (p) =>
          (p.folderIds || []).includes(activeFolderObj.id) ||
          (p.folder && p.folder.toLowerCase() === activeFolderObj.name.toLowerCase() && (p.profileId === activeFolderObj.ownerProfileId || !activeFolderObj.ownerProfileId))
      );
    } else {
      list = [...photos];
    }

    if (shuffleSeed === 0) return list;
    let s = shuffleSeed;
    for (let i = list.length - 1; i > 0; i--) {
      s = (s * 1664525 + 1013904223) % 4294967296;
      const j = s % (i + 1);
      [list[i], list[j]] = [list[j], list[i]];
    }
    return list;
  }, [photos, selectedFolderId, activeFolderObj, activeProfile.id, shuffleSeed]);

  const handleCreateFolder = async () => {
    const trimmed = newFolderName.trim();
    if (!trimmed) return;
    const created = await onSaveFolder({
      id: `folder-${Date.now()}`,
      name: trimmed,
      ownerProfileId: activeProfile.id,
      isPublic: newFolderPublic,
      collageEnabled: newFolderCollage,
    });
    setSelectedFolderId(created.id);
    setUploadTargetFolderIds([created.id]);
    setNewFolderName('');
    setNewFolderPublic(false);
    setNewFolderCollage(false);
    setAddingFolder(false);
  };

  const handleFiles = async (files: FileList | null) => {
    if (!files || files.length === 0) return;
    setUploading(true);
    try {
      const targetIds = Array.from(
        new Set(
          [
            ...(isOwnerOfSelectedFolder && activeFolderObj ? [activeFolderObj.id] : []),
            ...uploadTargetFolderIds,
          ].filter(Boolean)
        )
      );
      const firstFolderName =
        targetIds.length > 0
          ? myFolders.find((f) => f.id === targetIds[0])?.name || ''
          : '';
      await onUpload(files, {
        caption,
        location,
        folder: firstFolderName,
        folderIds: targetIds,
        uploadedBy: activeProfile.name,
        profileId: activeProfile.id,
        includeInScreensaver: true,
      });
      setCaption('');
      setLocation('');
    } finally {
      setUploading(false);
      if (inputRef.current) inputRef.current.value = '';
    }
  };

  const togglePhotoSelection = (id: string) => {
    setSelectedPhotoIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  const togglePhotoInFolder = async (photo: PhotoItem, folderId: string) => {
    const currentIds = Array.from(new Set(photo.folderIds || []));
    const hasIt = currentIds.includes(folderId);
    const nextIds = hasIt
      ? currentIds.filter((id) => id !== folderId)
      : Array.from(new Set([...currentIds, folderId]));
    const primaryName = nextIds[0]
      ? folders.find((f) => f.id === nextIds[0])?.name || ''
      : '';
    await onUpdatePhoto({
      ...photo,
      folderIds: nextIds,
      folder: primaryName,
    });
  };

  // Desktop pointer drag box-select on the photo grid
  const handleGridPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    // Only start marquee drag on primary mouse button and not on buttons/inputs
    if (e.button !== 0 || e.pointerType === 'touch') return;
    const tag = (e.target as HTMLElement).closest('button, input, select, label');
    if (tag) return;
    const rect = gridRef.current?.getBoundingClientRect();
    if (!rect) return;
    setDragBox({
      startX: e.clientX - rect.left,
      startY: e.clientY - rect.top,
      curX: e.clientX - rect.left,
      curY: e.clientY - rect.top,
    });
  };

  const handleGridPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (!dragBox || !gridRef.current) return;
    const rect = gridRef.current.getBoundingClientRect();
    const curX = e.clientX - rect.left;
    const curY = e.clientY - rect.top;
    setDragBox((prev) => (prev ? { ...prev, curX, curY } : null));

    const dx = Math.abs(curX - dragBox.startX);
    const dy = Math.abs(curY - dragBox.startY);
    if (dx > 12 || dy > 12) {
      if (!selectMode) setSelectMode(true);
      const boxLeft = Math.min(dragBox.startX, curX) + rect.left;
      const boxRight = Math.max(dragBox.startX, curX) + rect.left;
      const boxTop = Math.min(dragBox.startY, curY) + rect.top;
      const boxBottom = Math.max(dragBox.startY, curY) + rect.top;

      const hit = new Set<string>();
      filteredPhotos.forEach((p) => {
        if (!isOwnedPhoto(p)) return;
        const el = cardRefs.current[p.id];
        if (!el) return;
        const r = el.getBoundingClientRect();
        const intersects =
          r.left < boxRight && r.right > boxLeft && r.top < boxBottom && r.bottom > boxTop;
        if (intersects) hit.add(p.id);
      });
      setSelectedPhotoIds(hit);
    }
  };

  const handleGridPointerUp = () => {
    if (dragBox) setDragBox(null);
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

  const selectableOwnedPhotos = filteredPhotos.filter((p) => isOwnedPhoto(p));

  const isViewingActiveSs =
    (!selectedFolderId && !activeSsFolderId) ||
    (selectedFolderId !== '' &&
      (activeSsFolderId === selectedFolderId ||
        (activeFolderObj && activeSsFolderId.toLowerCase() === activeFolderObj.name.toLowerCase())));

  return (
    <div className="space-y-5">
      {/* Folders Strip + Ownership + Public & Collage Controls */}
      <div className="glass-panel rounded-3xl p-5 space-y-4">
        <div className="flex items-center justify-between gap-3">
          <div>
            <h2 className="font-semibold text-base flex items-center gap-2">
              <Folder className="w-4 h-4 text-white/85" />
              {activeProfile.name}&apos;s Photos
            </h2>
            <p className="text-xs text-white/55 mt-0.5">
              Active Screensaver:{' '}
              <span className="text-white font-medium">
                {activeSsFolderObj ? activeSsFolderObj.name : activeSsFolderId || 'My Photos'}
              </span>
              {(activeSsFolderObj?.collageEnabled || (!activeSsFolderId && activeProfile.screensaverCollage)) && (
                <span className="ml-1.5 px-1.5 py-0.5 rounded-full bg-sky-400/20 text-sky-300 text-[10px] font-medium">
                  Collage
                </span>
              )}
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
              onClick={() => {
                setSelectMode((v) => !v);
                setSelectedPhotoIds(new Set());
              }}
              className={`px-3 py-1.5 rounded-full text-xs font-medium flex items-center gap-1.5 transition border ${
                selectMode
                  ? 'bg-white text-slate-950 border-white'
                  : 'glass-pill hover:bg-white/15 border-white/15'
              }`}
              title="Box-select & organize multiple photos"
            >
              <CheckSquare className="w-3.5 h-3.5" />
              {selectMode ? 'Done' : 'Select'}
            </button>
            <button
              onClick={() => setAddingFolder(!addingFolder)}
              className="px-3 py-1.5 rounded-full glass-pill text-xs font-medium flex items-center gap-1.5 hover:bg-white/15 transition"
            >
              <FolderPlus className="w-3.5 h-3.5" /> New
            </button>
          </div>
        </div>

        {/* Create New Folder Inline Form */}
        {addingFolder && (
          <div className="p-3.5 rounded-2xl bg-white/[0.04] border border-white/10 space-y-3">
            <div className="flex gap-2">
              <input
                className="glass-input flex-1 rounded-2xl px-3.5 py-2 text-sm"
                placeholder="Folder name (e.g. Japan Trip, Family)"
                value={newFolderName}
                onChange={(e) => setNewFolderName(e.target.value)}
                onKeyDown={(e) => e.key === 'Enter' && handleCreateFolder()}
              />
              <button
                onClick={handleCreateFolder}
                className="px-4 py-2 rounded-2xl bg-white text-slate-950 font-semibold text-xs"
              >
                Create
              </button>
            </div>
            <div className="flex flex-wrap items-center gap-3 text-xs">
              <label className="flex items-center gap-1.5 cursor-pointer text-white/80">
                <input
                  type="checkbox"
                  checked={newFolderPublic}
                  onChange={(e) => setNewFolderPublic(e.target.checked)}
                  className="rounded"
                />
                <Globe className="w-3.5 h-3.5 text-sky-300" />
                Public to family (view &amp; use as screensaver)
              </label>
              <label className="flex items-center gap-1.5 cursor-pointer text-white/80">
                <input
                  type="checkbox"
                  checked={newFolderCollage}
                  onChange={(e) => setNewFolderCollage(e.target.checked)}
                  className="rounded"
                />
                <LayoutGrid className="w-3.5 h-3.5 text-violet-300" />
                Collage screensaver
              </label>
            </div>
          </div>
        )}

        {/* Folder Chips: Personal + My Folders + Family Public + Landscapes */}
        <div className="flex gap-2 overflow-x-auto pb-1">
          <button
            onClick={() => setSelectedFolderId('')}
            className={`px-3.5 py-1.5 rounded-full text-xs font-medium border whitespace-nowrap transition flex items-center gap-1.5 ${
              selectedFolderId === ''
                ? 'bg-white text-slate-950 border-white'
                : 'bg-white/[0.05] text-white/75 border-white/10 hover:bg-white/10'
            }`}
          >
            <User className="w-3 h-3" />
            My Photos
            {!activeSsFolderId && <Sparkles className="w-3 h-3" />}
          </button>

          {myFolders.map((folder) => {
            const isSelected = selectedFolderId === folder.id;
            const isSs =
              activeSsFolderId === folder.id ||
              activeSsFolderId.toLowerCase() === folder.name.toLowerCase();
            return (
              <button
                key={folder.id}
                onClick={() => setSelectedFolderId(folder.id)}
                className={`px-3.5 py-1.5 rounded-full text-xs font-medium border whitespace-nowrap transition flex items-center gap-1.5 ${
                  isSelected
                    ? 'bg-white text-slate-950 border-white'
                    : 'bg-white/[0.05] text-white/75 border-white/10 hover:bg-white/10'
                }`}
              >
                {folder.isPublic ? (
                  <Globe className="w-3 h-3 text-sky-400" />
                ) : (
                  <Lock className="w-3 h-3 opacity-70" />
                )}
                {folder.name}
                {folder.collageEnabled && <LayoutGrid className="w-3 h-3 opacity-70" />}
                {isSs && <Sparkles className="w-3 h-3" />}
              </button>
            );
          })}

          {familyPublicFolders.map((folder) => {
            const isSelected = selectedFolderId === folder.id;
            const isSs = activeSsFolderId === folder.id;
            return (
              <button
                key={folder.id}
                onClick={() => setSelectedFolderId(folder.id)}
                className={`px-3.5 py-1.5 rounded-full text-xs font-medium border whitespace-nowrap transition flex items-center gap-1.5 ${
                  isSelected
                    ? 'bg-sky-300 text-slate-950 border-sky-200'
                    : 'bg-sky-500/10 text-sky-200 border-sky-400/25 hover:bg-sky-500/20'
                }`}
              >
                <Globe className="w-3 h-3" />
                {folder.name}
                <span className="text-[10px] opacity-75">· {ownerNameOf(folder.ownerProfileId)}</span>
                {isSs && <Sparkles className="w-3 h-3" />}
              </button>
            );
          })}

          {builtinFolders.map((folder) => {
            const isSelected = selectedFolderId === folder.id;
            const isSs =
              activeSsFolderId === folder.id ||
              activeSsFolderId.toLowerCase() === folder.name.toLowerCase();
            return (
              <button
                key={folder.id}
                onClick={() => setSelectedFolderId(folder.id)}
                className={`px-3.5 py-1.5 rounded-full text-xs font-medium border whitespace-nowrap transition flex items-center gap-1.5 ${
                  isSelected
                    ? 'bg-white text-slate-950 border-white'
                    : 'bg-white/[0.04] text-white/60 border-white/10 hover:bg-white/10'
                }`}
              >
                <Folder className="w-3 h-3" />
                {folder.name}
                {isSs && <Sparkles className="w-3 h-3" />}
              </button>
            );
          })}
        </div>

        {/* Selected Folder Settings Bar (Screensaver, Public toggle, Collage toggle, Delete) */}
        <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-white/10">
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-xs text-white/60">
              {activeFolderObj
                ? `${activeFolderObj.name} (${filteredPhotos.length})`
                : `My Photos (${filteredPhotos.length})`}
            </span>

            {/* Owner-only folder toggles: Public & Collage */}
            {isOwnerOfSelectedFolder && activeFolderObj && (
              <>
                <button
                  onClick={() =>
                    onSaveFolder({ ...activeFolderObj, isPublic: !activeFolderObj.isPublic })
                  }
                  className={`px-2.5 py-1 rounded-full text-[11px] font-medium border flex items-center gap-1 transition ${
                    activeFolderObj.isPublic
                      ? 'bg-sky-500/20 text-sky-200 border-sky-400/40'
                      : 'bg-white/[0.05] text-white/65 border-white/12 hover:bg-white/10'
                  }`}
                  title="Allow family profiles to view & use this folder as their screensaver"
                >
                  {activeFolderObj.isPublic ? (
                    <>
                      <Globe className="w-3 h-3" /> Public
                    </>
                  ) : (
                    <>
                      <Lock className="w-3 h-3" /> Private
                    </>
                  )}
                </button>

                <button
                  onClick={() =>
                    onSaveFolder({
                      ...activeFolderObj,
                      collageEnabled: !activeFolderObj.collageEnabled,
                    })
                  }
                  className={`px-2.5 py-1 rounded-full text-[11px] font-medium border flex items-center gap-1 transition ${
                    activeFolderObj.collageEnabled
                      ? 'bg-violet-500/25 text-violet-200 border-violet-400/40'
                      : 'bg-white/[0.05] text-white/65 border-white/12 hover:bg-white/10'
                  }`}
                  title="Display multiple photos of varying dimensions in a MacBook-style collage (hides text & location)"
                >
                  <LayoutGrid className="w-3 h-3" />
                  {activeFolderObj.collageEnabled ? 'Collage ON' : 'Collage'}
                </button>

                <button
                  onClick={() => {
                    if (window.confirm(`Delete folder "${activeFolderObj.name}"? Photos remain in My Photos.`)) {
                      void onDeleteFolder(activeFolderObj.id);
                    }
                  }}
                  className="p-1 rounded-full bg-white/[0.05] hover:bg-rose-500/25 text-white/60 hover:text-rose-200 border border-white/10 transition"
                  title="Delete folder"
                >
                  <Trash2 className="w-3 h-3" />
                </button>
              </>
            )}

            {/* Collage toggle for Personal (My Photos) view */}
            {!selectedFolderId && (
              <button
                onClick={() => onTogglePersonalCollage(!activeProfile.screensaverCollage)}
                className={`px-2.5 py-1 rounded-full text-[11px] font-medium border flex items-center gap-1 transition ${
                  activeProfile.screensaverCollage
                    ? 'bg-violet-500/25 text-violet-200 border-violet-400/40'
                    : 'bg-white/[0.05] text-white/65 border-white/12 hover:bg-white/10'
                }`}
                title="Display multiple photos in a MacBook-style collage (hides text & location)"
              >
                <LayoutGrid className="w-3 h-3" />
                {activeProfile.screensaverCollage ? 'Collage ON' : 'Collage'}
              </button>
            )}
          </div>

          <button
            onClick={() => onSetScreensaverFolder(selectedFolderId)}
            className={`px-3.5 py-1.5 rounded-full text-xs font-medium flex items-center gap-1.5 transition ${
              isViewingActiveSs
                ? 'bg-white/15 text-white border border-white/30'
                : 'bg-white text-slate-950 hover:bg-white/90'
            }`}
          >
            {isViewingActiveSs ? (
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

        {(activeFolderObj?.collageEnabled || (!selectedFolderId && activeProfile.screensaverCollage)) && (
          <div className="text-[11px] text-violet-200/80 bg-violet-500/10 border border-violet-400/20 rounded-2xl px-3.5 py-2">
            Collage Mode enabled: multiple portrait &amp; landscape photos will display together on your TV screensaver, with caption text &amp; location automatically hidden.
          </div>
        )}
      </div>

      {/* Upload Dropzone (always tagged to activeProfile, appears in Personal + chosen folder(s)) */}
      <div className="glass-panel rounded-3xl p-5 space-y-3.5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h3 className="font-semibold text-sm flex items-center gap-2">
            <Upload className="w-4 h-4 text-white/85" />
            Upload to {activeProfile.name}&apos;s Library
          </h3>
          <span className="text-[11px] text-white/50">
            Private by default · Saved to My Photos
            {isOwnerOfSelectedFolder && activeFolderObj ? ` & "${activeFolderObj.name}"` : ''}
          </span>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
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
        </div>

        {/* Optional multi-folder tags on upload */}
        {myFolders.length > 0 && (
          <div className="flex flex-wrap items-center gap-1.5">
            <span className="text-[11px] text-white/50 mr-1">Also add to:</span>
            {myFolders.map((f) => {
              const checked =
                uploadTargetFolderIds.includes(f.id) ||
                (isOwnerOfSelectedFolder && activeFolderObj?.id === f.id);
              return (
                <button
                  key={f.id}
                  type="button"
                  onClick={() =>
                    setUploadTargetFolderIds((prev) =>
                      prev.includes(f.id) ? prev.filter((id) => id !== f.id) : [...prev, f.id]
                    )
                  }
                  className={`px-2.5 py-1 rounded-full text-[11px] font-medium border transition flex items-center gap-1 ${
                    checked
                      ? 'bg-white text-slate-950 border-white'
                      : 'bg-white/[0.05] text-white/70 border-white/10 hover:bg-white/10'
                  }`}
                >
                  {checked && <Check className="w-3 h-3" />}
                  {f.name}
                </button>
              );
            })}
          </div>
        )}

        <div
          onClick={() => inputRef.current?.click()}
          onDragOver={(e) => e.preventDefault()}
          onDrop={(e) => {
            e.preventDefault();
            handleFiles(e.dataTransfer.files);
          }}
          className="border border-dashed border-white/25 hover:border-white/60 rounded-2xl p-5 text-center cursor-pointer transition bg-white/[0.02] hover:bg-white/[0.05]"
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
            {uploading ? 'Uploading to TV…' : 'Choose or drop portrait & landscape photos'}
          </p>
          <p className="text-[11px] text-white/45 mt-0.5">
            Tagged to {activeProfile.name} · Supports portrait photos &amp; EXIF GPS
          </p>
        </div>
      </div>

      {/* Box-Select / Mass Organize Toolbar */}
      {selectMode && (
        <div className="glass-panel rounded-2xl px-4 py-3 flex flex-wrap items-center justify-between gap-2 border border-sky-400/35 bg-sky-950/30 sticky top-[72px] z-20 backdrop-blur-2xl">
          <div className="flex items-center gap-2.5 text-xs">
            <span className="font-semibold text-white">
              {selectedPhotoIds.size} selected
            </span>
            <button
              onClick={() =>
                setSelectedPhotoIds(new Set(selectableOwnedPhotos.map((p) => p.id)))
              }
              className="text-sky-300 hover:underline"
            >
              Select all ({selectableOwnedPhotos.length})
            </button>
            {selectedPhotoIds.size > 0 && (
              <button
                onClick={() => setSelectedPhotoIds(new Set())}
                className="text-white/60 hover:text-white"
              >
                Clear
              </button>
            )}
          </div>
          <div className="flex items-center gap-2">
            <button
              disabled={selectedPhotoIds.size === 0 || myFolders.length === 0}
              onClick={() => {
                setBatchTargetFolders(new Set());
                setBatchModalOpen(true);
              }}
              className="px-3.5 py-1.5 rounded-full bg-white text-slate-950 font-semibold text-xs flex items-center gap-1.5 disabled:opacity-40"
            >
              <FolderInput className="w-3.5 h-3.5" /> Add to Folders
            </button>
            {isOwnerOfSelectedFolder && activeFolderObj && selectedPhotoIds.size > 0 && (
              <button
                onClick={async () => {
                  await onBatchFolders({
                    photoIds: Array.from(selectedPhotoIds),
                    removeFolderIds: [activeFolderObj.id],
                  });
                  setSelectedPhotoIds(new Set());
                }}
                className="px-3 py-1.5 rounded-full bg-rose-500/20 text-rose-200 border border-rose-400/30 font-medium text-xs flex items-center gap-1.5"
              >
                <FolderMinus className="w-3.5 h-3.5" /> Remove here
              </button>
            )}
          </div>
        </div>
      )}

      {/* Photo Grid with Desktop Drag Box-Select */}
      <div
        ref={gridRef}
        onPointerDown={handleGridPointerDown}
        onPointerMove={handleGridPointerMove}
        onPointerUp={handleGridPointerUp}
        onPointerLeave={handleGridPointerUp}
        className={`relative select-none grid gap-4 ${
          selectMode ? 'grid-cols-2 sm:grid-cols-3' : 'grid-cols-1 sm:grid-cols-2'
        }`}
      >
        {/* Visual Marquee Selection Box */}
        {dragBox && (Math.abs(dragBox.curX - dragBox.startX) > 10 || Math.abs(dragBox.curY - dragBox.startY) > 10) && (
          <div
            className="absolute z-30 pointer-events-none border-2 border-sky-400 bg-sky-400/15 rounded-lg"
            style={{
              left: Math.min(dragBox.startX, dragBox.curX),
              top: Math.min(dragBox.startY, dragBox.curY),
              width: Math.abs(dragBox.curX - dragBox.startX),
              height: Math.abs(dragBox.curY - dragBox.startY),
            }}
          />
        )}

        {filteredPhotos.map((photo) => {
          const isOwned = isOwnedPhoto(photo);
          const isWallpaper = activeProfile.wallpaperPhotoId === photo.id;
          const isEditing = editingId === photo.id;
          const isSelected = selectedPhotoIds.has(photo.id);
          const isPortrait = Boolean(photo.height && photo.width && photo.height > photo.width);
          const primaryLocation = photo.location || photo.caption || 'No location';
          const uploader = photo.uploadedBy || 'Built-in';
          const photoFolderIds = Array.from(new Set(photo.folderIds || []));

          if (selectMode) {
            return (
              <div
                key={photo.id}
                ref={(el) => {
                  cardRefs.current[photo.id] = el;
                }}
                onClick={() => isOwned && togglePhotoSelection(photo.id)}
                className={`relative rounded-2xl overflow-hidden aspect-square bg-slate-900 border-2 transition cursor-pointer ${
                  isSelected
                    ? 'border-sky-400 ring-2 ring-sky-400/40 scale-[0.98]'
                    : 'border-white/10 hover:border-white/30'
                } ${!isOwned ? 'opacity-50 cursor-not-allowed' : ''}`}
              >
                <img
                  src={photo.url}
                  alt={primaryLocation}
                  className="w-full h-full object-cover pointer-events-none"
                />
                <div className="absolute top-2.5 left-2.5">
                  {isOwned ? (
                    isSelected ? (
                      <div className="w-6 h-6 rounded-full bg-sky-400 text-slate-950 flex items-center justify-center shadow">
                        <Check className="w-4 h-4 stroke-[3]" />
                      </div>
                    ) : (
                      <div className="w-6 h-6 rounded-full bg-black/55 border border-white/40 flex items-center justify-center">
                        <Square className="w-3.5 h-3.5 text-white/70 opacity-0" />
                      </div>
                    )
                  ) : (
                    <span className="px-2 py-0.5 rounded-full bg-black/70 text-[10px] text-white/80">
                      Read-only
                    </span>
                  )}
                </div>
                {photoFolderIds.length > 0 && (
                  <div className="absolute bottom-2 inset-x-2 flex flex-wrap gap-1">
                    {photoFolderIds.slice(0, 2).map((fid) => {
                      const fname = folders.find((f) => f.id === fid)?.name;
                      if (!fname) return null;
                      return (
                        <span
                          key={fid}
                          className="px-2 py-0.5 rounded-full text-[10px] bg-black/70 backdrop-blur-md text-white/90 truncate max-w-[90px]"
                        >
                          {fname}
                        </span>
                      );
                    })}
                    {photoFolderIds.length > 2 && (
                      <span className="px-1.5 py-0.5 rounded-full text-[10px] bg-black/70 text-white/80">
                        +{photoFolderIds.length - 2}
                      </span>
                    )}
                  </div>
                )}
              </div>
            );
          }

          return (
            <div
              key={photo.id}
              ref={(el) => {
                cardRefs.current[photo.id] = el;
              }}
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
                <div className="absolute top-3 right-3 flex items-center gap-1.5">
                  {isPortrait && (
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-medium bg-black/65 backdrop-blur-md text-white/90 border border-white/15">
                      Portrait
                    </span>
                  )}
                  {!isOwned && photo.profileId && (
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-medium bg-sky-500/80 text-slate-950">
                      Shared by {uploader}
                    </span>
                  )}
                </div>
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
                      {uploader}
                      {photo.uploadedAt && photo.uploadedAt !== 'Built-in'
                        ? ` · ${photo.uploadedAt}`
                        : ''}
                    </span>
                  </div>
                </div>

                {/* Inline Multi-Folder Checklist (fixes old broken <select>, supports multiple folders, deduplicated!) */}
                {folderMenuPhotoId === photo.id && isOwned && (
                  <div className="p-3 rounded-2xl bg-white/[0.05] border border-white/12 space-y-2">
                    <div className="flex items-center justify-between">
                      <span className="text-[11px] font-medium text-white/70">
                        Assign to folders (no duplicates)
                      </span>
                      <button
                        onClick={() => setFolderMenuPhotoId(null)}
                        className="text-white/50 hover:text-white"
                      >
                        <X className="w-3.5 h-3.5" />
                      </button>
                    </div>
                    {myFolders.length === 0 ? (
                      <p className="text-[11px] text-white/45">
                        Create a folder above to organize this photo.
                      </p>
                    ) : (
                      <div className="flex flex-wrap gap-1.5">
                        {myFolders.map((f) => {
                          const inFolder = photoFolderIds.includes(f.id);
                          return (
                            <button
                              key={f.id}
                              type="button"
                              onClick={() => void togglePhotoInFolder(photo, f.id)}
                              className={`px-2.5 py-1 rounded-full text-[11px] font-medium border transition flex items-center gap-1 ${
                                inFolder
                                  ? 'bg-white text-slate-950 border-white'
                                  : 'bg-white/[0.05] text-white/75 border-white/12 hover:bg-white/10'
                              }`}
                            >
                              {inFolder && <Check className="w-3 h-3" />}
                              {f.name}
                            </button>
                          );
                        })}
                      </div>
                    )}
                  </div>
                )}

                {/* Inline Edit Panel */}
                {isEditing && isOwned && (
                  <div className="space-y-2.5 pt-2 border-t border-white/10">
                    <div>
                      <label className="text-[11px] text-white/55 block mb-1">Photo Name</label>
                      <input
                        className="glass-input w-full rounded-2xl px-3 py-2 text-sm"
                        placeholder="Give this photo a name…"
                        value={editName}
                        onChange={(e) => setEditName(e.target.value)}
                        onBlur={() => {
                          if (editName.trim() !== (photo.caption || '').trim()) {
                            void onUpdatePhoto({ ...photo, caption: editName.trim() });
                          }
                        }}
                        onKeyDown={(e) => {
                          if (e.key === 'Enter') {
                            e.preventDefault();
                            void onUpdatePhoto({ ...photo, caption: editName.trim() });
                          }
                        }}
                      />
                    </div>
                    <div>
                      <label className="text-[11px] text-white/55 block mb-1">Location Picker</label>
                      <LocationPickerInput
                        value={editLocation}
                        placeholder="Search location or GPS…"
                        onChangeText={setEditLocation}
                        onSelect={(loc) => {
                          setEditLocation(loc);
                          if (loc !== (photo.location || '')) {
                            void onUpdatePhoto({ ...photo, location: loc });
                          }
                        }}
                      />
                    </div>
                  </div>
                )}

                {/* Action Row */}
                <div className="flex items-center gap-2">
                  {isOwned ? (
                    <button
                      onClick={() =>
                        setFolderMenuPhotoId(folderMenuPhotoId === photo.id ? null : photo.id)
                      }
                      className={`px-2.5 py-1.5 rounded-xl text-xs font-medium border flex items-center gap-1.5 flex-1 min-w-0 justify-center transition ${
                        folderMenuPhotoId === photo.id
                          ? 'bg-white text-slate-950 border-white'
                          : 'bg-white/[0.06] hover:bg-white/15 border-white/10 text-white/85'
                      }`}
                    >
                      <Folder className="w-3.5 h-3.5 shrink-0" />
                      <span className="truncate">
                        {photoFolderIds.length === 0
                          ? 'Add to Folder'
                          : photoFolderIds.length === 1
                            ? folders.find((f) => f.id === photoFolderIds[0])?.name || '1 Folder'
                            : `${photoFolderIds.length} Folders`}
                      </span>
                    </button>
                  ) : (
                    <span className="text-[11px] text-white/45 flex-1 truncate">
                      {activeFolderObj?.name || 'Shared'}
                    </span>
                  )}

                  {isOwned && (
                    <button
                      onClick={() => openEditor(photo)}
                      className={`p-1.5 rounded-xl border transition ${
                        isEditing
                          ? 'bg-white text-slate-950 border-white'
                          : 'bg-white/10 hover:bg-white/20 border-white/10 text-white/80'
                      }`}
                      title="Edit name & location"
                    >
                      {isEditing ? <X className="w-3.5 h-3.5" /> : <Pencil className="w-3.5 h-3.5" />}
                    </button>
                  )}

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

                  {(isOwned || photo.id.startsWith('builtin-')) && (
                    <button
                      onClick={() => onDelete(photo.id)}
                      className="p-1.5 rounded-xl bg-white/5 hover:bg-rose-500/25 border border-white/10 text-white/70 hover:text-rose-200 transition shrink-0"
                      title={
                        photo.id.startsWith('builtin-')
                          ? 'Hide default landscape'
                          : 'Delete photo'
                      }
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  )}
                </div>
              </div>
            </div>
          );
        })}
      </div>

      {/* Mass Add-to-Folders Modal (supports adding to multiple folders at once, deduplicated) */}
      {batchModalOpen && (
        <div
          className="fixed inset-0 z-50 bg-black/75 backdrop-blur-md flex items-center justify-center p-4"
          onClick={() => setBatchModalOpen(false)}
        >
          <div
            className="glass-panel rounded-3xl p-6 w-full max-w-sm space-y-4 border border-white/15 bg-[#0b101d]"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <h3 className="font-semibold text-base">
                Add {selectedPhotoIds.size} photo{selectedPhotoIds.size > 1 ? 's' : ''} to folders
              </h3>
              <button
                onClick={() => setBatchModalOpen(false)}
                className="text-white/60 hover:text-white"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            <p className="text-xs text-white/55">
              Select one or more folders. Existing copies in a folder are automatically skipped (no duplicates).
            </p>
            <div className="space-y-2 max-h-60 overflow-y-auto">
              {myFolders.map((f) => {
                const checked = batchTargetFolders.has(f.id);
                return (
                  <button
                    key={f.id}
                    type="button"
                    onClick={() =>
                      setBatchTargetFolders((prev) => {
                        const next = new Set(prev);
                        if (next.has(f.id)) next.delete(f.id);
                        else next.add(f.id);
                        return next;
                      })
                    }
                    className={`w-full px-3.5 py-2.5 rounded-2xl border text-left text-sm flex items-center justify-between transition ${
                      checked
                        ? 'bg-white text-slate-950 border-white font-medium'
                        : 'bg-white/[0.05] text-white/85 border-white/10 hover:bg-white/10'
                    }`}
                  >
                    <span className="flex items-center gap-2 truncate">
                      {f.isPublic ? <Globe className="w-3.5 h-3.5" /> : <Folder className="w-3.5 h-3.5" />}
                      {f.name}
                    </span>
                    {checked && <Check className="w-4 h-4 shrink-0" />}
                  </button>
                );
              })}
            </div>
            <div className="flex justify-end gap-2 pt-2">
              <button
                onClick={() => setBatchModalOpen(false)}
                className="px-4 py-2 rounded-full glass-pill text-xs font-medium"
              >
                Cancel
              </button>
              <button
                disabled={batchTargetFolders.size === 0}
                onClick={async () => {
                  await onBatchFolders({
                    photoIds: Array.from(selectedPhotoIds),
                    addFolderIds: Array.from(batchTargetFolders),
                  });
                  setBatchModalOpen(false);
                  setSelectedPhotoIds(new Set());
                  setSelectMode(false);
                }}
                className="px-4 py-2 rounded-full bg-white text-slate-950 font-semibold text-xs disabled:opacity-40"
              >
                Add to {batchTargetFolders.size || ''} Folder{batchTargetFolders.size === 1 ? '' : 's'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
