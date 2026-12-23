import { type ChangeEvent, useState } from 'react';
import { Download, Trash2, Upload } from 'lucide-react';
import type { TranslationCatalog } from '../core/i18n';
import type {
  AppLanguage,
  AppSettingsRecord,
  AppTheme,
  AvailableUsernameRecord,
  GeneratorConfig,
  OverlaySize,
  SearchMode,
  SpeedMode,
  TargetPlatform,
} from '../core/types';
import { ConfirmDialog } from './ConfirmDialog';

interface SettingsViewProps {
  strings: TranslationCatalog;
  settings: AppSettingsRecord;
  generatorConfig: GeneratorConfig;
  onUpdateSettings: (patch: Partial<AppSettingsRecord>) => void;
  onImportBundle: (bundle: {
    settings?: Partial<AppSettingsRecord>;
    generatorConfig?: Partial<GeneratorConfig>;
    records?: AvailableUsernameRecord[];
  }) => void;
  onClearHistory: () => Promise<void>;
  onClearResults: () => Promise<void>;
}

export function SettingsView({
  strings,
  settings,
  generatorConfig,
  onUpdateSettings,
  onImportBundle,
  onClearHistory,
  onClearResults,
}: SettingsViewProps) {
  const [confirmKind, setConfirmKind] = useState<'history' | 'results' | null>(null);
  const [syncNotice, setSyncNotice] = useState<string | null>(null);

  const handleExportConfig = () => {
    const payload = {
      schemaVersion: 2,
      exportedAt: new Date().toISOString(),
      settings,
      generatorConfig,
    };
    const blob = new Blob([JSON.stringify(payload, null, 2)], {
      type: 'application/json;charset=utf-8',
    });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = 'handleprobe-config.json';
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    setTimeout(() => URL.revokeObjectURL(url), 500);
    setSyncNotice('Exported handleprobe-config.json');
  };

  const handleImportFile = async (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const parsed = JSON.parse(await file.text()) as {
        settings?: Partial<AppSettingsRecord>;
        generatorConfig?: Partial<GeneratorConfig>;
        records?: AvailableUsernameRecord[];
      };
      onImportBundle(parsed);
      setSyncNotice(`Imported ${file.name}`);
    } catch {
      setSyncNotice('Invalid JSON file');
    }
    e.target.value = '';
  };

  return (
    <div className="space-y-6">
      <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <h1 className="text-lg font-semibold text-slate-950 dark:text-slate-100">
          {strings.settingsTitle}
        </h1>
        <p className="mt-1 text-xs leading-relaxed text-slate-600 dark:text-slate-400">
          {strings.settingsSubtitle}
        </p>

        <div className="mt-5 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <div>
            <label
              htmlFor="setting-language"
              className="block text-xs font-medium text-slate-600 dark:text-slate-400"
            >
              {strings.languageLabel}
            </label>
            <select
              id="setting-language"
              value={settings.language}
              onChange={(e) =>
                onUpdateSettings({ language: e.target.value as AppLanguage })
              }
              className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
            >
              <option value="uz">O‘zbekcha (UZ)</option>
              <option value="ru">Русский (RU)</option>
              <option value="en">English (EN)</option>
            </select>
          </div>

          <div>
            <label
              htmlFor="setting-theme"
              className="block text-xs font-medium text-slate-600 dark:text-slate-400"
            >
              {strings.themeLabel}
            </label>
            <select
              id="setting-theme"
              value={settings.theme}
              onChange={(e) => onUpdateSettings({ theme: e.target.value as AppTheme })}
              className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
            >
              <option value="dark">{strings.themeDark}</option>
              <option value="light">{strings.themeLight}</option>
            </select>
          </div>

          <div>
            <label
              htmlFor="setting-platform"
              className="block text-xs font-medium text-slate-600 dark:text-slate-400"
            >
              {strings.colPlatform}
            </label>
            <select
              id="setting-platform"
              value={settings.activePlatform}
              onChange={(e) =>
                onUpdateSettings({ activePlatform: e.target.value as TargetPlatform })
              }
              className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
            >
              <option value="instagram">{strings.platformInstagram}</option>
              <option value="telegram">{strings.platformTelegram}</option>
            </select>
          </div>

          <div>
            <label
              htmlFor="setting-search-mode"
              className="block text-xs font-medium text-slate-600 dark:text-slate-400"
            >
              {strings.searchModeLabel}
            </label>
            <select
              id="setting-search-mode"
              value={settings.searchMode}
              onChange={(e) =>
                onUpdateSettings({ searchMode: e.target.value as SearchMode })
              }
              className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
            >
              <option value="CONTINUE">{strings.modeContinue}</option>
              <option value="SKIP_CHECKED">{strings.modeSkipChecked}</option>
              <option value="RESTART_FROM_ZERO">{strings.modeRestart}</option>
            </select>
          </div>
        </div>
      </section>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <section className="space-y-4 rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <h2 className="text-base font-semibold text-slate-950 dark:text-slate-100">
            {strings.overlayPrefsTitle}
          </h2>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label
                htmlFor="setting-overlay-size"
                className="block text-xs font-medium text-slate-600 dark:text-slate-400"
              >
                {strings.overlaySizeLabel}
              </label>
              <select
                id="setting-overlay-size"
                value={settings.overlaySize}
                onChange={(e) =>
                  onUpdateSettings({ overlaySize: e.target.value as OverlaySize })
                }
                className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
              >
                <option value="compact">Compact</option>
                <option value="standard">Standard</option>
                <option value="large">Large</option>
              </select>
            </div>

            <div>
              <label
                htmlFor="setting-speed-mode"
                className="block text-xs font-medium text-slate-600 dark:text-slate-400"
              >
                Speed Mode
              </label>
              <select
                id="setting-speed-mode"
                value={settings.speedMode}
                onChange={(e) =>
                  onUpdateSettings({ speedMode: e.target.value as SpeedMode })
                }
                className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
              >
                <option value="STANDARD">{strings.speedStandard}</option>
                <option value="ADAPTIVE">{strings.speedAdaptive}</option>
              </select>
            </div>
          </div>

          <div>
            <div className="flex items-center justify-between text-xs">
              <label
                htmlFor="setting-transparency"
                className="font-medium text-slate-600 dark:text-slate-400"
              >
                {strings.overlayTransparencyLabel}
              </label>
              <span className="font-mono tabular-nums text-slate-700 dark:text-slate-300">
                {Math.round(settings.overlayTransparency * 100)}%
              </span>
            </div>
            <input
              id="setting-transparency"
              type="range"
              min={50}
              max={100}
              value={Math.round(settings.overlayTransparency * 100)}
              onChange={(e) =>
                onUpdateSettings({ overlayTransparency: Number(e.target.value) / 100 })
              }
              className="mt-2 w-full accent-indigo-600"
            />
          </div>

          <label className="flex items-center gap-2.5 pt-1 text-xs text-slate-700 dark:text-slate-300">
            <input
              type="checkbox"
              checked={settings.autoResumeOnUiReturn}
              onChange={(e) =>
                onUpdateSettings({ autoResumeOnUiReturn: e.target.checked })
              }
            />
            <span>{strings.autoResumeLabel}</span>
          </label>
        </section>

        <section className="space-y-4 rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <h2 className="text-base font-semibold text-slate-950 dark:text-slate-100">
            {strings.notificationsTitle}
          </h2>

          <div className="grid grid-cols-2 gap-2 text-xs">
            <label className="flex items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-800">
              <input
                type="checkbox"
                checked={settings.notifications.sound}
                onChange={(e) =>
                  onUpdateSettings({
                    notifications: { ...settings.notifications, sound: e.target.checked },
                  })
                }
              />
              <span>{strings.notifSoundLabel}</span>
            </label>

            <label className="flex items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-800">
              <input
                type="checkbox"
                checked={settings.notifications.vibration}
                onChange={(e) =>
                  onUpdateSettings({
                    notifications: { ...settings.notifications, vibration: e.target.checked },
                  })
                }
              />
              <span>{strings.notifVibrationLabel}</span>
            </label>

            <label className="flex items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-800">
              <input
                type="checkbox"
                checked={settings.notifications.onUsernameFound}
                onChange={(e) =>
                  onUpdateSettings({
                    notifications: {
                      ...settings.notifications,
                      onUsernameFound: e.target.checked,
                    },
                  })
                }
              />
              <span>Username Found</span>
            </label>

            <label className="flex items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-800">
              <input
                type="checkbox"
                checked={settings.notifications.onRateLimited}
                onChange={(e) =>
                  onUpdateSettings({
                    notifications: {
                      ...settings.notifications,
                      onRateLimited: e.target.checked,
                    },
                  })
                }
              />
              <span>Rate Limited</span>
            </label>

            <label className="flex items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-800">
              <input
                type="checkbox"
                checked={settings.notifications.onUiLost}
                onChange={(e) =>
                  onUpdateSettings({
                    notifications: { ...settings.notifications, onUiLost: e.target.checked },
                  })
                }
              />
              <span>UI Lost</span>
            </label>

            <label className="flex items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-800">
              <input
                type="checkbox"
                checked={settings.notifications.onNetworkLost}
                onChange={(e) =>
                  onUpdateSettings({
                    notifications: {
                      ...settings.notifications,
                      onNetworkLost: e.target.checked,
                    },
                  })
                }
              />
              <span>Network Lost</span>
            </label>
          </div>
        </section>
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <section className="space-y-3 rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <h2 className="text-base font-semibold text-slate-950 dark:text-slate-100">
            {strings.configSyncTitle}
          </h2>
          <div className="flex flex-wrap gap-3">
            <button
              type="button"
              onClick={handleExportConfig}
              className="inline-flex min-h-[38px] items-center gap-2 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-medium text-slate-800 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100 dark:hover:bg-slate-700"
            >
              <Download className="h-3.5 w-3.5" aria-hidden="true" />
              <span>{strings.exportConfigBtn}</span>
            </button>
            <label className="inline-flex min-h-[38px] cursor-pointer items-center gap-2 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-medium text-slate-800 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100 dark:hover:bg-slate-700">
              <Upload className="h-3.5 w-3.5" aria-hidden="true" />
              <span>{strings.importConfigBtn}</span>
              <input
                type="file"
                accept=".json,application/json"
                onChange={handleImportFile}
                className="sr-only"
              />
            </label>
          </div>
          {syncNotice && (
            <p className="font-mono text-xs text-indigo-600 dark:text-indigo-400">
              {syncNotice}
            </p>
          )}
        </section>

        <section className="space-y-3 rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <h2 className="text-base font-semibold text-slate-950 dark:text-slate-100">
            {strings.dangerZoneTitle}
          </h2>
          <div className="flex flex-wrap gap-3">
            <button
              type="button"
              onClick={() => setConfirmKind('history')}
              className="inline-flex min-h-[38px] items-center gap-2 rounded-lg border border-amber-300 bg-amber-50 px-3.5 py-2 text-xs font-semibold text-amber-800 hover:bg-amber-100 dark:border-amber-900/70 dark:bg-amber-950/40 dark:text-amber-300 dark:hover:bg-amber-950/70"
            >
              <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
              <span>{strings.clearHistoryBtn}</span>
            </button>
            <button
              type="button"
              onClick={() => setConfirmKind('results')}
              className="inline-flex min-h-[38px] items-center gap-2 rounded-lg border border-rose-300 bg-rose-50 px-3.5 py-2 text-xs font-semibold text-rose-800 hover:bg-rose-100 dark:border-rose-900/70 dark:bg-rose-950/40 dark:text-rose-300 dark:hover:bg-rose-950/70"
            >
              <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
              <span>{strings.clearResultsBtn}</span>
            </button>
          </div>
        </section>
      </div>

      <ConfirmDialog
        open={confirmKind !== null}
        title={
          confirmKind === 'history'
            ? strings.confirmClearHistoryTitle
            : strings.confirmClearResultsTitle
        }
        body={
          confirmKind === 'history'
            ? strings.confirmClearHistoryBody
            : strings.confirmClearResultsBody
        }
        confirmLabel={strings.confirmBtn}
        cancelLabel={strings.cancelBtn}
        onCancel={() => setConfirmKind(null)}
        onConfirm={async () => {
          const kind = confirmKind;
          setConfirmKind(null);
          if (kind === 'history') await onClearHistory();
          else if (kind === 'results') await onClearResults();
        }}
      />
    </div>
  );
}
