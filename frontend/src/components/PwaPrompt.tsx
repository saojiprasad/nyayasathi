import { useEffect, useState } from 'react';
import { Download, RefreshCw, WifiOff, X } from 'lucide-react';
import { registerSW } from 'virtual:pwa-register';
import { Button } from './ui';

export function PwaPrompt() {
  const [offline, setOffline] = useState(!navigator.onLine);
  const [updateReady, setUpdateReady] = useState(false);
  const [dismissed, setDismissed] = useState(false);
  const [update, setUpdate] = useState<((reload?: boolean) => Promise<void>) | null>(null);
  useEffect(() => {
    const online = () => setOffline(false);
    const offlineHandler = () => setOffline(true);
    window.addEventListener('online', online);
    window.addEventListener('offline', offlineHandler);
    const updateSW = registerSW({ onNeedRefresh() { setUpdateReady(true); } });
    setUpdate(() => updateSW);
    return () => { window.removeEventListener('online', online); window.removeEventListener('offline', offlineHandler); };
  }, []);
  if ((!offline && !updateReady) || dismissed) return null;
  return <div className="pwa-prompt" role="status"><span>{offline ? <WifiOff /> : <Download />}</span><div><strong>{offline ? 'You’re offline' : 'An update is ready'}</strong><p>{offline ? 'Previously opened content may still work.' : 'Refresh to use the latest NyayaSathi version.'}</p></div>{updateReady && <Button size="sm" onClick={() => void update?.(true)}><RefreshCw /> Refresh</Button>}<button aria-label="Dismiss notification" onClick={() => setDismissed(true)}><X /></button></div>;
}
