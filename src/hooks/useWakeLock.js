import { useEffect, useRef } from 'react';

// Cached across mounts: one dynamic import, no repeated network/module work.
let keepAwakePromise = null;
const getKeepAwake = () => {
  if (!keepAwakePromise) {
    keepAwakePromise = import('@capacitor-community/keep-awake')
      .then((m) => m.KeepAwake ?? null)
      .catch(() => null);
  }
  return keepAwakePromise;
};

export const useWakeLock = () => {
  // Tracks which backend currently holds the lock: 'native' | 'web' | null.
  // A ref (not a closure-local) so unmount always releases the right backend,
  // even if it runs before the async request below settles.
  const heldRef = useRef(null);
  const sentinelRef = useRef(null);

  useEffect(() => {
    const requestWakeLock = async () => {
      // 1. Try Capacitor Native Plugin first
      const KeepAwake = await getKeepAwake();
      if (KeepAwake) {
        try {
          await KeepAwake.keepAwake();
          // Only claim the lock if this mount is still current.
          if (sentinelRef.current === requestWakeLock) heldRef.current = 'native';
          else await KeepAwake.allowSleep().catch(() => {});
          return;
        } catch {
          // Plugin present but failed — fall through to Web API
        }
      }

      // 2. Fallback to Web Wake Lock API
      if ('wakeLock' in navigator) {
        try {
          const sentinel = await navigator.wakeLock.request('screen');
          if (sentinelRef.current === requestWakeLock) {
            // Release any stale web sentinel before adopting the new one.
            if (heldRef.current && heldRef.current !== 'native') {
              try {
                await heldRef.current.release();
              } catch {
                /* ignore */
              }
            }
            heldRef.current = sentinel;
          } else {
            await sentinel.release().catch(() => {});
          }
        } catch {
          // Ignored (unsupported, denied, or hidden document)
        }
      }
    };

    const releaseWakeLock = async () => {
      // Invalidate pending requests so late resolutions release, not claim.
      sentinelRef.current = null;
      const held = heldRef.current;
      heldRef.current = null;
      if (held === 'native') {
        const KeepAwake = await getKeepAwake();
        try {
          await KeepAwake?.allowSleep();
        } catch {
          /* ignore */
        }
      } else if (held) {
        try {
          await held.release();
        } catch {
          /* ignore */
        }
      }
    };

    const handleVisibilityChange = () => {
      if (document.visibilityState === 'visible') {
        requestWakeLock();
      }
      // On hide the browser auto-releases web locks and re-request on
      // visible re-acquires; native KeepAwake persists by design.
    };

    sentinelRef.current = requestWakeLock;
    requestWakeLock();
    document.addEventListener('visibilitychange', handleVisibilityChange);

    return () => {
      releaseWakeLock();
      document.removeEventListener('visibilitychange', handleVisibilityChange);
    };
  }, []);
};
