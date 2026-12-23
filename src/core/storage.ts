import {
  type AppSettingsRecord,
  type AvailableUsernameRecord,
  type CheckedUsernameRecord,
  DEFAULT_APP_SETTINGS,
  type ErrorLogRecord,
  type GeneratorCheckpointRecord,
  type SearchConfigurationRecord,
  type SearchSessionRecord,
  type TargetConfigurationRecord,
  type TargetPlatform,
} from './types';

const DB_NAME = 'HandleProbeDB';
const DB_VERSION = 1;

export const STORES = {
  SESSIONS: 'SearchSessions',
  CHECKED: 'CheckedUsernames',
  AVAILABLE: 'AvailableUsernames',
  CONFIGS: 'SearchConfigurations',
  CHECKPOINTS: 'GeneratorCheckpoints',
  RETRY: 'RetryQueue',
  ERRORS: 'ErrorLogs',
  SETTINGS: 'AppSettings',
  TARGETS: 'TargetConfigurations',
} as const;

let dbPromise: Promise<IDBDatabase> | null = null;

function openDb(): Promise<IDBDatabase> {
  if (typeof indexedDB === 'undefined') {
    return Promise.reject(new Error('IndexedDB unavailable in this environment'));
  }
  if (dbPromise) return dbPromise;

  dbPromise = new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, DB_VERSION);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains(STORES.SESSIONS)) {
        const s = db.createObjectStore(STORES.SESSIONS, { keyPath: 'id' });
        s.createIndex('by_platform', 'platform', { unique: false });
        s.createIndex('by_startedAt', 'startedAt', { unique: false });
      }
      if (!db.objectStoreNames.contains(STORES.CHECKED)) {
        const s = db.createObjectStore(STORES.CHECKED, { keyPath: 'key' });
        s.createIndex('by_platform', 'platform', { unique: false });
        s.createIndex('by_checkedAt', 'checkedAt', { unique: false });
      }
      if (!db.objectStoreNames.contains(STORES.AVAILABLE)) {
        const s = db.createObjectStore(STORES.AVAILABLE, { keyPath: 'key' });
        s.createIndex('by_platform', 'platform', { unique: false });
        s.createIndex('by_status', 'status', { unique: false });
        s.createIndex('by_verifiedAt', 'verifiedAt', { unique: false });
      }
      if (!db.objectStoreNames.contains(STORES.CONFIGS)) {
        db.createObjectStore(STORES.CONFIGS, { keyPath: 'id' });
      }
      if (!db.objectStoreNames.contains(STORES.CHECKPOINTS)) {
        db.createObjectStore(STORES.CHECKPOINTS, { keyPath: 'key' });
      }
      if (!db.objectStoreNames.contains(STORES.RETRY)) {
        db.createObjectStore(STORES.RETRY, { keyPath: 'id' });
      }
      if (!db.objectStoreNames.contains(STORES.ERRORS)) {
        const s = db.createObjectStore(STORES.ERRORS, { keyPath: 'id' });
        s.createIndex('by_createdAt', 'createdAt', { unique: false });
      }
      if (!db.objectStoreNames.contains(STORES.SETTINGS)) {
        db.createObjectStore(STORES.SETTINGS, { keyPath: 'id' });
      }
      if (!db.objectStoreNames.contains(STORES.TARGETS)) {
        db.createObjectStore(STORES.TARGETS, { keyPath: 'platform' });
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error ?? new Error('Failed to open IndexedDB'));
  });

  return dbPromise;
}

function wrapRequest<T>(req: IDBRequest<T>): Promise<T> {
  return new Promise((resolve, reject) => {
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error ?? new Error('IndexedDB request failed'));
  });
}

function wrapTx(tx: IDBTransaction): Promise<void> {
  return new Promise((resolve, reject) => {
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error ?? new Error('IndexedDB transaction failed'));
    tx.onabort = () => reject(tx.error ?? new Error('IndexedDB transaction aborted'));
  });
}

const SETTINGS_CACHE_KEY = 'handleprobe_settings_v2';

export function loadAppSettingsSync(): AppSettingsRecord {
  if (typeof localStorage === 'undefined') return DEFAULT_APP_SETTINGS;
  try {
    const raw = localStorage.getItem(SETTINGS_CACHE_KEY);
    if (!raw) return DEFAULT_APP_SETTINGS;
    const parsed = JSON.parse(raw) as Partial<AppSettingsRecord>;
    return {
      ...DEFAULT_APP_SETTINGS,
      ...parsed,
      notifications: {
        ...DEFAULT_APP_SETTINGS.notifications,
        ...(parsed.notifications ?? {}),
      },
      id: 'global',
    };
  } catch {
    return DEFAULT_APP_SETTINGS;
  }
}

export async function loadAppSettings(): Promise<AppSettingsRecord> {
  try {
    const db = await openDb();
    const tx = db.transaction(STORES.SETTINGS, 'readonly');
    const row = await wrapRequest<AppSettingsRecord | undefined>(
      tx.objectStore(STORES.SETTINGS).get('global')
    );
    if (row) {
      try {
        if (typeof localStorage !== 'undefined') {
          localStorage.setItem(SETTINGS_CACHE_KEY, JSON.stringify(row));
        }
      } catch {
        // Ignore quota errors on cache mirror
      }
      return row;
    }
    return loadAppSettingsSync();
  } catch {
    return loadAppSettingsSync();
  }
}

export async function saveAppSettings(settings: AppSettingsRecord): Promise<void> {
  const payload: AppSettingsRecord = { ...settings, id: 'global', updatedAt: Date.now() };
  try {
    if (typeof localStorage !== 'undefined') {
      localStorage.setItem(SETTINGS_CACHE_KEY, JSON.stringify(payload));
    }
  } catch {
    // Ignore storage cache errors
  }
  const db = await openDb();
  const tx = db.transaction(STORES.SETTINGS, 'readwrite');
  tx.objectStore(STORES.SETTINGS).put(payload);
  await wrapTx(tx);
}

export async function loadCheckpoint(platform: TargetPlatform): Promise<GeneratorCheckpointRecord> {
  const fallback: GeneratorCheckpointRecord = {
    key: platform,
    platform,
    sessionId: '',
    currentLength: platform === 'telegram' ? 5 : 4,
    cursorIndex: '0',
    shuffleSeed: String(Date.now()),
    importIndex: 0,
    generatedCount: 0,
    updatedAt: Date.now(),
  };
  try {
    const db = await openDb();
    const tx = db.transaction(STORES.CHECKPOINTS, 'readonly');
    const row = await wrapRequest<GeneratorCheckpointRecord | undefined>(
      tx.objectStore(STORES.CHECKPOINTS).get(platform)
    );
    return row ?? fallback;
  } catch {
    return fallback;
  }
}

export async function saveCheckpoint(cp: GeneratorCheckpointRecord): Promise<void> {
  const db = await openDb();
  const tx = db.transaction(STORES.CHECKPOINTS, 'readwrite');
  tx.objectStore(STORES.CHECKPOINTS).put(cp);
  await wrapTx(tx);
}

export async function listAllResults(): Promise<AvailableUsernameRecord[]> {
  try {
    const db = await openDb();
    const tx = db.transaction(STORES.AVAILABLE, 'readonly');
    const all = await wrapRequest<AvailableUsernameRecord[]>(tx.objectStore(STORES.AVAILABLE).getAll());
    return all.sort((a, b) => b.verifiedAt - a.verifiedAt);
  } catch {
    return [];
  }
}

export async function upsertAvailableResults(records: AvailableUsernameRecord[]): Promise<void> {
  if (records.length === 0) return;
  const db = await openDb();
  const tx = db.transaction(STORES.AVAILABLE, 'readwrite');
  const store = tx.objectStore(STORES.AVAILABLE);
  for (const r of records) {
    store.put(r);
  }
  await wrapTx(tx);
}

export async function deleteResultsByKeys(keys: string[]): Promise<void> {
  if (keys.length === 0) return;
  const db = await openDb();
  const tx = db.transaction(STORES.AVAILABLE, 'readwrite');
  const store = tx.objectStore(STORES.AVAILABLE);
  for (const k of keys) {
    store.delete(k);
  }
  await wrapTx(tx);
}

export async function recordCheckedBatch(records: CheckedUsernameRecord[]): Promise<void> {
  if (records.length === 0) return;
  const db = await openDb();
  const tx = db.transaction(STORES.CHECKED, 'readwrite');
  const store = tx.objectStore(STORES.CHECKED);
  for (const r of records) {
    store.put(r);
  }
  await wrapTx(tx);
}

export async function getCheckedKeySet(platform: TargetPlatform): Promise<Set<string>> {
  try {
    const db = await openDb();
    const tx = db.transaction(STORES.CHECKED, 'readonly');
    const idx = tx.objectStore(STORES.CHECKED).index('by_platform');
    const rows = await wrapRequest<CheckedUsernameRecord[]>(idx.getAll(platform));
    return new Set(rows.map((r) => r.normalizedUsername));
  } catch {
    return new Set();
  }
}

export async function listCheckedHistory(limit = 500): Promise<CheckedUsernameRecord[]> {
  try {
    const db = await openDb();
    const tx = db.transaction(STORES.CHECKED, 'readonly');
    const all = await wrapRequest<CheckedUsernameRecord[]>(tx.objectStore(STORES.CHECKED).getAll());
    all.sort((a, b) => b.checkedAt - a.checkedAt);
    return all.slice(0, limit);
  } catch {
    return [];
  }
}

export async function countCheckedHistory(): Promise<number> {
  try {
    const db = await openDb();
    const tx = db.transaction(STORES.CHECKED, 'readonly');
    return await wrapRequest<number>(tx.objectStore(STORES.CHECKED).count());
  } catch {
    return 0;
  }
}

export async function saveSearchSession(session: SearchSessionRecord): Promise<void> {
  const db = await openDb();
  const tx = db.transaction(STORES.SESSIONS, 'readwrite');
  tx.objectStore(STORES.SESSIONS).put(session);
  await wrapTx(tx);
}

export async function listSearchSessions(): Promise<SearchSessionRecord[]> {
  try {
    const db = await openDb();
    const tx = db.transaction(STORES.SESSIONS, 'readonly');
    const rows = await wrapRequest<SearchSessionRecord[]>(tx.objectStore(STORES.SESSIONS).getAll());
    return rows.sort((a, b) => b.startedAt - a.startedAt);
  } catch {
    return [];
  }
}

export async function appendErrorLog(log: ErrorLogRecord): Promise<void> {
  const db = await openDb();
  const tx = db.transaction(STORES.ERRORS, 'readwrite');
  tx.objectStore(STORES.ERRORS).put(log);
  await wrapTx(tx);
}

export async function listErrorLogs(): Promise<ErrorLogRecord[]> {
  try {
    const db = await openDb();
    const tx = db.transaction(STORES.ERRORS, 'readonly');
    const rows = await wrapRequest<ErrorLogRecord[]>(tx.objectStore(STORES.ERRORS).getAll());
    return rows.sort((a, b) => b.createdAt - a.createdAt);
  } catch {
    return [];
  }
}

export async function saveSearchConfiguration(cfg: SearchConfigurationRecord): Promise<void> {
  const db = await openDb();
  const tx = db.transaction(STORES.CONFIGS, 'readwrite');
  tx.objectStore(STORES.CONFIGS).put(cfg);
  await wrapTx(tx);
}

export async function saveTargetConfiguration(target: TargetConfigurationRecord): Promise<void> {
  const db = await openDb();
  const tx = db.transaction(STORES.TARGETS, 'readwrite');
  tx.objectStore(STORES.TARGETS).put(target);
  await wrapTx(tx);
}

export async function clearHistoryStore(): Promise<void> {
  const db = await openDb();
  const tx = db.transaction(
    [STORES.CHECKED, STORES.SESSIONS, STORES.CHECKPOINTS, STORES.ERRORS, STORES.RETRY],
    'readwrite'
  );
  tx.objectStore(STORES.CHECKED).clear();
  tx.objectStore(STORES.SESSIONS).clear();
  tx.objectStore(STORES.CHECKPOINTS).clear();
  tx.objectStore(STORES.ERRORS).clear();
  tx.objectStore(STORES.RETRY).clear();
  await wrapTx(tx);
}

export async function clearResultsStore(): Promise<void> {
  const db = await openDb();
  const tx = db.transaction([STORES.AVAILABLE], 'readwrite');
  tx.objectStore(STORES.AVAILABLE).clear();
  await wrapTx(tx);
}

export async function getStorageEstimate(): Promise<{
  usageBytes: number;
  quotaBytes: number;
  lowStorage: boolean;
}> {
  if (typeof navigator !== 'undefined' && navigator.storage?.estimate) {
    try {
      const est = await navigator.storage.estimate();
      const usage = est.usage ?? 0;
      const quota = est.quota ?? 0;
      const ratio = quota > 0 ? usage / quota : 0;
      return {
        usageBytes: usage,
        quotaBytes: quota,
        lowStorage: ratio > 0.85,
      };
    } catch {
      return { usageBytes: 0, quotaBytes: 0, lowStorage: false };
    }
  }
  return { usageBytes: 0, quotaBytes: 0, lowStorage: false };
}
