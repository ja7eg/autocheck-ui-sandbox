import { ArrowRight, HardDrive, Info, ShieldAlert } from 'lucide-react';
import type { TranslationCatalog } from '../core/i18n';
import type {
  AppSettingsRecord,
  GeneratorCheckpointRecord,
  NavTab,
  SearchMode,
  SpeedMode,
  TargetPlatform,
} from '../core/types';

interface DashboardViewProps {
  strings: TranslationCatalog;
  settings: AppSettingsRecord;
  checkpoint: GeneratorCheckpointRecord;
  stats: {
    savedResults: number;
    checkedHistory: number;
    sessionsCount: number;
    errorsCount: number;
  };
  storageInfo: {
    usageBytes: number;
    quotaBytes: number;
    lowStorage: boolean;
  };
  onUpdateSettings: (patch: Partial<AppSettingsRecord>) => void;
  onNavigate: (tab: NavTab) => void;
}

function formatBytes(bytes: number): string {
  if (bytes <= 0) return '0 KB';
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  if (bytes < 1024 * 1024 * 1024) return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  return `${(bytes / (1024 * 1024 * 1024)).toFixed(2)} GB`;
}

export function DashboardView({
  strings,
  settings,
  checkpoint,
  stats,
  storageInfo,
  onUpdateSettings,
  onNavigate,
}: DashboardViewProps) {
  const usagePct =
    storageInfo.quotaBytes > 0
      ? Math.min(100, Math.round((storageInfo.usageBytes / storageInfo.quotaBytes) * 100))
      : 0;

  return (
    <div className="space-y-6">
      <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex items-start gap-3">
          <Info
            className="mt-0.5 h-5 w-5 shrink-0 text-indigo-600 dark:text-indigo-400"
            aria-hidden="true"
          />
          <div className="min-w-0 flex-1">
            <h1 className="text-base font-semibold text-slate-950 dark:text-slate-100">
              {strings.honestPlatformTitle}
            </h1>
            <p className="mt-1.5 text-sm leading-relaxed text-slate-600 dark:text-slate-400">
              {strings.honestPlatformBody}
            </p>
          </div>
        </div>
      </section>

      <section aria-labelledby="dashboard-overview-heading">
        <h2
          id="dashboard-overview-heading"
          className="mb-3 text-sm font-semibold uppercase tracking-wider text-slate-500 dark:text-slate-400"
        >
          {strings.dashboardOverview}
        </h2>
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <div className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
            <p className="text-xs font-medium text-slate-500 dark:text-slate-400">
              {strings.statTotalAvailable}
            </p>
            <p className="mt-2 font-mono text-2xl font-semibold tabular-nums text-emerald-600 dark:text-emerald-400">
              {stats.savedResults.toLocaleString()}
            </p>
          </div>
          <div className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
            <p className="text-xs font-medium text-slate-500 dark:text-slate-400">
              {strings.statTotalChecked}
            </p>
            <p className="mt-2 font-mono text-2xl font-semibold tabular-nums text-slate-950 dark:text-slate-100">
              {stats.checkedHistory.toLocaleString()}
            </p>
          </div>
          <div className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
            <p className="text-xs font-medium text-slate-500 dark:text-slate-400">
              {strings.statTotalSessions}
            </p>
            <p className="mt-2 font-mono text-2xl font-semibold tabular-nums text-slate-950 dark:text-slate-100">
              {stats.sessionsCount.toLocaleString()}
            </p>
          </div>
          <div className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
            <p className="text-xs font-medium text-slate-500 dark:text-slate-400">
              {strings.statErrorLogs}
            </p>
            <p className="mt-2 font-mono text-2xl font-semibold tabular-nums text-rose-600 dark:text-rose-400">
              {stats.errorsCount.toLocaleString()}
            </p>
          </div>
        </div>
      </section>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <section className="space-y-5 rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 lg:col-span-7">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
            <div>
              <label
                htmlFor="dash-platform"
                className="block text-xs font-medium text-slate-600 dark:text-slate-400"
              >
                {strings.colPlatform}
              </label>
              <select
                id="dash-platform"
                value={settings.activePlatform}
                onChange={(e) =>
                  onUpdateSettings({ activePlatform: e.target.value as TargetPlatform })
                }
                className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
              >
                <option value="instagram">{strings.platformInstagram}</option>
                <option value="telegram">{strings.platformTelegram}</option>
              </select>
            </div>

            <div>
              <label
                htmlFor="dash-search-mode"
                className="block text-xs font-medium text-slate-600 dark:text-slate-400"
              >
                {strings.searchModeLabel}
              </label>
              <select
                id="dash-search-mode"
                value={settings.searchMode}
                onChange={(e) =>
                  onUpdateSettings({ searchMode: e.target.value as SearchMode })
                }
                className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
              >
                <option value="CONTINUE">{strings.modeContinue}</option>
                <option value="SKIP_CHECKED">{strings.modeSkipChecked}</option>
                <option value="RESTART_FROM_ZERO">{strings.modeRestart}</option>
              </select>
            </div>

            <div>
              <label
                htmlFor="dash-speed-mode"
                className="block text-xs font-medium text-slate-600 dark:text-slate-400"
              >
                Speed
              </label>
              <select
                id="dash-speed-mode"
                value={settings.speedMode}
                onChange={(e) =>
                  onUpdateSettings({ speedMode: e.target.value as SpeedMode })
                }
                className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
              >
                <option value="STANDARD">{strings.speedStandard}</option>
                <option value="ADAPTIVE">{strings.speedAdaptive}</option>
              </select>
            </div>
          </div>

          <div className="border-t border-slate-200 pt-4 dark:border-slate-800">
            <div className="flex items-center justify-between text-xs">
              <span className="font-medium text-slate-600 dark:text-slate-400">
                {strings.activeSessionLabel}
              </span>
              <span className="font-mono tabular-nums text-slate-500 dark:text-slate-400">
                {checkpoint.platform.toUpperCase()} · L{checkpoint.currentLength} · cursor{' '}
                {checkpoint.cursorIndex}
              </span>
            </div>
            <p className="mt-1.5 font-mono text-xs tabular-nums text-slate-700 dark:text-slate-300">
              {checkpoint.generatedCount > 0
                ? `Generated ${checkpoint.generatedCount.toLocaleString()} · Updated ${new Date(
                    checkpoint.updatedAt
                  ).toLocaleString()}`
                : strings.noActiveSession}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-3 pt-1">
            <button
              type="button"
              onClick={() => onNavigate('generator')}
              className="inline-flex min-h-[40px] items-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white transition-colors hover:bg-indigo-700 dark:bg-indigo-500 dark:hover:bg-indigo-600"
            >
              <span>{strings.openGeneratorBtn}</span>
              <ArrowRight className="h-4 w-4" aria-hidden="true" />
            </button>
            <button
              type="button"
              onClick={() => onNavigate('results')}
              className="inline-flex min-h-[40px] items-center gap-2 rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-800 transition-colors hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100 dark:hover:bg-slate-700"
            >
              <span>{strings.openResultsBtn}</span>
            </button>
          </div>
        </section>

        <section className="space-y-4 rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 lg:col-span-5">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <HardDrive className="h-4 w-4 text-slate-500 dark:text-slate-400" aria-hidden="true" />
              <h3 className="text-sm font-semibold text-slate-950 dark:text-slate-100">
                {strings.storageQuotaLabel}
              </h3>
            </div>
            <span className="font-mono text-xs tabular-nums text-slate-600 dark:text-slate-400">
              {formatBytes(storageInfo.usageBytes)} / {formatBytes(storageInfo.quotaBytes)}
            </span>
          </div>

          <div className="h-2 w-full overflow-hidden rounded-full bg-slate-200 dark:bg-slate-800">
            <div
              className={`h-full rounded-full transition-all ${
                storageInfo.lowStorage ? 'bg-rose-500' : 'bg-indigo-600 dark:bg-indigo-400'
              }`}
              style={{ width: `${Math.max(2, usagePct)}%` }}
            />
          </div>

          {storageInfo.lowStorage && (
            <div className="flex items-center gap-2 rounded-lg border border-rose-300 bg-rose-50 p-3 text-xs text-rose-800 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-300">
              <ShieldAlert className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>{strings.storageLowWarning}</span>
            </div>
          )}

          <div className="border-t border-slate-200 pt-4 dark:border-slate-800">
            <h3 className="text-sm font-semibold text-slate-950 dark:text-slate-100">
              {strings.androidBuildSectionTitle}
            </h3>
            <p className="mt-1.5 text-xs leading-relaxed text-slate-600 dark:text-slate-400">
              {strings.androidCapabilitiesList}
            </p>
          </div>
        </section>
      </div>
    </div>
  );
}
