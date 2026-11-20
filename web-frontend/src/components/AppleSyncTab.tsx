import React, { useState } from 'react';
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
} from 'lucide-react';
import type {
  CalendarEvent,
  ContactItem,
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
  onCreateProfileFromContact: (contact: ContactItem) => Promise<void>;
}

export const AppleSyncTab: React.FC<Props> = ({
  activeProfile,
  events,
  reminders,
  contacts,
  onSaveProfile,
  onSyncApple,
  onAddReminder,
  onToggleReminder,
  onCreateProfileFromContact,
}) => {
  const [cloud, setCloud] = useState(activeProfile.appleCloud);
  const [syncing, setSyncing] = useState(false);
  const [showFullIcloud, setShowFullIcloud] = useState(
    Boolean(activeProfile.appleCloud.appleId)
  );
  const [newRem, setNewRem] = useState('');

  const handleSaveAndSync = async () => {
    setSyncing(true);
    try {
      await onSaveProfile({ ...activeProfile, appleCloud: { ...cloud, enabled: true } });
      await onSyncApple();
    } finally {
      setSyncing(false);
    }
  };

  return (
    <div className="space-y-5">
      {/* Calendar & iCloud Sync Card */}
      <div className="glass-panel rounded-3xl p-5 space-y-4">
        <div className="flex items-center justify-between gap-3">
          <div>
            <h2 className="font-semibold text-base">Calendar &amp; iCloud</h2>
            <p className="text-xs text-white/55 mt-0.5">
              Syncs to {activeProfile.name}&apos;s TV Home &amp; Control Center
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

        {/* Option 2: Full iCloud CalDAV + CardDAV (collapsible) */}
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
                → Sign-In &amp; Security. Stored strictly on your TV.
              </p>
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
            Upcoming Events
          </h3>
          <span className="text-xs text-white/45">{events.length}</span>
        </div>
        {events.length === 0 ? (
          <p className="text-xs text-white/50">No upcoming events synced yet.</p>
        ) : (
          <div className="space-y-2">
            {events.map((ev) => (
              <div key={ev.id} className="glass-row rounded-2xl p-3.5 flex items-center justify-between gap-3">
                <div className="min-w-0">
                  <div className="font-medium text-sm truncate">{ev.title}</div>
                  {ev.location && (
                    <div className="text-xs text-white/50 truncate mt-0.5">{ev.location}</div>
                  )}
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
          Reminders
        </h3>
        <div className="flex gap-2">
          <input
            className="glass-input flex-1 rounded-2xl px-3.5 py-2 text-sm"
            placeholder="Add a reminder to your TV…"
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
            <button
              key={r.id}
              onClick={() => onToggleReminder(r.id)}
              className="w-full glass-row rounded-2xl p-3 text-left flex items-center gap-3"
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
          ))}
        </div>
      </div>

      {/* Contacts (shown only if synced) */}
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
