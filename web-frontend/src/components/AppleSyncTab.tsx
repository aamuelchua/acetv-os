import React, { useEffect, useState } from 'react';
import {
  Calendar,
  CheckCircle2,
  Circle,
  Users,
  RefreshCw,
  Plus,
  Link2,
  Lock,
  UserPlus,
  ChevronDown,
  ChevronUp,
  Trash2,
  StickyNote,
  Plug,
  Globe,
} from 'lucide-react';
import type {
  CalendarEvent,
  CalendarFeedConfig,
  ContactItem,
  ProfileIntegrations,
  ReminderItem,
  UserProfile,
} from '../types';

interface Props {
  activeProfile: UserProfile;
  events: CalendarEvent[];
  reminders: ReminderItem[];
  contacts: ContactItem[];
  onSaveProfile: (profile: UserProfile) => Promise<void>;
  onSyncApple: () => Promise<void>;
  onAddReminder: (title: string, dueDate: string) => Promise<void>;
  onToggleReminder: (id: string) => Promise<void>;
  onDeleteReminder: (id: string) => Promise<void>;
  onCreateProfileFromContact: (contact: ContactItem) => Promise<void>;
}

const EMPTY_INTEGRATIONS: ProfileIntegrations = {
  calendarFeeds: [],
  pinnedNote: '',
  homeAssistantUrl: '',
  homeAssistantToken: '',
  rssFeedName: '',
  rssFeedUrl: '',
};

export const AppleSyncTab: React.FC<Props> = ({
  activeProfile,
  events,
  reminders,
  contacts,
  onSaveProfile,
  onSyncApple,
  onAddReminder,
  onToggleReminder,
  onDeleteReminder,
  onCreateProfileFromContact,
}) => {
  const [cloud, setCloud] = useState(activeProfile.appleCloud);
  const [integrations, setIntegrations] = useState<ProfileIntegrations>(
    activeProfile.integrations || EMPTY_INTEGRATIONS
  );
  const [syncing, setSyncing] = useState(false);
  const [showFullIcloud, setShowFullIcloud] = useState(
    Boolean(activeProfile.appleCloud.appleId)
  );
  const [showExtensions, setShowExtensions] = useState(
    Boolean(
      activeProfile.integrations?.homeAssistantUrl ||
        activeProfile.integrations?.rssFeedUrl
    )
  );
  const [newRem, setNewRem] = useState('');
  const [newFeedName, setNewFeedName] = useState('');
  const [newFeedUrl, setNewFeedUrl] = useState('');
  const [newFeedProvider, setNewFeedProvider] = useState<'google' | 'outlook' | 'apple' | 'ics'>('google');

  // CRITICAL: Reset form state whenever the user switches to a different profile!
  useEffect(() => {
    setCloud(activeProfile.appleCloud);
    setIntegrations(activeProfile.integrations || EMPTY_INTEGRATIONS);
    setShowFullIcloud(Boolean(activeProfile.appleCloud.appleId));
    setShowExtensions(
      Boolean(
        activeProfile.integrations?.homeAssistantUrl ||
          activeProfile.integrations?.rssFeedUrl
      )
    );
  }, [activeProfile.id, activeProfile.appleCloud, activeProfile.integrations]);

  const handleSaveAndSync = async () => {
    setSyncing(true);
    try {
      await onSaveProfile({
        ...activeProfile,
        appleCloud: { ...cloud, enabled: true },
        integrations,
      });
      await onSyncApple();
    } finally {
      setSyncing(false);
    }
  };

  const handleSaveIntegrationsOnly = async (next: ProfileIntegrations) => {
    setIntegrations(next);
    await onSaveProfile({
      ...activeProfile,
      appleCloud: cloud,
      integrations: next,
    });
  };

  const addCalendarFeed = async () => {
    if (!newFeedUrl.trim()) return;
    const feed: CalendarFeedConfig = {
      id: `feed-${Date.now()}`,
      name:
        newFeedName.trim() ||
        (newFeedProvider === 'google'
          ? 'Google Calendar'
          : newFeedProvider === 'outlook'
            ? 'Outlook Calendar'
            : newFeedProvider === 'apple'
              ? 'Apple Calendar'
              : 'Custom Calendar'),
      url: newFeedUrl.trim(),
      provider: newFeedProvider,
      enabled: true,
    };
    const next: ProfileIntegrations = {
      ...integrations,
      calendarFeeds: [...integrations.calendarFeeds, feed],
    };
    setNewFeedName('');
    setNewFeedUrl('');
    await handleSaveIntegrationsOnly(next);
  };

  const removeCalendarFeed = async (id: string) => {
    const next: ProfileIntegrations = {
      ...integrations,
      calendarFeeds: integrations.calendarFeeds.filter((f) => f.id !== id),
    };
    await handleSaveIntegrationsOnly(next);
  };

  return (
    <div className="space-y-5">
      {/* Private Profile Scope Banner */}
      <div className="glass-panel rounded-3xl p-5 space-y-4">
        <div className="flex items-center justify-between gap-3">
          <div>
            <h2 className="font-semibold text-base">
              {activeProfile.name}&apos;s Calendars &amp; Integrations
            </h2>
            <p className="text-xs text-white/55 mt-0.5">
              Strictly private to {activeProfile.name} — never shown on other profiles
            </p>
          </div>
          <button
            onClick={handleSaveAndSync}
            disabled={syncing}
            className="px-4 py-2 rounded-full bg-white text-slate-950 hover:bg-white/90 font-semibold text-xs flex items-center gap-1.5 transition shrink-0"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${syncing ? 'animate-spin' : ''}`} />
            {syncing ? 'Syncing…' : 'Sync Now'}
          </button>
        </div>

        {/* Option 1: Quick iCloud WebCal / ICS Link */}
        <div className="space-y-2">
          <label className="text-xs text-white/70 flex items-center gap-1.5 font-medium">
            <Link2 className="w-3.5 h-3.5" />
            Apple Calendar Share Link (webcal:// or .ics)
          </label>
          <input
            className="glass-input w-full rounded-2xl px-3.5 py-2.5 text-sm"
            placeholder="webcal://p123-caldav.icloud.com/published/2/..."
            value={cloud.webcalUrl}
            onChange={(e) => setCloud({ ...cloud, webcalUrl: e.target.value })}
          />
          <p className="text-[11px] text-white/45">
            In Apple Calendar on iPhone/Mac: tap your calendar → Public Calendar → Copy Link.
          </p>
        </div>

        {/* Option 2: Multi-Platform Calendar Feeds (Google, Outlook, Family .ics) */}
        <div className="border-t border-white/10 pt-3.5 space-y-3">
          <div className="text-xs font-medium text-white/80 flex items-center gap-2">
            <Globe className="w-3.5 h-3.5" />
            Google, Outlook &amp; Additional Calendar Feeds (.ics)
          </div>

          {integrations.calendarFeeds.length > 0 && (
            <div className="space-y-2">
              {integrations.calendarFeeds.map((feed) => (
                <div
                  key={feed.id}
                  className="glass-row rounded-2xl px-3.5 py-2.5 flex items-center justify-between gap-2"
                >
                  <div className="min-w-0">
                    <div className="text-xs font-semibold truncate flex items-center gap-2">
                      <span>{feed.name}</span>
                      <span className="text-[10px] uppercase px-2 py-0.5 rounded-full bg-white/10 text-white/65">
                        {feed.provider}
                      </span>
                    </div>
                    <div className="text-[11px] text-white/45 truncate mt-0.5">{feed.url}</div>
                  </div>
                  <button
                    type="button"
                    onClick={() => void removeCalendarFeed(feed.id)}
                    className="p-1.5 rounded-xl bg-white/5 hover:bg-rose-500/25 text-white/65 hover:text-rose-200 transition shrink-0"
                    title="Remove feed"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              ))}
            </div>
          )}

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-2">
            <select
              className="glass-input rounded-2xl px-3 py-2 text-xs"
              value={newFeedProvider}
              onChange={(e) => setNewFeedProvider(e.target.value as any)}
            >
              <option value="google">Google Calendar</option>
              <option value="outlook">Outlook / M365</option>
              <option value="apple">Apple WebCal</option>
              <option value="ics">Other .ics Feed</option>
            </select>
            <input
              className="glass-input rounded-2xl px-3 py-2 text-xs sm:col-span-2"
              placeholder="Label (e.g. Work, Kids Sports, Flights)"
              value={newFeedName}
              onChange={(e) => setNewFeedName(e.target.value)}
            />
          </div>
          <div className="flex gap-2">
            <input
              className="glass-input flex-1 rounded-2xl px-3.5 py-2 text-xs"
              placeholder="Paste secret iCal / .ics address…"
              value={newFeedUrl}
              onChange={(e) => setNewFeedUrl(e.target.value)}
              onKeyDown={(e) => e.key === 'Enter' && void addCalendarFeed()}
            />
            <button
              type="button"
              onClick={() => void addCalendarFeed()}
              className="px-3.5 py-2 rounded-2xl glass-pill hover:bg-white/15 text-xs font-medium flex items-center gap-1 shrink-0"
            >
              <Plus className="w-3.5 h-3.5" /> Add Feed
            </button>
          </div>
        </div>

        {/* Option 3: Full iCloud CalDAV + CardDAV (collapsible) */}
        <div className="border-t border-white/10 pt-3">
          <button
            type="button"
            onClick={() => setShowFullIcloud(!showFullIcloud)}
            className="w-full flex items-center justify-between text-xs font-medium text-white/75 hover:text-white py-1"
          >
            <span className="flex items-center gap-2">
              <Lock className="w-3.5 h-3.5" />
              Full Apple iCloud Sync (Calendar, Reminders &amp; Contacts)
            </span>
            {showFullIcloud ? <ChevronUp className="w-4 h-4" /> : <ChevronDown className="w-4 h-4" />}
          </button>

          {showFullIcloud && (
            <div className="mt-3 space-y-3">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <input
                  type="email"
                  className="glass-input w-full rounded-2xl px-3.5 py-2.5 text-sm"
                  placeholder="Apple ID (you@icloud.com)"
                  value={cloud.appleId}
                  onChange={(e) => setCloud({ ...cloud, appleId: e.target.value })}
                />
                <input
                  type="password"
                  className="glass-input w-full rounded-2xl px-3.5 py-2.5 text-sm"
                  placeholder="App-Specific Password (xxxx-xxxx-xxxx-xxxx)"
                  value={cloud.appSpecificPassword}
                  onChange={(e) => setCloud({ ...cloud, appSpecificPassword: e.target.value })}
                />
              </div>

              <div className="flex flex-wrap gap-2">
                {[
                  { key: 'syncCalendar', label: 'Calendar' },
                  { key: 'syncReminders', label: 'Reminders' },
                  { key: 'syncContacts', label: 'Contacts' },
                ].map(({ key, label }) => {
                  const checked = Boolean((cloud as any)[key]);
                  return (
                    <button
                      key={key}
                      type="button"
                      onClick={() => setCloud({ ...cloud, [key]: !checked })}
                      className={`px-3.5 py-1.5 rounded-full text-xs font-medium border transition ${
                        checked
                          ? 'bg-white text-slate-950 border-white'
                          : 'bg-white/[0.05] text-white/70 border-white/15'
                      }`}
                    >
                      {label}
                    </button>
                  );
                })}
              </div>

              <p className="text-[11px] text-white/45 leading-relaxed">
                Generate an App-Specific Password at <span className="text-white/75">account.apple.com</span>{' '}
                → Sign-In &amp; Security. Stored strictly on your TV for {activeProfile.name}.
              </p>
            </div>
          )}
        </div>

        {/* Option 4: Personal Pinned Note & Smart Home / Extensions */}
        <div className="border-t border-white/10 pt-3.5 space-y-3">
          <div>
            <label className="text-xs text-white/70 flex items-center gap-1.5 font-medium mb-1.5">
              <StickyNote className="w-3.5 h-3.5" />
              Pinned TV Note (shown on {activeProfile.name}&apos;s Home Screen)
            </label>
            <div className="flex gap-2">
              <input
                className="glass-input flex-1 rounded-2xl px-3.5 py-2.5 text-sm"
                placeholder="e.g. Wi-Fi: Home5G · Dinner at 7pm · Pick up dry cleaning"
                value={integrations.pinnedNote}
                onChange={(e) =>
                  setIntegrations({ ...integrations, pinnedNote: e.target.value })
                }
                onKeyDown={(e) =>
                  e.key === 'Enter' && void handleSaveIntegrationsOnly(integrations)
                }
              />
              <button
                type="button"
                onClick={() => void handleSaveIntegrationsOnly(integrations)}
                className="px-4 py-2.5 rounded-2xl bg-white text-slate-950 hover:bg-white/90 font-semibold text-xs shrink-0 transition"
              >
                Pin
              </button>
              {integrations.pinnedNote.trim() && (
                <button
                  type="button"
                  onClick={() =>
                    void handleSaveIntegrationsOnly({ ...integrations, pinnedNote: '' })
                  }
                  className="px-3 py-2.5 rounded-2xl glass-pill hover:bg-white/15 text-xs text-white/80 shrink-0 transition"
                  title="Clear pinned note"
                >
                  Clear
                </button>
              )}
            </div>
          </div>

          <button
            type="button"
            onClick={() => setShowExtensions(!showExtensions)}
            className="w-full flex items-center justify-between text-xs font-medium text-white/75 hover:text-white py-1"
          >
            <span className="flex items-center gap-2">
              <Plug className="w-3.5 h-3.5" />
              Platform Extensions (Home Assistant &amp; News RSS)
            </span>
            {showExtensions ? <ChevronUp className="w-4 h-4" /> : <ChevronDown className="w-4 h-4" />}
          </button>

          {showExtensions && (
            <div className="space-y-2.5 pt-1">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                <input
                  className="glass-input w-full rounded-2xl px-3.5 py-2 text-xs"
                  placeholder="Home Assistant URL (http://homeassistant.local:8123)"
                  value={integrations.homeAssistantUrl}
                  onChange={(e) =>
                    setIntegrations({ ...integrations, homeAssistantUrl: e.target.value })
                  }
                  onBlur={() => void handleSaveIntegrationsOnly(integrations)}
                />
                <input
                  type="password"
                  className="glass-input w-full rounded-2xl px-3.5 py-2 text-xs"
                  placeholder="Long-Lived Access Token"
                  value={integrations.homeAssistantToken}
                  onChange={(e) =>
                    setIntegrations({ ...integrations, homeAssistantToken: e.target.value })
                  }
                  onBlur={() => void handleSaveIntegrationsOnly(integrations)}
                />
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                <input
                  className="glass-input w-full rounded-2xl px-3.5 py-2 text-xs"
                  placeholder="News / RSS Feed Name (e.g. CNA, BBC)"
                  value={integrations.rssFeedName}
                  onChange={(e) =>
                    setIntegrations({ ...integrations, rssFeedName: e.target.value })
                  }
                  onBlur={() => void handleSaveIntegrationsOnly(integrations)}
                />
                <input
                  className="glass-input w-full rounded-2xl px-3.5 py-2 text-xs"
                  placeholder="RSS Feed URL (https://...)"
                  value={integrations.rssFeedUrl}
                  onChange={(e) =>
                    setIntegrations({ ...integrations, rssFeedUrl: e.target.value })
                  }
                  onBlur={() => void handleSaveIntegrationsOnly(integrations)}
                />
              </div>
            </div>
          )}
        </div>

        {cloud.lastSyncStatus && cloud.lastSyncStatus !== 'Not configured yet' && (
          <div className="text-xs text-white/65 bg-white/[0.04] rounded-2xl px-3.5 py-2">
            {cloud.lastSyncStatus}
          </div>
        )}
      </div>

      {/* Upcoming Calendar Events */}
      <div className="glass-panel rounded-3xl p-5 space-y-3">
        <div className="flex items-center justify-between">
          <h3 className="font-semibold text-sm flex items-center gap-2">
            <Calendar className="w-4 h-4 text-white/85" />
            Upcoming Events ({activeProfile.name})
          </h3>
          <span className="text-xs text-white/45">{events.length}</span>
        </div>
        {events.length === 0 ? (
          <p className="text-xs text-white/50">
            No upcoming events synced for {activeProfile.name} yet.
          </p>
        ) : (
          <div className="space-y-2">
            {events.map((ev) => (
              <div key={ev.id} className="glass-row rounded-2xl p-3.5 flex items-center justify-between gap-3">
                <div className="min-w-0">
                  <div className="font-medium text-sm truncate">{ev.title}</div>
                  <div className="text-xs text-white/50 truncate mt-0.5">
                    {[ev.calendarName, ev.location].filter(Boolean).join(' · ')}
                  </div>
                </div>
                <span className="text-xs text-white/65 shrink-0">
                  {ev.isAllDay ? 'All Day' : ev.startTime}
                </span>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Reminders */}
      <div className="glass-panel rounded-3xl p-5 space-y-3">
        <h3 className="font-semibold text-sm flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 text-white/85" />
          Reminders ({activeProfile.name})
        </h3>
        <div className="flex gap-2">
          <input
            className="glass-input flex-1 rounded-2xl px-3.5 py-2 text-sm"
            placeholder={`Add a reminder for ${activeProfile.name}…`}
            value={newRem}
            onChange={(e) => setNewRem(e.target.value)}
            onKeyDown={async (e) => {
              if (e.key === 'Enter' && newRem.trim()) {
                await onAddReminder(newRem.trim(), 'Today');
                setNewRem('');
              }
            }}
          />
          <button
            onClick={async () => {
              if (!newRem.trim()) return;
              await onAddReminder(newRem.trim(), 'Today');
              setNewRem('');
            }}
            className="px-3.5 py-2 rounded-2xl bg-white text-slate-950 font-semibold text-xs flex items-center gap-1"
          >
            <Plus className="w-4 h-4" />
          </button>
        </div>

        <div className="space-y-2">
          {reminders.map((r) => (
            <div
              key={r.id}
              className="w-full glass-row rounded-2xl p-3 flex items-center gap-2.5"
            >
              <button
                onClick={() => onToggleReminder(r.id)}
                className="flex-1 text-left flex items-center gap-3 min-w-0"
              >
                {r.completed ? (
                  <CheckCircle2 className="w-4 h-4 text-white/50 shrink-0" />
                ) : (
                  <Circle className="w-4 h-4 text-white/70 shrink-0" />
                )}
                <span className={`text-sm flex-1 truncate ${r.completed ? 'line-through text-white/40' : ''}`}>
                  {r.title}
                </span>
                <span className="text-xs text-white/45 shrink-0">{r.dueDate}</span>
              </button>
              <button
                onClick={() => onDeleteReminder(r.id)}
                className="p-1.5 rounded-xl bg-white/5 hover:bg-rose-500/25 text-white/50 hover:text-rose-200 transition shrink-0"
                title="Delete reminder"
              >
                <Trash2 className="w-3.5 h-3.5" />
              </button>
            </div>
          ))}
        </div>
      </div>

      {/* Contacts (shown only if synced for this profile) */}
      {contacts.length > 0 && (
        <div className="glass-panel rounded-3xl p-5 space-y-3">
          <h3 className="font-semibold text-sm flex items-center gap-2">
            <Users className="w-4 h-4 text-white/85" />
            Apple Contacts ({contacts.length})
          </h3>
          <div className="space-y-2 max-h-60 overflow-y-auto">
            {contacts.map((c) => (
              <div
                key={c.id}
                className="glass-row rounded-2xl p-3 flex items-center justify-between gap-2"
              >
                <div className="min-w-0">
                  <div className="text-sm font-medium truncate">{c.fullName}</div>
                  <div className="text-xs text-white/50 truncate">
                    {c.birthday || c.email || 'Contact'}
                  </div>
                </div>
                <button
                  onClick={() => onCreateProfileFromContact(c)}
                  className="px-3 py-1.5 rounded-full bg-white/10 hover:bg-white/20 text-xs flex items-center gap-1 shrink-0"
                >
                  <UserPlus className="w-3.5 h-3.5" /> Add Profile
                </button>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
};
