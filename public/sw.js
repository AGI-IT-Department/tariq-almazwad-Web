const CACHE_NAME = 'tariq-almazwad-pwa-v53';
const REMINDER_CACHE = 'tariq-reminder-schedule-v2';
const REMINDER_SCHEDULE_KEY = '/__reminder_schedule__';
const REMINDER_FIRED_KEY = '/__reminder_fired__';
const REMINDER_CATCHUP_WINDOW_MINUTES = 120;

const PRECACHE_ASSETS = [
  '/manifest.json',
  '/icon-192.png',
  '/icon-512.png',
  '/apple-touch-icon.png',
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches
      .open(CACHE_NAME)
      .then((cache) => cache.addAll(PRECACHE_ASSETS))
      .then(() => self.skipWaiting())
      .catch(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) =>
        Promise.all(
          keys
            .filter((key) => key !== CACHE_NAME && key !== REMINDER_CACHE)
            .map((key) => caches.delete(key))
        )
      )
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  const { request } = event;
  if (request.method !== 'GET') return;

  const url = new URL(request.url);

  // Never cache Supabase REST API responses in SW cache; keep live data fresh
  if (url.hostname.includes('supabase.co') || url.pathname.includes('/rest/v1/')) {
    return;
  }

  // Network-first for HTML navigation requests with offline fallback to cached shell
  if (request.mode === 'navigate') {
    event.respondWith(
      fetch(request, { cache: 'no-store' })
        .then((response) => {
          if (response && response.ok) {
            const copy = response.clone();
            caches.open(CACHE_NAME).then((cache) => cache.put('/index.html', copy));
          }
          return response;
        })
        .catch(() => caches.match('/index.html'))
    );
    return;
  }

  // Network-first for JS/CSS/JSON so new deployments take effect immediately; cache-first for static media/fonts
  if (url.origin === self.location.origin) {
    const isCodeAsset =
      url.pathname.endsWith('.js') ||
      url.pathname.endsWith('.css') ||
      url.pathname.endsWith('.json') ||
      url.pathname.endsWith('.html');

    if (isCodeAsset) {
      event.respondWith(
        fetch(request)
          .then((response) => {
            if (response && response.ok && response.type === 'basic') {
              const copy = response.clone();
              caches.open(CACHE_NAME).then((cache) => cache.put(request, copy));
            }
            return response;
          })
          .catch(() => caches.match(request))
      );
      return;
    }

    event.respondWith(
      caches.match(request).then((cached) => {
        const networkFetch = fetch(request)
          .then((response) => {
            if (response && response.ok && response.type === 'basic') {
              const copy = response.clone();
              caches.open(CACHE_NAME).then((cache) => cache.put(request, copy));
            }
            return response;
          })
          .catch(() => cached);

        return cached || networkFetch;
      })
    );
  }
});

async function readCacheJson(key, fallback) {
  try {
    const cache = await caches.open(REMINDER_CACHE);
    const res = await cache.match(key);
    if (!res) return fallback;
    return await res.json();
  } catch {
    return fallback;
  }
}

async function writeCacheJson(key, value) {
  try {
    const cache = await caches.open(REMINDER_CACHE);
    await cache.put(
      key,
      new Response(JSON.stringify(value), {
        headers: { 'Content-Type': 'application/json' },
      })
    );
  } catch {
    // Ignore storage quota errors
  }
}

function getLocalTodayIso(date) {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

async function runBackgroundReminderCheck() {
  const schedule = await readCacheJson(REMINDER_SCHEDULE_KEY, null);
  if (!schedule || !schedule.enabled || !Array.isArray(schedule.items) || schedule.items.length === 0) return;

  const now = new Date();
  const todayIso = getLocalTodayIso(now);
  const nowMinutes = now.getHours() * 60 + now.getMinutes();
  const todayDayOfWeek = now.getDay() + 1; // 1=Sun..7=Sat

  const firedStore = await readCacheJson(REMINDER_FIRED_KEY, {});
  const todayPrefix = `${todayIso}:`;
  const nextFired = {};
  for (const k of Object.keys(firedStore)) {
    if (k.startsWith(todayPrefix)) nextFired[k] = true;
  }

  let changed = false;

  for (const item of schedule.items) {
    if (!item || typeof item.key !== 'string') continue;
    if (typeof item.dayOfWeek === 'number' && item.dayOfWeek !== todayDayOfWeek) {
      continue;
    }
    const targetMinutes = Number(item.hour) * 60 + Number(item.minute);
    const elapsed = nowMinutes - targetMinutes;
    if (elapsed < 0 || elapsed > REMINDER_CATCHUP_WINDOW_MINUTES) continue;

    const firedKey = `${todayIso}:${item.key}`;
    if (nextFired[firedKey]) continue;

    nextFired[firedKey] = true;
    changed = true;
    try {
      await self.registration.showNotification(
        item.title || 'تذكير تحدي طريق المزود ✨',
        {
          body: item.body || 'اضغط لفتح تحدي طريق المزود وتسجيل إنجازاتك اليومية.',
          icon: '/icon-192.png',
          badge: '/icon-192.png',
          dir: 'rtl',
          lang: 'ar',
          tag: `tariq-${item.key}-${todayIso}`,
        }
      );
    } catch {
      // Ignore permission denied errors in background
    }
  }

  if (changed) {
    await writeCacheJson(REMINDER_FIRED_KEY, nextFired);
  }
}

self.addEventListener('message', (event) => {
  const data = event.data;
  if (!data || typeof data !== 'object') return;

  if (data.type === 'SYNC_REMINDERS') {
    event.waitUntil(
      writeCacheJson(REMINDER_SCHEDULE_KEY, {
        enabled: Boolean(data.enabled),
        items: Array.isArray(data.items) ? data.items : [],
        updatedAt: Date.now(),
      })
    );
  } else if (data.type === 'MARK_REMINDER_FIRED' && data.todayIso && data.key) {
    event.waitUntil(
      (async () => {
        const firedStore = await readCacheJson(REMINDER_FIRED_KEY, {});
        const prefix = `${data.todayIso}:`;
        const pruned = {};
        for (const k of Object.keys(firedStore)) {
          if (k.startsWith(prefix)) pruned[k] = true;
        }
        pruned[`${data.todayIso}:${data.key}`] = true;
        await writeCacheJson(REMINDER_FIRED_KEY, pruned);
      })()
    );
  }
});

// Periodic Background Sync (supported in installed Chrome/Edge Android PWAs)
self.addEventListener('periodicsync', (event) => {
  if (event.tag === 'tariq-reminder-check') {
    event.waitUntil(runBackgroundReminderCheck());
  }
});

// Handle Web Push payloads when delivered by a Push Service
self.addEventListener('push', (event) => {
  let title = 'تحدي طريق المزود ✨';
  let body = 'تم اعتماد نقاط جديدة في رصيدك!';
  try {
    if (event.data) {
      const payload = event.data.json();
      if (payload.title) title = String(payload.title);
      if (payload.body) body = String(payload.body);
    }
  } catch {
    const text = event.data ? event.data.text() : '';
    if (text) body = text;
  }
  event.waitUntil(
    self.registration.showNotification(title, {
      body,
      icon: '/icon-192.png',
      badge: '/icon-192.png',
      dir: 'rtl',
      lang: 'ar',
      tag: 'tariq-almazwad-push',
    })
  );
});

// Focus or open the app when the user taps a notification
self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  event.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((clients) => {
      for (const client of clients) {
        if ('focus' in client) {
          return client.focus();
        }
      }
      if (self.clients.openWindow) {
        return self.clients.openWindow('/');
      }
      return undefined;
    })
  );
});
