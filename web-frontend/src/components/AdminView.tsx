import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Shield,
  Images,
  Folder,
  Users,
  Monitor,
  ArrowLeft,
  RefreshCw,
  Search,
  Check,
  X,
  Trash2,
  Globe,
  Lock,
  LayoutGrid,
  List,
  FolderInput,
  FolderMinus,
  FolderPlus,
  UserCheck,
  MapPin,
  Pencil,
  Wifi,
  Plus,
  Sparkles,
  Tv,
  AlertTriangle,
} from 'lucide-react';
import { tvApi, type AdminFullState } from '../api/client';
import type { PhotoFolder, PhotoItem, UserProfile } from '../types';

type AdminSection = 'photos' | 'folders' | 'profiles' | 'system';

interface Props {
  onClose: () => void;
  onChanged?: () => Promise<void>;
}

interface DragBox {
  startX: number;
  startY: number;
  curX: number;
  curY: number;
}

export const AdminView: React.FC<Props> = ({ onClose, onChanged }) => {
  const [adminState, setAdminState] = useState<AdminFullState | null>(null);
  const [section, setSection] = useState<AdminSection>('photos');
  const [toast, setToast] = useState('');
  const [loading, setLoading] = useState(false);

  // Photos section filters & view mode
  const [searchQuery, setSearchQuery] = useState('');
  const [ownerFilter, setOwnerFilter] = useState<string>('ALL'); // ALL | UNASSIGNED | <profileId>
  const [folderFilter, setFolderFilter] = useState<string>('ALL'); // ALL | NONE | <folderId>
  const [orientFilter, setOrientFilter] = useState<'ALL' | 'PORTRAIT' | 'LANDSCAPE'>('ALL');
  const [viewMode, setViewMode] = useState<'grid' | 'table'>('grid');

  // Bulk selection & drag marquee
  const [selectedIds, setSelectedIds] = useState<Set<string>>(new Set());
  const [dragBox, setDragBox] = useState<DragBox | null>(null);
  const gridRef = useRef<HTMLDivElement>(null);
  const cardRefs = useRef<Record<string, HTMLDivElement | null>>({});

  // Bulk modals
  const [bulkOwnerId, setBulkOwnerId] = useState('');
  const [bulkFolderModal, setBulkFolderModal] = useState<'add' | 'remove' | null>(null);
  const [bulkFolderTargets, setBulkFolderTargets] = useState<Set<string>>(new Set());
  const [bulkLocationModal, setBulkLocationModal] = useState(false);
  const [bulkLocationValue, setBulkLocationValue] = useState('');

  // Single photo metadata editor modal
  const [editingPhoto, setEditingPhoto] = useState<PhotoItem | null>(null);

  // New Folder form
  const [newFolderName, setNewFolderName] = useState('');
  const [newFolderOwner, setNewFolderOwner] = useState('');
  const [newFolderPublic, setNewFolderPublic] = useState(false);
  const [newFolderCollage, setNewFolderCollage] = useState(false);

  // Profiles & IP management
  const [newIpInputs, setNewIpInputs] = useState<Record<string, string>>({});
  const [newProfileName, setNewProfileName] = useState('');

  // Inputs rename drafts
  const [inputDrafts, setInputDrafts] = useState<Record<string, string>>({});

  const notify = (msg: string) => {
    setToast(msg);
    setTimeout(() => setToast(''), 2800);
  };

  const loadAdmin = useCallback(async () => {
    setLoading(true);
    try {
      const data = await tvApi.getAdminState();
      setAdminState(data);
      if (!newFolderOwner && data.profiles[0]) {
        setNewFolderOwner(data.profiles[0].id);
      }
      const drafts: Record<string, string> = {};
      data.inputs.forEach((inp) => {
        drafts[inp.id] = inp.customLabel || '';
      });
      setInputDrafts(drafts);
    } finally {
      setLoading(false);
    }
  }, [newFolderOwner]);

  useEffect(() => {
    void loadAdmin();
  }, [loadAdmin]);

  const syncAfterMutation = async (message: string) => {
    await loadAdmin();
    if (onChanged) await onChanged();
    notify(message);
  };

  const profiles = adminState?.profiles || [];
  const photos = adminState?.photos || [];
  const folders = adminState?.folders || [];
  const isDemo = adminState?.isDemoMode ?? false;

  const profileName = (id: string) => {
    if (!id) return 'Built-in / Shared';
    return profiles.find((p) => p.id === id)?.name || id;
  };

  const folderName = (id: string) => folders.find((f) => f.id === id)?.name || id;

  const filteredPhotos = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return photos.filter((p) => {
      if (ownerFilter === 'UNASSIGNED' && p.profileId) return false;
      if (ownerFilter !== 'ALL' && ownerFilter !== 'UNASSIGNED' && p.profileId !== ownerFilter) {
        return false;
      }
      const fids = p.folderIds || [];
      if (folderFilter === 'NONE' && fids.length > 0) return false;
      if (folderFilter !== 'ALL' && folderFilter !== 'NONE' && !fids.includes(folderFilter)) {
        return false;
      }
      const isPortrait = Boolean(p.height && p.width && p.height > p.width);
      if (orientFilter === 'PORTRAIT' && !isPortrait) return false;
      if (orientFilter === 'LANDSCAPE' && isPortrait) return false;
      if (q) {
        const hay = `${p.caption} ${p.location} ${p.filename} ${p.uploadedBy} ${profileName(p.profileId)}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
  }, [photos, ownerFilter, folderFilter, orientFilter, searchQuery, profiles]);

  const toggleSelect = (id: string) => {
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  // Desktop marquee box-select in Grid view
  const handleGridPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (e.button !== 0 || e.pointerType === 'touch') return;
    if ((e.target as HTMLElement).closest('button, input, select, label, a')) return;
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

    if (Math.abs(curX - dragBox.startX) > 10 || Math.abs(curY - dragBox.startY) > 10) {
      const boxLeft = Math.min(dragBox.startX, curX) + rect.left;
      const boxRight = Math.max(dragBox.startX, curX) + rect.left;
      const boxTop = Math.min(dragBox.startY, curY) + rect.top;
      const boxBottom = Math.max(dragBox.startY, curY) + rect.top;
      const hit = new Set<string>();
      filteredPhotos.forEach((p) => {
        const el = cardRefs.current[p.id];
        if (!el) return;
        const r = el.getBoundingClientRect();
        if (r.left < boxRight && r.right > boxLeft && r.top < boxBottom && r.bottom > boxTop) {
          hit.add(p.id);
        }
      });
      setSelectedIds(hit);
    }
  };

  const handleGridPointerUp = () => {
    if (dragBox) setDragBox(null);
  };

  const runBulkOwner = async (ownerId: string) => {
    if (selectedIds.size === 0 || !ownerId) return;
    await tvApi.adminBulkPhotos(
      { photoIds: Array.from(selectedIds), ownerProfileId: ownerId },
      isDemo
    );
    setBulkOwnerId('');
    setSelectedIds(new Set());
    await syncAfterMutation(`Assigned ${selectedIds.size} photo(s) to ${profileName(ownerId)}`);
  };

  const runBulkFolders = async () => {
    if (selectedIds.size === 0 || bulkFolderTargets.size === 0 || !bulkFolderModal) return;
    const targets = Array.from(bulkFolderTargets);
    await tvApi.adminBulkPhotos(
      {
        photoIds: Array.from(selectedIds),
        addFolderIds: bulkFolderModal === 'add' ? targets : [],
        removeFolderIds: bulkFolderModal === 'remove' ? targets : [],
      },
      isDemo
    );
    setBulkFolderModal(null);
    setBulkFolderTargets(new Set());
    setSelectedIds(new Set());
    await syncAfterMutation(
      bulkFolderModal === 'add' ? 'Added photos to folders (deduplicated)' : 'Removed photos from folders'
    );
  };

  const runBulkLocation = async () => {
    if (selectedIds.size === 0) return;
    await tvApi.adminBulkPhotos(
      { photoIds: Array.from(selectedIds), location: bulkLocationValue.trim() },
      isDemo
    );
    setBulkLocationModal(false);
    setBulkLocationValue('');
    setSelectedIds(new Set());
    await syncAfterMutation('Updated location for selected photos');
  };

  const runBulkDelete = async () => {
    if (selectedIds.size === 0) return;
    if (!window.confirm(`Permanently delete ${selectedIds.size} selected photo(s)?`)) return;
    await tvApi.adminBulkPhotos({ photoIds: Array.from(selectedIds), delete: true }, isDemo);
    setSelectedIds(new Set());
    await syncAfterMutation('Deleted selected photos');
  };

  const saveSinglePhoto = async () => {
    if (!editingPhoto) return;
    const ownerObj = profiles.find((p) => p.id === editingPhoto.profileId);
    const dedupedFolders = Array.from(new Set(editingPhoto.folderIds || []));
    const primaryFolderName = dedupedFolders[0] ? folderName(dedupedFolders[0]) : '';
    await tvApi.updatePhoto(
      {
        ...editingPhoto,
        uploadedBy: ownerObj ? ownerObj.name : editingPhoto.uploadedBy,
        folderIds: dedupedFolders,
        folder: primaryFolderName,
      },
      isDemo
    );
    setEditingPhoto(null);
    await syncAfterMutation('Saved photo metadata');
  };

  const handleCreateAdminFolder = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = newFolderName.trim();
    if (!trimmed) return;
    await tvApi.saveFolder(
      {
        id: `folder-${Date.now()}`,
        name: trimmed,
        ownerProfileId: newFolderOwner || profiles[0]?.id || '',
        isPublic: newFolderPublic,
        collageEnabled: newFolderCollage,
      },
      isDemo
    );
    setNewFolderName('');
    setNewFolderPublic(false);
    setNewFolderCollage(false);
    await syncAfterMutation(`Created folder "${trimmed}"`);
  };

  const handleCreateAdminProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = newProfileName.trim();
    if (!trimmed) return;
    const base = profiles[0];
    const next: UserProfile = {
      ...(base || {
        id: '',
        name: trimmed,
        tvTitle: `${trimmed}'s TV`,
        avatarEmoji: 'person',
        accentColor: '#38BDF8',
        layoutStyle: 'CLASSIC_RIGHT',
        themePreset: 'LIQUID_GLASS_DARK',
        use24HourClock: false,
        show7DayForecast: true,
        showAgendaWidget: true,
        showInputsBar: true,
        temperatureUnit: 'C',
        weatherCity: 'Singapore',
        weatherLat: 1.3521,
        weatherLon: 103.8198,
        wallpaperPhotoId: 'builtin-atacama',
        screensaverTimeoutMinutes: 5,
        screensaverIntervalSeconds: 20,
        screensaverKenBurns: true,
        screensaverShowClock: true,
        pinnedAppPackages: [],
        appleCloud: {
          enabled: false,
          appleId: '',
          appSpecificPassword: '',
          webcalUrl: '',
          syncCalendar: true,
          syncReminders: true,
          syncContacts: true,
        },
      }),
      id: `profile-${Date.now()}`,
      name: trimmed,
      tvTitle: `${trimmed}'s TV`,
      avatarPhotoUrl: '',
      knownDeviceIps: [],
      screensaverFolder: '',
      screensaverCollage: false,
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
    await tvApi.saveProfile(next, isDemo);
    setNewProfileName('');
    await syncAfterMutation(`Created profile "${trimmed}"`);
  };

  if (!adminState) {
    return (
      <div className="min-h-screen bg-[#050812] text-white/60 flex items-center justify-center text-sm">
        Loading ACE TV Admin Console…
      </div>
    );
  }

  const NAV_ITEMS: Array<{
    id: AdminSection;
    label: string;
    count?: number;
    icon: React.ComponentType<{ className?: string }>;
  }> = [
    { id: 'photos', label: 'Photo Library', count: photos.length, icon: Images },
    { id: 'folders', label: 'Folders & Albums', count: folders.length, icon: Folder },
    { id: 'profiles', label: 'Profiles & Devices', count: profiles.length, icon: Users },
    { id: 'system', label: 'TV & Inputs', icon: Monitor },
  ];

  return (
    <div className="min-h-[100dvh] bg-[#050812] text-white flex flex-col">
      {/* Top Admin Header */}
      <header className="sticky top-0 z-30 bg-[#070b18]/90 backdrop-blur-2xl border-b border-white/10">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between gap-3">
          <div className="flex items-center gap-3 min-w-0">
            <button
              onClick={onClose}
              className="p-2 rounded-full glass-pill hover:bg-white/15 transition shrink-0"
              title="Back to Companion App"
            >
              <ArrowLeft className="w-4 h-4" />
            </button>
            <div className="flex items-center gap-2.5 min-w-0">
              <div className="w-8 h-8 rounded-xl bg-sky-500/20 border border-sky-400/35 flex items-center justify-center shrink-0">
                <Shield className="w-4 h-4 text-sky-300" />
              </div>
              <div className="min-w-0">
                <div className="text-sm sm:text-base font-semibold tracking-tight truncate">
                  ACE TV Admin Console
                </div>
                <div className="text-[11px] text-white/50 truncate">
                  {adminState.status.tvModel} · {adminState.status.ipAddress} · Full Platform Control
                </div>
              </div>
            </div>
          </div>

          <div className="flex items-center gap-2 shrink-0">
            <button
              onClick={() => void loadAdmin()}
              className="px-3 py-1.5 rounded-full glass-pill hover:bg-white/15 text-xs font-medium flex items-center gap-1.5 transition"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
              <span className="hidden sm:inline">Refresh</span>
            </button>
            <button
              onClick={onClose}
              className="px-3.5 py-1.5 rounded-full bg-white text-slate-950 font-semibold text-xs hover:bg-white/90 transition"
            >
              Exit Admin
            </button>
          </div>
        </div>

        {/* Mobile Horizontal Section Bar */}
        <div className="lg:hidden border-t border-white/[0.06] px-4 py-2 flex gap-2 overflow-x-auto">
          {NAV_ITEMS.map(({ id, label, count, icon: Icon }) => (
            <button
              key={id}
              onClick={() => setSection(id)}
              className={`px-3.5 py-1.5 rounded-full text-xs font-medium whitespace-nowrap flex items-center gap-1.5 border transition ${
                section === id
                  ? 'bg-white text-slate-950 border-white'
                  : 'bg-white/[0.05] text-white/70 border-white/10'
              }`}
            >
              <Icon className="w-3.5 h-3.5" />
              {label}
              {count !== undefined && <span className="opacity-70">({count})</span>}
            </button>
          ))}
        </div>
      </header>

      {/* Main Desktop Sidebar + Content Workspace */}
      <div className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 py-6 flex gap-6">
        {/* Desktop Left Sidebar */}
        <aside className="hidden lg:flex flex-col w-60 shrink-0 space-y-2">
          <div className="text-[11px] font-semibold uppercase tracking-wider text-white/40 px-3 mb-1">
            Platform Management
          </div>
          {NAV_ITEMS.map(({ id, label, count, icon: Icon }) => (
            <button
              key={id}
              onClick={() => setSection(id)}
              className={`w-full px-3.5 py-2.5 rounded-2xl text-sm font-medium flex items-center justify-between transition border ${
                section === id
                  ? 'bg-white text-slate-950 border-white shadow-lg'
                  : 'bg-white/[0.03] text-white/75 border-transparent hover:bg-white/[0.08] hover:text-white'
              }`}
            >
              <span className="flex items-center gap-2.5">
                <Icon className="w-4 h-4" />
                {label}
              </span>
              {count !== undefined && (
                <span
                  className={`text-xs px-2 py-0.5 rounded-full ${
                    section === id ? 'bg-slate-950/15 text-slate-950' : 'bg-white/10 text-white/70'
                  }`}
                >
                  {count}
                </span>
              )}
            </button>
          ))}

          {/* Quick Live Stats Card */}
          <div className="mt-6 glass-panel rounded-2xl p-4 space-y-2.5 text-xs">
            <div className="font-semibold text-white/85 flex items-center gap-1.5">
              <Tv className="w-3.5 h-3.5 text-sky-300" /> Live TV State
            </div>
            <div className="flex justify-between text-white/60">
              <span>Active Profile</span>
              <span className="text-white font-medium truncate max-w-[110px]">
                {profileName(adminState.status.activeProfileId)}
              </span>
            </div>
            <div className="flex justify-between text-white/60">
              <span>Screensaver</span>
              <span className="text-white">
                {adminState.status.screensaverActive ? 'Active' : 'Idle'}
              </span>
            </div>
            <div className="flex justify-between text-white/60">
              <span>Your Device IP</span>
              <span className="text-sky-300 font-mono text-[11px]">
                {adminState.clientIp || '—'}
              </span>
            </div>
          </div>
        </aside>

        {/* Active Section Workspace */}
        <main className="flex-1 min-w-0 space-y-5 pb-16">
          {/* ================= SECTION 1: PHOTO LIBRARY & BULK MANAGER ================= */}
          {section === 'photos' && (
            <>
              {/* Filter & Search Bar */}
              <div className="glass-panel rounded-3xl p-4 sm:p-5 space-y-3.5">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <h2 className="text-base font-semibold">All Photos ({filteredPhotos.length})</h2>
                    <p className="text-xs text-white/55">
                      Drag across cards to box-select, reassign owners, edit metadata, or organize into folders.
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    <button
                      onClick={() =>
                        setSelectedIds(
                          selectedIds.size === filteredPhotos.length
                            ? new Set()
                            : new Set(filteredPhotos.map((p) => p.id))
                        )
                      }
                      className="px-3 py-1.5 rounded-full glass-pill text-xs font-medium hover:bg-white/15"
                    >
                      {selectedIds.size === filteredPhotos.length && filteredPhotos.length > 0
                        ? 'Deselect All'
                        : `Select All (${filteredPhotos.length})`}
                    </button>
                    <div className="flex rounded-full bg-white/[0.06] border border-white/10 p-0.5">
                      <button
                        onClick={() => setViewMode('grid')}
                        className={`p-1.5 rounded-full transition ${
                          viewMode === 'grid' ? 'bg-white text-slate-950' : 'text-white/65 hover:text-white'
                        }`}
                        title="Grid View (Box-Select)"
                      >
                        <LayoutGrid className="w-3.5 h-3.5" />
                      </button>
                      <button
                        onClick={() => setViewMode('table')}
                        className={`p-1.5 rounded-full transition ${
                          viewMode === 'table' ? 'bg-white text-slate-950' : 'text-white/65 hover:text-white'
                        }`}
                        title="Desktop Table View"
                      >
                        <List className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </div>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-2.5">
                  <div className="relative">
                    <Search className="w-3.5 h-3.5 text-white/45 absolute left-3 top-1/2 -translate-y-1/2" />
                    <input
                      className="glass-input w-full rounded-2xl pl-8 pr-3 py-2 text-xs"
                      placeholder="Search caption, location, owner…"
                      value={searchQuery}
                      onChange={(e) => setSearchQuery(e.target.value)}
                    />
                  </div>
                  <select
                    className="glass-input rounded-2xl px-3 py-2 text-xs"
                    value={ownerFilter}
                    onChange={(e) => setOwnerFilter(e.target.value)}
                  >
                    <option value="ALL">All Owners</option>
                    <option value="UNASSIGNED">Built-in / Unassigned</option>
                    {profiles.map((p) => (
                      <option key={p.id} value={p.id}>
                        Owner: {p.name}
                      </option>
                    ))}
                  </select>
                  <select
                    className="glass-input rounded-2xl px-3 py-2 text-xs"
                    value={folderFilter}
                    onChange={(e) => setFolderFilter(e.target.value)}
                  >
                    <option value="ALL">All Folders</option>
                    <option value="NONE">Unorganized (No Folder)</option>
                    {folders.map((f) => (
                      <option key={f.id} value={f.id}>
                        Folder: {f.name} ({profileName(f.ownerProfileId)})
                      </option>
                    ))}
                  </select>
                  <select
                    className="glass-input rounded-2xl px-3 py-2 text-xs"
                    value={orientFilter}
                    onChange={(e) => setOrientFilter(e.target.value as any)}
                  >
                    <option value="ALL">All Orientations</option>
                    <option value="PORTRAIT">Portrait Only</option>
                    <option value="LANDSCAPE">Landscape Only</option>
                  </select>
                </div>
              </div>

              {/* Sticky Bulk Action Bar */}
              {selectedIds.size > 0 && (
                <div className="sticky top-[68px] z-20 rounded-2xl px-4 py-3 bg-[#0d1930]/95 backdrop-blur-2xl border border-sky-400/40 shadow-2xl flex flex-wrap items-center justify-between gap-3">
                  <div className="flex items-center gap-2.5 text-xs">
                    <span className="px-2.5 py-1 rounded-full bg-sky-400 text-slate-950 font-bold">
                      {selectedIds.size} selected
                    </span>
                    <button
                      onClick={() => setSelectedIds(new Set())}
                      className="text-white/65 hover:text-white"
                    >
                      Clear
                    </button>
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    {/* Bulk Reassign Owner */}
                    <div className="flex items-center gap-1.5">
                      <select
                        className="glass-input rounded-full px-3 py-1.5 text-xs"
                        value={bulkOwnerId}
                        onChange={(e) => {
                          const val = e.target.value;
                          setBulkOwnerId(val);
                          if (val) void runBulkOwner(val);
                        }}
                      >
                        <option value="">Assign Owner…</option>
                        {profiles.map((p) => (
                          <option key={p.id} value={p.id}>
                            Set Owner → {p.name}
                          </option>
                        ))}
                      </select>
                    </div>

                    <button
                      onClick={() => {
                        setBulkFolderTargets(new Set());
                        setBulkFolderModal('add');
                      }}
                      className="px-3 py-1.5 rounded-full bg-white text-slate-950 font-semibold text-xs flex items-center gap-1.5"
                    >
                      <FolderInput className="w-3.5 h-3.5" /> Add to Folders
                    </button>

                    <button
                      onClick={() => {
                        setBulkFolderTargets(new Set());
                        setBulkFolderModal('remove');
                      }}
                      className="px-3 py-1.5 rounded-full glass-pill hover:bg-white/15 text-xs font-medium flex items-center gap-1.5"
                    >
                      <FolderMinus className="w-3.5 h-3.5" /> Remove Folders
                    </button>

                    <button
                      onClick={() => setBulkLocationModal(true)}
                      className="px-3 py-1.5 rounded-full glass-pill hover:bg-white/15 text-xs font-medium flex items-center gap-1.5"
                    >
                      <MapPin className="w-3.5 h-3.5" /> Set Location
                    </button>

                    <button
                      onClick={runBulkDelete}
                      className="px-3 py-1.5 rounded-full bg-rose-500/20 hover:bg-rose-500/35 text-rose-200 border border-rose-400/30 text-xs font-medium flex items-center gap-1.5"
                    >
                      <Trash2 className="w-3.5 h-3.5" /> Delete
                    </button>
                  </div>
                </div>
              )}

              {/* Grid View with Drag Box-Select */}
              {viewMode === 'grid' ? (
                <div
                  ref={gridRef}
                  onPointerDown={handleGridPointerDown}
                  onPointerMove={handleGridPointerMove}
                  onPointerUp={handleGridPointerUp}
                  onPointerLeave={handleGridPointerUp}
                  className="relative select-none grid grid-cols-2 sm:grid-cols-3 xl:grid-cols-4 gap-3.5"
                >
                  {dragBox &&
                    (Math.abs(dragBox.curX - dragBox.startX) > 10 ||
                      Math.abs(dragBox.curY - dragBox.startY) > 10) && (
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
                    const isSel = selectedIds.has(photo.id);
                    const fids = Array.from(new Set(photo.folderIds || []));
                    const isPortrait = Boolean(photo.height && photo.width && photo.height > photo.width);
                    return (
                      <div
                        key={photo.id}
                        ref={(el) => {
                          cardRefs.current[photo.id] = el;
                        }}
                        className={`glass-panel rounded-2xl overflow-hidden flex flex-col border-2 transition ${
                          isSel
                            ? 'border-sky-400 ring-2 ring-sky-400/30'
                            : 'border-white/10 hover:border-white/25'
                        }`}
                      >
                        <div
                          onClick={() => toggleSelect(photo.id)}
                          className="relative h-36 bg-slate-900 cursor-pointer overflow-hidden"
                        >
                          <img
                            src={photo.url}
                            alt={photo.caption || photo.location}
                            className="w-full h-full object-cover pointer-events-none"
                          />
                          <div className="absolute top-2 left-2">
                            <div
                              className={`w-6 h-6 rounded-full flex items-center justify-center border transition ${
                                isSel
                                  ? 'bg-sky-400 border-sky-300 text-slate-950'
                                  : 'bg-black/55 border-white/40 text-transparent'
                              }`}
                            >
                              <Check className="w-3.5 h-3.5 stroke-[3]" />
                            </div>
                          </div>
                          <div className="absolute top-2 right-2 flex gap-1">
                            {isPortrait && (
                              <span className="px-1.5 py-0.5 rounded-full text-[9px] font-semibold bg-black/70 text-white/90">
                                Portrait
                              </span>
                            )}
                            <span className="px-2 py-0.5 rounded-full text-[10px] font-medium bg-black/70 backdrop-blur-md text-sky-200 border border-white/15">
                              {profileName(photo.profileId)}
                            </span>
                          </div>
                        </div>

                        <div className="p-3 space-y-2 flex-1 flex flex-col justify-between">
                          <div className="space-y-0.5">
                            <div className="text-xs font-medium text-white truncate">
                              {photo.location || photo.caption || photo.filename}
                            </div>
                            {photo.caption && photo.location && (
                              <div className="text-[11px] text-white/55 truncate">{photo.caption}</div>
                            )}
                            <div className="flex flex-wrap gap-1 pt-1">
                              {fids.length === 0 ? (
                                <span className="text-[10px] text-white/35">Personal only</span>
                              ) : (
                                fids.slice(0, 2).map((fid) => (
                                  <span
                                    key={fid}
                                    className="px-1.5 py-0.5 rounded-md bg-white/[0.08] text-[10px] text-white/80 truncate max-w-[100px]"
                                  >
                                    {folderName(fid)}
                                  </span>
                                ))
                              )}
                              {fids.length > 2 && (
                                <span className="text-[10px] text-white/50">+{fids.length - 2}</span>
                              )}
                            </div>
                          </div>

                          <div className="flex items-center justify-between pt-2 border-t border-white/[0.08]">
                            <span className="text-[10px] text-white/40">
                              {photo.width && photo.height ? `${photo.width}×${photo.height}` : photo.uploadedAt}
                            </span>
                            <button
                              onClick={() => setEditingPhoto({ ...photo })}
                              className="px-2.5 py-1 rounded-lg bg-white/10 hover:bg-white/20 text-[11px] font-medium flex items-center gap-1"
                            >
                              <Pencil className="w-3 h-3" /> Edit
                            </button>
                          </div>
                        </div>
                      </div>
                    );
                  })}
                </div>
              ) : (
                /* Desktop Table View */
                <div className="glass-panel rounded-3xl overflow-hidden">
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-xs">
                      <thead className="bg-white/[0.04] text-white/55 border-b border-white/10">
                        <tr>
                          <th className="p-3 w-10">
                            <input
                              type="checkbox"
                              checked={
                                filteredPhotos.length > 0 &&
                                selectedIds.size === filteredPhotos.length
                              }
                              onChange={(e) =>
                                setSelectedIds(
                                  e.target.checked
                                    ? new Set(filteredPhotos.map((p) => p.id))
                                    : new Set()
                                )
                              }
                            />
                          </th>
                          <th className="p-3">Photo</th>
                          <th className="p-3">Owner</th>
                          <th className="p-3">Folders</th>
                          <th className="p-3">Dimensions</th>
                          <th className="p-3 text-right">Actions</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-white/[0.06]">
                        {filteredPhotos.map((photo) => {
                          const isSel = selectedIds.has(photo.id);
                          const fids = Array.from(new Set(photo.folderIds || []));
                          return (
                            <tr
                              key={photo.id}
                              className={`hover:bg-white/[0.04] transition ${
                                isSel ? 'bg-sky-500/10' : ''
                              }`}
                            >
                              <td className="p-3">
                                <input
                                  type="checkbox"
                                  checked={isSel}
                                  onChange={() => toggleSelect(photo.id)}
                                />
                              </td>
                              <td className="p-3">
                                <div className="flex items-center gap-3 min-w-[200px]">
                                  <img
                                    src={photo.url}
                                    alt=""
                                    className="w-12 h-9 rounded-lg object-cover bg-slate-900 shrink-0"
                                  />
                                  <div className="min-w-0">
                                    <div className="font-medium text-white truncate max-w-[220px]">
                                      {photo.location || photo.caption || photo.filename}
                                    </div>
                                    <div className="text-[11px] text-white/50 truncate max-w-[220px]">
                                      {photo.caption || photo.uploadedAt}
                                    </div>
                                  </div>
                                </div>
                              </td>
                              <td className="p-3">
                                <select
                                  className="glass-input rounded-xl px-2.5 py-1 text-xs"
                                  value={photo.profileId}
                                  onChange={async (e) => {
                                    await tvApi.adminBulkPhotos(
                                      { photoIds: [photo.id], ownerProfileId: e.target.value },
                                      isDemo
                                    );
                                    await syncAfterMutation('Owner updated');
                                  }}
                                >
                                  <option value="">Built-in / Shared</option>
                                  {profiles.map((p) => (
                                    <option key={p.id} value={p.id}>
                                      {p.name}
                                    </option>
                                  ))}
                                </select>
                              </td>
                              <td className="p-3">
                                <div className="flex flex-wrap gap-1 max-w-[220px]">
                                  {fids.length === 0 ? (
                                    <span className="text-white/35">Personal only</span>
                                  ) : (
                                    fids.map((fid) => (
                                      <span
                                        key={fid}
                                        className="px-2 py-0.5 rounded-full bg-white/10 text-[10px]"
                                      >
                                        {folderName(fid)}
                                      </span>
                                    ))
                                  )}
                                </div>
                              </td>
                              <td className="p-3 text-white/55 font-mono text-[11px]">
                                {photo.width && photo.height ? `${photo.width}×${photo.height}` : '—'}
                              </td>
                              <td className="p-3 text-right">
                                <button
                                  onClick={() => setEditingPhoto({ ...photo })}
                                  className="px-3 py-1 rounded-xl bg-white/10 hover:bg-white/20 text-xs font-medium"
                                >
                                  Edit
                                </button>
                              </td>
                            </tr>
                          );
                        })}
                      </tbody>
                    </table>
                  </div>
                </div>
              )}
            </>
          )}

          {/* ================= SECTION 2: FOLDERS & ALBUMS MANAGER ================= */}
          {section === 'folders' && (
            <div className="space-y-5">
              <form
                onSubmit={handleCreateAdminFolder}
                className="glass-panel rounded-3xl p-5 space-y-3.5"
              >
                <h2 className="text-base font-semibold flex items-center gap-2">
                  <FolderPlus className="w-4 h-4 text-sky-300" />
                  Create Folder for Any Profile
                </h2>
                <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
                  <input
                    className="glass-input rounded-2xl px-3.5 py-2 text-sm"
                    placeholder="Folder name…"
                    value={newFolderName}
                    onChange={(e) => setNewFolderName(e.target.value)}
                  />
                  <select
                    className="glass-input rounded-2xl px-3.5 py-2 text-sm"
                    value={newFolderOwner}
                    onChange={(e) => setNewFolderOwner(e.target.value)}
                  >
                    {profiles.map((p) => (
                      <option key={p.id} value={p.id}>
                        Owner: {p.name}
                      </option>
                    ))}
                  </select>
                  <button
                    type="submit"
                    className="px-4 py-2 rounded-2xl bg-white text-slate-950 font-semibold text-xs hover:bg-white/90"
                  >
                    Create Folder
                  </button>
                </div>
                <div className="flex flex-wrap gap-4 text-xs text-white/75">
                  <label className="flex items-center gap-1.5 cursor-pointer">
                    <input
                      type="checkbox"
                      checked={newFolderPublic}
                      onChange={(e) => setNewFolderPublic(e.target.checked)}
                    />
                    <Globe className="w-3.5 h-3.5 text-sky-300" /> Public to all family profiles
                  </label>
                  <label className="flex items-center gap-1.5 cursor-pointer">
                    <input
                      type="checkbox"
                      checked={newFolderCollage}
                      onChange={(e) => setNewFolderCollage(e.target.checked)}
                    />
                    <LayoutGrid className="w-3.5 h-3.5 text-violet-300" /> Collage screensaver mode
                  </label>
                </div>
              </form>

              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                {folders.map((folder) => {
                  const count = photos.filter((p) => (p.folderIds || []).includes(folder.id)).length;
                  const isBuiltin = folder.id === 'builtin-landscapes';
                  return (
                    <div
                      key={folder.id}
                      className="glass-panel rounded-3xl p-5 space-y-3.5 border border-white/10"
                    >
                      <div className="flex items-start justify-between gap-3">
                        <div className="min-w-0">
                          <div className="font-semibold text-sm flex items-center gap-2 truncate">
                            <Folder className="w-4 h-4 text-sky-300 shrink-0" />
                            <span className="truncate">{folder.name}</span>
                          </div>
                          <div className="text-xs text-white/50 mt-0.5">
                            {count} photo{count === 1 ? '' : 's'} · Owner:{' '}
                            <span className="text-white/80">{profileName(folder.ownerProfileId)}</span>
                          </div>
                        </div>
                        {!isBuiltin && (
                          <button
                            onClick={async () => {
                              if (!window.confirm(`Delete folder "${folder.name}"?`)) return;
                              await tvApi.adminDeleteFolder(folder.id, isDemo);
                              await syncAfterMutation(`Deleted folder "${folder.name}"`);
                            }}
                            className="p-2 rounded-xl bg-white/5 hover:bg-rose-500/25 text-white/60 hover:text-rose-200 transition"
                            title="Delete folder"
                          >
                            <Trash2 className="w-4 h-4" />
                          </button>
                        )}
                      </div>

                      <div className="flex flex-wrap items-center gap-2 pt-2 border-t border-white/10">
                        {!isBuiltin && (
                          <select
                            className="glass-input rounded-xl px-2.5 py-1.5 text-xs"
                            value={folder.ownerProfileId}
                            onChange={async (e) => {
                              await tvApi.saveFolder(
                                { ...folder, ownerProfileId: e.target.value },
                                isDemo
                              );
                              await syncAfterMutation(`Reassigned "${folder.name}"`);
                            }}
                          >
                            {profiles.map((p) => (
                              <option key={p.id} value={p.id}>
                                Owner: {p.name}
                              </option>
                            ))}
                          </select>
                        )}

                        <button
                          onClick={async () => {
                            await tvApi.saveFolder(
                              { ...folder, isPublic: !folder.isPublic },
                              isDemo
                            );
                            await syncAfterMutation(
                              folder.isPublic ? 'Folder set to Private' : 'Folder set to Public'
                            );
                          }}
                          className={`px-3 py-1.5 rounded-full text-xs font-medium border flex items-center gap-1.5 transition ${
                            folder.isPublic
                              ? 'bg-sky-500/20 text-sky-200 border-sky-400/40'
                              : 'bg-white/[0.05] text-white/70 border-white/10'
                          }`}
                        >
                          {folder.isPublic ? <Globe className="w-3.5 h-3.5" /> : <Lock className="w-3.5 h-3.5" />}
                          {folder.isPublic ? 'Public' : 'Private'}
                        </button>

                        <button
                          onClick={async () => {
                            await tvApi.saveFolder(
                              { ...folder, collageEnabled: !folder.collageEnabled },
                              isDemo
                            );
                            await syncAfterMutation('Updated collage setting');
                          }}
                          className={`px-3 py-1.5 rounded-full text-xs font-medium border flex items-center gap-1.5 transition ${
                            folder.collageEnabled
                              ? 'bg-violet-500/25 text-violet-200 border-violet-400/40'
                              : 'bg-white/[0.05] text-white/70 border-white/10'
                          }`}
                        >
                          <LayoutGrid className="w-3.5 h-3.5" />
                          {folder.collageEnabled ? 'Collage ON' : 'Collage OFF'}
                        </button>
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>
          )}

          {/* ================= SECTION 3: PROFILES & NETWORK DEVICES ================= */}
          {section === 'profiles' && (
            <div className="space-y-5">
              <form
                onSubmit={handleCreateAdminProfile}
                className="glass-panel rounded-3xl p-5 flex flex-wrap items-center gap-3"
              >
                <input
                  className="glass-input flex-1 min-w-[200px] rounded-2xl px-4 py-2.5 text-sm"
                  placeholder="New profile name (e.g. Sarah, Living Room…)"
                  value={newProfileName}
                  onChange={(e) => setNewProfileName(e.target.value)}
                />
                <button
                  type="submit"
                  className="px-5 py-2.5 rounded-2xl bg-white text-slate-950 font-semibold text-xs flex items-center gap-1.5"
                >
                  <Plus className="w-4 h-4" /> Create Profile
                </button>
              </form>

              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                {profiles.map((p) => {
                  const isActive = p.id === adminState.status.activeProfileId;
                  const ownedCount = photos.filter((ph) => ph.profileId === p.id).length;
                  const ips = p.knownDeviceIps || [];
                  return (
                    <div
                      key={p.id}
                      className={`glass-panel rounded-3xl p-5 space-y-4 border ${
                        isActive ? 'border-sky-400/50' : 'border-white/10'
                      }`}
                    >
                      <div className="flex items-center justify-between gap-3">
                        <div className="flex items-center gap-3 min-w-0">
                          <div
                            className="w-12 h-12 rounded-full overflow-hidden flex items-center justify-center border-2 shrink-0 bg-white/10"
                            style={{ borderColor: p.accentColor || '#38BDF8' }}
                          >
                            {p.avatarPhotoUrl ? (
                              <img src={p.avatarPhotoUrl} alt={p.name} className="w-full h-full object-cover" />
                            ) : (
                              <UserCheck className="w-5 h-5 text-white/80" />
                            )}
                          </div>
                          <div className="min-w-0">
                            <div className="font-semibold text-base truncate flex items-center gap-2">
                              {p.name}
                              {isActive && (
                                <span className="px-2 py-0.5 rounded-full bg-sky-400/20 text-sky-300 text-[10px]">
                                  Active on TV
                                </span>
                              )}
                            </div>
                            <div className="text-xs text-white/50">
                              {ownedCount} photos · {p.layoutStyle} · {p.weatherCity}
                            </div>
                          </div>
                        </div>

                        <div className="flex items-center gap-1.5 shrink-0">
                          {!isActive && (
                            <button
                              onClick={async () => {
                                await tvApi.setActiveProfile(p.id, isDemo);
                                await syncAfterMutation(`Switched TV to ${p.name}`);
                              }}
                              className="px-3 py-1.5 rounded-full bg-white text-slate-950 font-semibold text-xs"
                            >
                              Activate
                            </button>
                          )}
                          {profiles.length > 1 && (
                            <button
                              onClick={async () => {
                                if (!window.confirm(`Delete profile "${p.name}" and its private photos?`)) return;
                                await tvApi.deleteProfile(p.id, isDemo);
                                await syncAfterMutation(`Deleted profile "${p.name}"`);
                              }}
                              className="p-2 rounded-full bg-white/5 hover:bg-rose-500/25 text-white/60 hover:text-rose-200"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </button>
                          )}
                        </div>
                      </div>

                      {/* Linked Phone IP Addresses for Auto-Switch */}
                      <div className="space-y-2 pt-3 border-t border-white/10">
                        <div className="text-xs font-medium text-white/75 flex items-center gap-1.5">
                          <Wifi className="w-3.5 h-3.5 text-sky-300" />
                          Linked Phone IPs (Auto Profile Switch)
                        </div>
                        <div className="flex flex-wrap gap-1.5">
                          {ips.length === 0 ? (
                            <span className="text-[11px] text-white/40">No linked IPs yet</span>
                          ) : (
                            ips.map((ip) => (
                              <span
                                key={ip}
                                className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-white/10 text-[11px] font-mono text-white/90"
                              >
                                {ip}
                                <button
                                  onClick={async () => {
                                    await tvApi.adminManageProfileIp('unbind', p.id, ip, isDemo);
                                    await syncAfterMutation(`Removed IP ${ip}`);
                                  }}
                                  className="text-white/50 hover:text-rose-300"
                                >
                                  <X className="w-3 h-3" />
                                </button>
                              </span>
                            ))
                          )}
                        </div>
                        <div className="flex gap-2">
                          <input
                            className="glass-input flex-1 rounded-xl px-3 py-1.5 text-xs font-mono"
                            placeholder="192.168.x.x"
                            value={newIpInputs[p.id] || ''}
                            onChange={(e) =>
                              setNewIpInputs((prev) => ({ ...prev, [p.id]: e.target.value }))
                            }
                          />
                          <button
                            onClick={async () => {
                              const ip = (newIpInputs[p.id] || '').trim();
                              if (!ip) return;
                              await tvApi.adminManageProfileIp('bind', p.id, ip, isDemo);
                              setNewIpInputs((prev) => ({ ...prev, [p.id]: '' }));
                              await syncAfterMutation(`Linked ${ip} to ${p.name}`);
                            }}
                            className="px-3 py-1.5 rounded-xl bg-white/15 hover:bg-white/25 text-xs font-medium"
                          >
                            Add IP
                          </button>
                          {adminState.clientIp && !ips.includes(adminState.clientIp) && (
                            <button
                              onClick={async () => {
                                await tvApi.adminManageProfileIp(
                                  'bind',
                                  p.id,
                                  adminState.clientIp!,
                                  isDemo
                                );
                                await syncAfterMutation(`Linked this device to ${p.name}`);
                              }}
                              className="px-2.5 py-1.5 rounded-xl bg-sky-500/20 text-sky-200 border border-sky-400/30 text-[11px] font-medium"
                            >
                              This Device
                            </button>
                          )}
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>
          )}

          {/* ================= SECTION 4: TV SYSTEM & INPUTS ================= */}
          {section === 'system' && (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
              <div className="glass-panel rounded-3xl p-5 space-y-4">
                <h2 className="text-base font-semibold flex items-center gap-2">
                  <Monitor className="w-4 h-4 text-sky-300" />
                  HDMI &amp; TV Inputs
                </h2>
                <div className="space-y-2.5">
                  {adminState.inputs.map((inp) => (
                    <div key={inp.id} className="flex items-center gap-2">
                      <span className="text-xs text-white/60 w-24 shrink-0 truncate">{inp.label}</span>
                      <input
                        className="glass-input flex-1 rounded-xl px-3 py-1.5 text-xs"
                        placeholder="Custom label (e.g. PS5, Apple TV)"
                        value={inputDrafts[inp.id] ?? ''}
                        onChange={(e) =>
                          setInputDrafts((prev) => ({ ...prev, [inp.id]: e.target.value }))
                        }
                      />
                      <button
                        onClick={async () => {
                          await tvApi.renameInput(inp.id, inputDrafts[inp.id] || '', isDemo);
                          await syncAfterMutation(`Saved label for ${inp.label}`);
                        }}
                        className="px-3 py-1.5 rounded-xl bg-white/15 hover:bg-white/25 text-xs font-medium"
                      >
                        Save
                      </button>
                    </div>
                  ))}
                </div>
              </div>

              <div className="glass-panel rounded-3xl p-5 space-y-4">
                <h2 className="text-base font-semibold flex items-center gap-2">
                  <Sparkles className="w-4 h-4 text-sky-300" />
                  TV Quick Controls
                </h2>
                <div className="flex flex-wrap gap-2">
                  <button
                    onClick={async () => {
                      await tvApi.sendRemoteCommand(
                        adminState.status.screensaverActive ? 'SCREENSAVER_STOP' : 'SCREENSAVER_START',
                        undefined,
                        isDemo
                      );
                      await syncAfterMutation('Toggled TV screensaver');
                    }}
                    className="px-4 py-2 rounded-full bg-white text-slate-950 font-semibold text-xs"
                  >
                    {adminState.status.screensaverActive ? 'Wake TV' : 'Start Screensaver'}
                  </button>
                  <button
                    onClick={async () => {
                      await tvApi.sendRemoteCommand('OPEN_CONTROL_CENTER', undefined, isDemo);
                      notify('Opened Control Center on TV');
                    }}
                    className="px-4 py-2 rounded-full glass-pill text-xs font-medium"
                  >
                    Open Control Center
                  </button>
                  <button
                    onClick={async () => {
                      await tvApi.sendRemoteCommand('HOME', undefined, isDemo);
                      notify('Returned TV to Home');
                    }}
                    className="px-4 py-2 rounded-full glass-pill text-xs font-medium"
                  >
                    Return Home
                  </button>
                </div>

                <div className="pt-4 border-t border-white/10 space-y-2">
                  <div className="text-xs font-semibold text-rose-300 flex items-center gap-1.5">
                    <AlertTriangle className="w-3.5 h-3.5" /> Danger Zone
                  </div>
                  <button
                    onClick={async () => {
                      if (!window.confirm('Factory reset ACE TV OS? This deletes all profiles, photos, and settings.')) return;
                      await tvApi.resetAll(isDemo);
                      localStorage.removeItem('acetv_saved_profile_id');
                      await syncAfterMutation('Factory reset complete');
                      onClose();
                    }}
                    className="px-4 py-2 rounded-xl bg-rose-500/20 hover:bg-rose-500/35 text-rose-200 border border-rose-400/30 text-xs font-medium"
                  >
                    Factory Reset Platform
                  </button>
                </div>
              </div>
            </div>
          )}
        </main>
      </div>

      {/* ================= MODALS ================= */}

      {/* Single Photo Metadata Editor Modal */}
      {editingPhoto && (
        <div
          className="fixed inset-0 z-50 bg-black/80 backdrop-blur-md flex items-center justify-center p-4"
          onClick={() => setEditingPhoto(null)}
        >
          <div
            className="w-full max-w-lg rounded-3xl bg-[#0b1120] border border-white/15 p-6 space-y-4 max-h-[90vh] overflow-y-auto shadow-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <h3 className="font-semibold text-base">Edit Photo Metadata</h3>
              <button onClick={() => setEditingPhoto(null)} className="text-white/60 hover:text-white">
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="h-48 rounded-2xl overflow-hidden bg-slate-900">
              <img
                src={editingPhoto.url}
                alt=""
                className="w-full h-full object-contain bg-black"
              />
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div>
                <label className="text-[11px] text-white/55 block mb-1">Caption / Name</label>
                <input
                  className="glass-input w-full rounded-xl px-3 py-2 text-sm"
                  value={editingPhoto.caption}
                  onChange={(e) =>
                    setEditingPhoto({ ...editingPhoto, caption: e.target.value })
                  }
                />
              </div>
              <div>
                <label className="text-[11px] text-white/55 block mb-1">Location</label>
                <input
                  className="glass-input w-full rounded-xl px-3 py-2 text-sm"
                  value={editingPhoto.location}
                  onChange={(e) =>
                    setEditingPhoto({ ...editingPhoto, location: e.target.value })
                  }
                />
              </div>
            </div>

            <div>
              <label className="text-[11px] text-white/55 block mb-1">Owner Profile</label>
              <select
                className="glass-input w-full rounded-xl px-3 py-2 text-sm"
                value={editingPhoto.profileId}
                onChange={(e) =>
                  setEditingPhoto({ ...editingPhoto, profileId: e.target.value })
                }
              >
                <option value="">Built-in / Shared</option>
                {profiles.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="text-[11px] text-white/55 block mb-1.5">
                Folders (Multi-select, deduplicated)
              </label>
              <div className="flex flex-wrap gap-1.5">
                {folders.map((f) => {
                  const list = editingPhoto.folderIds || [];
                  const active = list.includes(f.id);
                  return (
                    <button
                      key={f.id}
                      type="button"
                      onClick={() => {
                        const next = active
                          ? list.filter((id) => id !== f.id)
                          : Array.from(new Set([...list, f.id]));
                        setEditingPhoto({ ...editingPhoto, folderIds: next });
                      }}
                      className={`px-3 py-1 rounded-full text-xs border transition flex items-center gap-1 ${
                        active
                          ? 'bg-white text-slate-950 border-white font-medium'
                          : 'bg-white/[0.05] text-white/75 border-white/10 hover:bg-white/10'
                      }`}
                    >
                      {active && <Check className="w-3 h-3" />}
                      {f.name}
                      <span className="text-[10px] opacity-65">
                        ({profileName(f.ownerProfileId)})
                      </span>
                    </button>
                  );
                })}
              </div>
            </div>

            <label className="flex items-center gap-2 text-xs text-white/80 cursor-pointer pt-1">
              <input
                type="checkbox"
                checked={editingPhoto.includeInScreensaver}
                onChange={(e) =>
                  setEditingPhoto({ ...editingPhoto, includeInScreensaver: e.target.checked })
                }
              />
              Include in TV Screensaver
            </label>

            <div className="flex items-center justify-between pt-3 border-t border-white/10">
              <button
                onClick={async () => {
                  if (!window.confirm('Delete this photo?')) return;
                  await tvApi.deletePhoto(editingPhoto.id, isDemo);
                  setEditingPhoto(null);
                  await syncAfterMutation('Photo deleted');
                }}
                className="px-3.5 py-2 rounded-full bg-rose-500/20 text-rose-200 text-xs font-medium"
              >
                Delete
              </button>
              <div className="flex gap-2">
                <button
                  onClick={() => setEditingPhoto(null)}
                  className="px-4 py-2 rounded-full glass-pill text-xs font-medium"
                >
                  Cancel
                </button>
                <button
                  onClick={() => void saveSinglePhoto()}
                  className="px-5 py-2 rounded-full bg-white text-slate-950 font-semibold text-xs"
                >
                  Save Changes
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Bulk Add/Remove Folders Modal */}
      {bulkFolderModal && (
        <div
          className="fixed inset-0 z-50 bg-black/75 backdrop-blur-md flex items-center justify-center p-4"
          onClick={() => setBulkFolderModal(null)}
        >
          <div
            className="w-full max-w-sm rounded-3xl bg-[#0b1120] border border-white/15 p-6 space-y-4 shadow-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <h3 className="font-semibold text-base">
              {bulkFolderModal === 'add' ? 'Add' : 'Remove'} {selectedIds.size} photo(s){' '}
              {bulkFolderModal === 'add' ? 'to' : 'from'} folders
            </h3>
            <div className="space-y-2 max-h-64 overflow-y-auto">
              {folders.map((f) => {
                const checked = bulkFolderTargets.has(f.id);
                return (
                  <button
                    key={f.id}
                    type="button"
                    onClick={() =>
                      setBulkFolderTargets((prev) => {
                        const next = new Set(prev);
                        if (next.has(f.id)) next.delete(f.id);
                        else next.add(f.id);
                        return next;
                      })
                    }
                    className={`w-full px-3.5 py-2.5 rounded-2xl border text-left text-xs flex items-center justify-between transition ${
                      checked
                        ? 'bg-white text-slate-950 border-white font-semibold'
                        : 'bg-white/[0.05] text-white/85 border-white/10 hover:bg-white/10'
                    }`}
                  >
                    <span className="truncate">
                      {f.name}{' '}
                      <span className="opacity-65">· {profileName(f.ownerProfileId)}</span>
                    </span>
                    {checked && <Check className="w-4 h-4 shrink-0" />}
                  </button>
                );
              })}
            </div>
            <div className="flex justify-end gap-2 pt-2">
              <button
                onClick={() => setBulkFolderModal(null)}
                className="px-4 py-2 rounded-full glass-pill text-xs"
              >
                Cancel
              </button>
              <button
                disabled={bulkFolderTargets.size === 0}
                onClick={() => void runBulkFolders()}
                className="px-4 py-2 rounded-full bg-white text-slate-950 font-semibold text-xs disabled:opacity-40"
              >
                Apply
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Bulk Set Location Modal */}
      {bulkLocationModal && (
        <div
          className="fixed inset-0 z-50 bg-black/75 backdrop-blur-md flex items-center justify-center p-4"
          onClick={() => setBulkLocationModal(false)}
        >
          <div
            className="w-full max-w-sm rounded-3xl bg-[#0b1120] border border-white/15 p-6 space-y-4 shadow-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <h3 className="font-semibold text-base">
              Set Location for {selectedIds.size} photo(s)
            </h3>
            <input
              autoFocus
              className="glass-input w-full rounded-2xl px-4 py-2.5 text-sm"
              placeholder="e.g. Tokyo, Japan"
              value={bulkLocationValue}
              onChange={(e) => setBulkLocationValue(e.target.value)}
              onKeyDown={(e) => e.key === 'Enter' && void runBulkLocation()}
            />
            <div className="flex justify-end gap-2">
              <button
                onClick={() => setBulkLocationModal(false)}
                className="px-4 py-2 rounded-full glass-pill text-xs"
              >
                Cancel
              </button>
              <button
                onClick={() => void runBulkLocation()}
                className="px-4 py-2 rounded-full bg-white text-slate-950 font-semibold text-xs"
              >
                Save Location
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Toast */}
      {toast && (
        <div className="fixed bottom-6 left-1/2 -translate-x-1/2 z-50 glass-tabbar rounded-full px-4 py-2 text-xs font-medium text-white whitespace-nowrap shadow-2xl">
          {toast}
        </div>
      )}
    </div>
  );
};
