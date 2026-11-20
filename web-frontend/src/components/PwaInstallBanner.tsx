import React, { useEffect, useState } from 'react';
import { Download, Share, X, Smartphone } from 'lucide-react';

interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>;
}

export const PwaInstallBanner: React.FC<{ sessionProfileName?: string }> = ({
  sessionProfileName,
}) => {
  const [deferredPrompt, setDeferredPrompt] = useState<BeforeInstallPromptEvent | null>(null);
  const [dismissed, setDismissed] = useState<boolean>(
    () => localStorage.getItem('acetv_pwa_dismissed') === '1'
  );

  const isStandalone =
    window.matchMedia('(display-mode: standalone)').matches ||
    Boolean((window.navigator as any).standalone);

  const isIos = /iphone|ipad|ipod/i.test(window.navigator.userAgent);

  useEffect(() => {
    const handler = (e: Event) => {
      e.preventDefault();
      setDeferredPrompt(e as BeforeInstallPromptEvent);
    };
    window.addEventListener('beforeinstallprompt', handler);
    return () => window.removeEventListener('beforeinstallprompt', handler);
  }, []);

  if (isStandalone || dismissed) return null;
  if (!deferredPrompt && !isIos) return null;

  const dismiss = () => {
    localStorage.setItem('acetv_pwa_dismissed', '1');
    setDismissed(true);
  };

  const handleInstall = async () => {
    if (!deferredPrompt) return;
    await deferredPrompt.prompt();
    await deferredPrompt.userChoice;
    setDeferredPrompt(null);
  };

  return (
    <div className="mb-5 glass-panel rounded-2xl px-4 py-3 flex items-center justify-between gap-3 border-sky-400/35">
      <div className="flex items-center gap-3 min-w-0">
        <div className="w-9 h-9 rounded-xl bg-sky-500/20 border border-sky-400/30 flex items-center justify-center shrink-0">
          <Smartphone className="w-4 h-4 text-sky-300" />
        </div>
        <div className="min-w-0">
          <div className="text-xs font-semibold text-white">
            Save ACE TV Companion as an App
            {sessionProfileName ? ` (${sessionProfileName}'s Session)` : ''}
          </div>
          {isIos && !deferredPrompt ? (
            <div className="text-[11px] text-slate-300 flex items-center gap-1 flex-wrap mt-0.5">
              <span>Tap</span>
              <Share className="w-3 h-3 text-sky-300 inline" />
              <span className="text-sky-200 font-medium">Share → Add to Home Screen</span>
              <span>for one-tap TV control anytime.</span>
            </div>
          ) : (
            <div className="text-[11px] text-slate-300 mt-0.5">
              Install to your home screen for instant remote, photo upload &amp; profile control.
            </div>
          )}
        </div>
      </div>

      <div className="flex items-center gap-2 shrink-0">
        {deferredPrompt && (
          <button
            onClick={handleInstall}
            className="px-3 py-1.5 rounded-xl bg-sky-500 hover:bg-sky-400 text-slate-950 font-semibold text-xs flex items-center gap-1.5 transition"
          >
            <Download className="w-3.5 h-3.5" /> Install
          </button>
        )}
        <button
          onClick={dismiss}
          className="p-1.5 rounded-lg hover:bg-white/10 text-slate-400"
          aria-label="Dismiss"
        >
          <X className="w-4 h-4" />
        </button>
      </div>
    </div>
  );
};
