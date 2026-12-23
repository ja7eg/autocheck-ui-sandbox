import { useCallback, useEffect, useState } from 'react';
import { DashboardView } from './components/DashboardView';
import { GeneratorView } from './components/GeneratorView';
import { HistoryView } from './components/HistoryView';
import { ResultsView } from './components/ResultsView';
import { SettingsView } from './components/SettingsView';
import { TopBar } from './components/TopBar';
import {
  type GeneratedCandidateStep,
  generateCandidateBatch,
  normalizeGeneratorConfig,
} from './core/generator';
import { t } from './core/i18n';
import { formatResultsAsTxt } from './core/resultValidator';
import {
  clearHistoryStore,
  clearResultsStore,
  countCheckedHistory,
  deleteResultsByKeys,
  getCheckedKeySet,
  getStorageEstimate,
  listAllResults,
  listCheckedHistory,
  listErrorLogs,
  listSearchSessions,
  loadAppSettings,
  loadAppSettingsSync,
  loadCheckpoint,
  recordCheckedBatch,
  saveAppSettings,
  saveCheckpoint,
  saveSearchSession,
  upsertAvailableResults,
} from './core/storage';
import {
  type AppSettingsRecord,
  type AvailableUsernameRecord,
  type CheckedUsernameRecord,
  DEFAULT_APP_SETTINGS,
  DEFAULT_GENERATOR_CONFIG,
  type ErrorLogRecord,
  type GeneratorCheckpointRecord,
  type GeneratorConfig,
  type NavTab,
  type SearchSessionRecord,
} from './core/types';

export default function App() {
  const [activeTab, setActiveTab] = useState<NavTab>('dashboard');
  const [settings, setSettings] = useState<AppSettingsRecord>(() => {
    const initial = loadAppSettingsSync();
    if (typeof document !== 'undefined') {
      document.documentElement.classList.toggle('dark', initial.theme === 'dark');
      document.documentElement.lang = initial.language;
    }
    return initial;
  });
  const [generatorConfig, setGeneratorConfig] = useState<GeneratorConfig>(DEFAULT_GENERATOR_CONFIG);
  const [checkpoint, setCheckpoint] = useState<GeneratorCheckpointRecord>({
    key: 'instagram',
    platform: 'instagram',
    sessionId: '',
    currentLength: 4,
    cursorIndex: '0',
    shuffleSeed: '1',
    importIndex: 0,
    generatedCount: 0,
    updatedAt: Date.now(),
  });

  const [results, setResults] = useState<AvailableUsernameRecord[]>([]);
  const [sessions, setSessions] = useState<SearchSessionRecord[]>([]);
  const [checkedHistory, setCheckedHistory] = useState<CheckedUsernameRecord[]>([]);
  const [checkedTotalCount, setCheckedTotalCount] = useState(0);
  const [errorLogs, setErrorLogs] = useState<ErrorLogRecord[]>([]);
  const [storageInfo, setStorageInfo] = useState({
    usageBytes: 0,
    quotaBytes: 0,
    lowStorage: false,
  });

  const [batch, setBatch] = useState<GeneratedCandidateStep[]>([]);
  const [batchStats, setBatchStats] = useState({
    exhausted: false,
    skippedInvalid: 0,
    skippedDuplicates: 0,
  });

  const refreshWorkspace = useCallback(async (platformOverride?: 'instagram' | 'telegram') => {
    const loadedSettings = await loadAppSettings();
    const targetPlatform = platformOverride ?? loadedSettings.activePlatform;
    const [cp, resList, sessList, checkedList, checkedCount, errList, est] = await Promise.all([
      loadCheckpoint(targetPlatform),
      listAllResults(),
      listSearchSessions(),
      listCheckedHistory(500),
      countCheckedHistory(),
      listErrorLogs(),
      getStorageEstimate(),
    ]);
    setSettings(loadedSettings);
    setGeneratorConfig((prev) =>
      normalizeGeneratorConfig({
        ...prev,
        platform: targetPlatform,
      })
    );
    setCheckpoint(cp);
    setResults(resList);
    setSessions(sessList);
    setCheckedHistory(checkedList);
    setCheckedTotalCount(checkedCount);
    setErrorLogs(errList);
    setStorageInfo(est);
  }, []);

  useEffect(() => {
    void refreshWorkspace();
  }, [refreshWorkspace]);

  useEffect(() => {
    const root = document.documentElement;
    root.classList.toggle('dark', settings.theme === 'dark');
    root.lang = settings.language;
  }, [settings.theme, settings.language]);

  const strings = t(settings.language);

  const handleUpdateSettings = async (patch: Partial<AppSettingsRecord>) => {
    const next: AppSettingsRecord = {
      ...settings,
      ...patch,
      notifications: patch.notifications ?? settings.notifications,
      updatedAt: Date.now(),
    };
    setSettings(next);
    await saveAppSettings(next);
    if (patch.activePlatform && patch.activePlatform !== settings.activePlatform) {
      const nextPlatform = patch.activePlatform;
      setGeneratorConfig((prev) =>
        normalizeGeneratorConfig({
          ...prev,
          platform: nextPlatform,
          minLength: nextPlatform === 'telegram' ? Math.max(5, prev.minLength) : Math.max(4, prev.minLength),
          maxLength: Math.max(nextPlatform === 'telegram' ? 5 : 4, prev.maxLength),
        })
      );
      const cp = await loadCheckpoint(nextPlatform);
      setCheckpoint(cp);
    }
  };

  const handleGeneratorConfigChange = async (next: GeneratorConfig) => {
    const norm = normalizeGeneratorConfig(next);
    setGeneratorConfig(norm);
    if (norm.platform !== settings.activePlatform) {
      await handleUpdateSettings({ activePlatform: norm.platform });
    }
  };

  const handleGenerateBatch = async (batchSize: number) => {
    const norm = normalizeGeneratorConfig(generatorConfig);
    const sessionId = `web-${Date.now()}`;

    let activeCp = await loadCheckpoint(norm.platform);
    if (settings.searchMode === 'RESTART_FROM_ZERO') {
      activeCp = {
        key: norm.platform,
        platform: norm.platform,
        sessionId,
        currentLength: norm.minLength,
        cursorIndex: '0',
        shuffleSeed: String(Date.now()),
        importIndex: 0,
        generatedCount: 0,
        updatedAt: Date.now(),
      };
    }

    const skipSet =
      settings.searchMode === 'SKIP_CHECKED' ? await getCheckedKeySet(norm.platform) : undefined;

    const output = generateCandidateBatch(norm, activeCp, {
      batchSize,
      skipSet,
      sessionId,
    });

    setBatch(output.items);
    setBatchStats({
      exhausted: output.exhausted,
      skippedInvalid: output.skippedInvalid,
      skippedDuplicates: output.skippedDuplicates,
    });
    setCheckpoint(output.nextCheckpoint);
    await saveCheckpoint(output.nextCheckpoint);

    if (output.items.length > 0) {
      const now = Date.now();
      const checkedRows: CheckedUsernameRecord[] = output.items.map((item) => ({
        key: `${norm.platform}:${item.username}`,
        platform: norm.platform,
        username: item.username,
        normalizedUsername: item.username,
        status: 'UNKNOWN',
        sessionId,
        checkedAt: now,
        source: norm.useImportedList ? 'import' : 'generator',
      }));
      await recordCheckedBatch(checkedRows);

      const sessionRow: SearchSessionRecord = {
        id: sessionId,
        platform: norm.platform,
        searchMode: settings.searchMode,
        speedMode: settings.speedMode,
        state: 'COMPLETED',
        startedAt: now,
        updatedAt: now,
        endedAt: now,
        generatedCount: output.items.length,
        checkedCount: 0,
        availableCount: 0,
        takenCount: 0,
        invalidCount: output.skippedInvalid,
        unknownCount: output.items.length,
        skippedDuplicatesCount: output.skippedDuplicates,
        errorCount: 0,
        currentUsername: output.items[output.items.length - 1].username,
        configSnapshotJson: JSON.stringify(norm),
      };
      await saveSearchSession(sessionRow);
      await refreshWorkspace(norm.platform);
    }
  };

  const handleResetCursor = async () => {
    const norm = normalizeGeneratorConfig(generatorConfig);
    const fresh: GeneratorCheckpointRecord = {
      key: norm.platform,
      platform: norm.platform,
      sessionId: '',
      currentLength: norm.minLength,
      cursorIndex: '0',
      shuffleSeed: String(Date.now()),
      importIndex: 0,
      generatedCount: 0,
      updatedAt: Date.now(),
    };
    setCheckpoint(fresh);
    setBatch([]);
    await saveCheckpoint(fresh);
  };

  const handleSaveBatchAsUnknown = async () => {
    if (batch.length === 0) return;
    const now = Date.now();
    const records: AvailableUsernameRecord[] = batch.map((b) => ({
      key: `${generatorConfig.platform}:${b.username}`,
      platform: generatorConfig.platform,
      username: b.username,
      normalizedUsername: b.username,
      length: b.length,
      status: 'UNKNOWN',
      isFavorite: false,
      sessionId: checkpoint.sessionId || `web-${now}`,
      patternTag: b.patternTag,
      verifiedAt: now,
      notes: 'Generated in Web Console (awaiting Android native verification)',
    }));
    await upsertAvailableResults(records);
    await refreshWorkspace(generatorConfig.platform);
  };

  const handleAddManualRecord = async (record: AvailableUsernameRecord) => {
    await upsertAvailableResults([record]);
    await refreshWorkspace(settings.activePlatform);
  };

  const handleToggleFavorite = async (key: string) => {
    const target = results.find((r) => r.key === key);
    if (!target) return;
    await upsertAvailableResults([{ ...target, isFavorite: !target.isFavorite }]);
    await refreshWorkspace(settings.activePlatform);
  };

  const handleDeleteResultKeys = async (keys: string[]) => {
    await deleteResultsByKeys(keys);
    await refreshWorkspace(settings.activePlatform);
  };

  const handleQuickExport = () => {
    const content = formatResultsAsTxt(results);
    const blob = new Blob([content], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = 'handleprobe-results.txt';
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    setTimeout(() => URL.revokeObjectURL(url), 500);
  };

  const handleImportBundle = async (bundle: {
    settings?: Partial<AppSettingsRecord>;
    generatorConfig?: Partial<GeneratorConfig>;
    records?: AvailableUsernameRecord[];
  }) => {
    if (bundle.settings) {
      await handleUpdateSettings(bundle.settings);
    }
    if (bundle.generatorConfig) {
      setGeneratorConfig((prev) => normalizeGeneratorConfig({ ...prev, ...bundle.generatorConfig }));
    }
    if (Array.isArray(bundle.records) && bundle.records.length > 0) {
      await upsertAvailableResults(bundle.records);
    }
    await refreshWorkspace();
  };

  const handleClearHistory = async () => {
    await clearHistoryStore();
    await refreshWorkspace(settings.activePlatform);
  };

  const handleClearResults = async () => {
    await clearResultsStore();
    await refreshWorkspace(settings.activePlatform);
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50 text-slate-900 dark:bg-slate-950 dark:text-slate-100">
      <TopBar
        activeTab={activeTab}
        onSelectTab={setActiveTab}
        savedResultsCount={results.length}
        onQuickExport={handleQuickExport}
        strings={strings}
      />

      <main className="mx-auto w-full max-w-[1360px] flex-1 px-4 py-6 sm:px-6">
        {activeTab === 'dashboard' && (
          <DashboardView
            strings={strings}
            settings={settings}
            checkpoint={checkpoint}
            stats={{
              savedResults: results.length,
              checkedHistory: checkedTotalCount,
              sessionsCount: sessions.length,
              errorsCount: errorLogs.length,
            }}
            storageInfo={storageInfo}
            onUpdateSettings={handleUpdateSettings}
            onNavigate={setActiveTab}
          />
        )}

        {activeTab === 'generator' && (
          <GeneratorView
            strings={strings}
            config={generatorConfig}
            searchMode={settings.searchMode}
            checkpoint={checkpoint}
            batch={batch}
            batchStats={batchStats}
            onConfigChange={handleGeneratorConfigChange}
            onGenerateBatch={handleGenerateBatch}
            onResetCursor={handleResetCursor}
            onSaveBatchAsUnknown={handleSaveBatchAsUnknown}
          />
        )}

        {activeTab === 'results' && (
          <ResultsView
            strings={strings}
            results={results}
            onAddManualRecord={handleAddManualRecord}
            onToggleFavorite={handleToggleFavorite}
            onDeleteKeys={handleDeleteResultKeys}
          />
        )}

        {activeTab === 'history' && (
          <HistoryView
            strings={strings}
            sessions={sessions}
            checkedHistory={checkedHistory}
            errorLogs={errorLogs}
          />
        )}

        {activeTab === 'settings' && (
          <SettingsView
            strings={strings}
            settings={settings}
            generatorConfig={generatorConfig}
            onUpdateSettings={handleUpdateSettings}
            onImportBundle={handleImportBundle}
            onClearHistory={handleClearHistory}
            onClearResults={handleClearResults}
          />
        )}
      </main>
    </div>
  );
}
