import { type ChangeEvent, useMemo, useState } from 'react';
import { Copy, Download, Play, RotateCcw, Save, Upload } from 'lucide-react';
import {
  computeExactSpace,
  formatCompactBigInt,
  maxLengthForPlatform,
  minLengthForPlatform,
  normalizeGeneratorConfig,
  parseImportedUsernameList,
} from '../core/generator';
import type { TranslationCatalog } from '../core/i18n';
import type {
  GeneratedCandidateStep,
} from '../core/generator';
import type {
  GeneratorCheckpointRecord,
  GeneratorConfig,
  OrderMode,
  SearchMode,
  TargetPlatform,
} from '../core/types';

interface GeneratorViewProps {
  strings: TranslationCatalog;
  config: GeneratorConfig;
  searchMode: SearchMode;
  checkpoint: GeneratorCheckpointRecord;
  batch: GeneratedCandidateStep[];
  batchStats: {
    exhausted: boolean;
    skippedInvalid: number;
    skippedDuplicates: number;
  };
  onConfigChange: (next: GeneratorConfig) => void;
  onGenerateBatch: (batchSize: number) => void;
  onResetCursor: () => void;
  onSaveBatchAsUnknown: () => void;
}

export function GeneratorView({
  strings,
  config,
  searchMode,
  checkpoint,
  batch,
  batchStats,
  onConfigChange,
  onGenerateBatch,
  onResetCursor,
  onSaveBatchAsUnknown,
}: GeneratorViewProps) {
  const [batchSize, setBatchSize] = useState(100);
  const [importText, setImportText] = useState(config.importedList.join('\n'));
  const [copiedHandle, setCopiedHandle] = useState<string | null>(null);

  const normalized = useMemo(() => normalizeGeneratorConfig(config), [config]);
  const totalSpace = useMemo(() => computeExactSpace(normalized), [normalized]);
  const minBound = minLengthForPlatform(normalized.platform);
  const maxBound = maxLengthForPlatform(normalized.platform);

  const handlePlatformSwitch = (platform: TargetPlatform) => {
    const nextMin = platform === 'telegram' ? Math.max(5, normalized.minLength) : Math.max(4, normalized.minLength);
    const nextMax = Math.max(nextMin, Math.min(maxLengthForPlatform(platform), normalized.maxLength));
    onConfigChange(
      normalizeGeneratorConfig({
        ...normalized,
        platform,
        minLength: nextMin,
        maxLength: nextMax,
        includeDot: platform === 'telegram' ? false : normalized.includeDot,
      })
    );
  };

  const handleFileImport = async (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const text = await file.text();
    const parsed = parseImportedUsernameList(text);
    setImportText(parsed.join('\n'));
    onConfigChange({
      ...normalized,
      useImportedList: true,
      importedList: parsed,
    });
    e.target.value = '';
  };

  const handleExportBatchTxt = () => {
    const body =
      batch.length > 0
        ? `${batch.map((b) => b.username).join('\n')}\n`
        : '# HandleProbe — empty batch\n';
    const blob = new Blob([body], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `handleprobe-${normalized.platform}-batch.txt`;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    setTimeout(() => URL.revokeObjectURL(url), 500);
  };

  const handleCopy = async (username: string) => {
    try {
      await navigator.clipboard.writeText(username);
      setCopiedHandle(username);
      setTimeout(() => setCopiedHandle(null), 1500);
    } catch {
      // Clipboard blocked in restricted context
    }
  };

  return (
    <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
      <section className="space-y-5 rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 lg:col-span-5">
        <div>
          <h1 className="text-lg font-semibold text-slate-950 dark:text-slate-100">
            {strings.generatorTitle}
          </h1>
          <p className="mt-1 text-xs leading-relaxed text-slate-600 dark:text-slate-400">
            {strings.generatorSubtitle}
          </p>
        </div>

        <div className="grid grid-cols-2 gap-2">
          {(['instagram', 'telegram'] as const).map((platform) => {
            const active = normalized.platform === platform;
            return (
              <button
                key={platform}
                type="button"
                onClick={() => handlePlatformSwitch(platform)}
                className={`min-h-[40px] rounded-lg border px-3 py-2 text-xs font-semibold transition-colors ${
                  active
                    ? 'border-indigo-600 bg-indigo-600 text-white dark:border-indigo-500 dark:bg-indigo-500'
                    : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-300 dark:hover:bg-slate-800'
                }`}
              >
                {platform === 'instagram' ? strings.platformInstagram : strings.platformTelegram}
              </button>
            );
          })}
        </div>

        <div className="grid grid-cols-2 gap-2 border-b border-slate-200 pb-3 dark:border-slate-800">
          <button
            type="button"
            onClick={() => onConfigChange({ ...normalized, useImportedList: false })}
            className={`min-h-[36px] rounded-lg px-3 py-1.5 text-xs font-medium transition-colors ${
              !normalized.useImportedList
                ? 'bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-950'
                : 'text-slate-600 hover:bg-slate-100 dark:text-slate-400 dark:hover:bg-slate-800'
            }`}
          >
            {strings.patternBuilderTab}
          </button>
          <button
            type="button"
            onClick={() => onConfigChange({ ...normalized, useImportedList: true })}
            className={`min-h-[36px] rounded-lg px-3 py-1.5 text-xs font-medium transition-colors ${
              normalized.useImportedList
                ? 'bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-950'
                : 'text-slate-600 hover:bg-slate-100 dark:text-slate-400 dark:hover:bg-slate-800'
            }`}
          >
            {strings.importListTab}
          </button>
        </div>

        {!normalized.useImportedList ? (
          <div className="space-y-4">
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label
                  htmlFor="gen-min-len"
                  className="block text-xs font-medium text-slate-600 dark:text-slate-400"
                >
                  {strings.minLengthLabel} ({minBound}–{maxBound})
                </label>
                <input
                  id="gen-min-len"
                  type="number"
                  min={minBound}
                  max={maxBound}
                  value={normalized.minLength}
                  onChange={(e) =>
                    onConfigChange(
                      normalizeGeneratorConfig({
                        ...normalized,
                        minLength: Number(e.target.value),
                      })
                    )
                  }
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm tabular-nums text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
                />
              </div>

              <div>
                <label
                  htmlFor="gen-max-len"
                  className="block text-xs font-medium text-slate-600 dark:text-slate-400"
                >
                  {strings.maxLengthLabel} ({normalized.minLength}–{maxBound})
                </label>
                <input
                  id="gen-max-len"
                  type="number"
                  min={normalized.minLength}
                  max={maxBound}
                  value={normalized.maxLength}
                  onChange={(e) =>
                    onConfigChange(
                      normalizeGeneratorConfig({
                        ...normalized,
                        maxLength: Number(e.target.value),
                      })
                    )
                  }
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm tabular-nums text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
                />
              </div>
            </div>

            <div className="grid grid-cols-2 gap-2 text-xs">
              <label className="flex items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-800">
                <input
                  type="checkbox"
                  checked={normalized.includeLowercase}
                  onChange={(e) =>
                    onConfigChange({ ...normalized, includeLowercase: e.target.checked })
                  }
                />
                <span>{strings.charsetLetters}</span>
              </label>

              <label className="flex items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-800">
                <input
                  type="checkbox"
                  checked={normalized.includeDigits}
                  onChange={(e) =>
                    onConfigChange({ ...normalized, includeDigits: e.target.checked })
                  }
                />
                <span>{strings.charsetDigits}</span>
              </label>

              <label className="flex items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-800">
                <input
                  type="checkbox"
                  checked={normalized.includeUnderscore}
                  onChange={(e) =>
                    onConfigChange({ ...normalized, includeUnderscore: e.target.checked })
                  }
                />
                <span>{strings.charsetUnderscore}</span>
              </label>

              {normalized.platform === 'instagram' && (
                <label className="flex items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-800">
                  <input
                    type="checkbox"
                    checked={normalized.includeDot}
                    onChange={(e) =>
                      onConfigChange({ ...normalized, includeDot: e.target.checked })
                    }
                  />
                  <span>{strings.charsetDot}</span>
                </label>
              )}
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label
                  htmlFor="gen-prefix"
                  className="block text-xs font-medium text-slate-600 dark:text-slate-400"
                >
                  {strings.prefixLabel}
                </label>
                <input
                  id="gen-prefix"
                  type="text"
                  value={normalized.prefix}
                  onChange={(e) =>
                    onConfigChange(
                      normalizeGeneratorConfig({ ...normalized, prefix: e.target.value })
                    )
                  }
                  placeholder="uzb"
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
                />
              </div>

              <div>
                <label
                  htmlFor="gen-suffix"
                  className="block text-xs font-medium text-slate-600 dark:text-slate-400"
                >
                  {strings.suffixLabel}
                </label>
                <input
                  id="gen-suffix"
                  type="text"
                  value={normalized.suffix}
                  onChange={(e) =>
                    onConfigChange(
                      normalizeGeneratorConfig({ ...normalized, suffix: e.target.value })
                    )
                  }
                  placeholder="77"
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
                />
              </div>

              <div>
                <label
                  htmlFor="gen-contains"
                  className="block text-xs font-medium text-slate-600 dark:text-slate-400"
                >
                  {strings.containsLabel}
                </label>
                <input
                  id="gen-contains"
                  type="text"
                  value={normalized.contains}
                  onChange={(e) =>
                    onConfigChange(
                      normalizeGeneratorConfig({ ...normalized, contains: e.target.value })
                    )
                  }
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
                />
              </div>

              <div>
                <label
                  htmlFor="gen-exclude"
                  className="block text-xs font-medium text-slate-600 dark:text-slate-400"
                >
                  {strings.excludeLabel}
                </label>
                <input
                  id="gen-exclude"
                  type="text"
                  value={normalized.excludeChars}
                  onChange={(e) =>
                    onConfigChange(
                      normalizeGeneratorConfig({ ...normalized, excludeChars: e.target.value })
                    )
                  }
                  placeholder="qxz"
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
                />
              </div>
            </div>

            <div>
              <label
                htmlFor="gen-pattern"
                className="block text-xs font-medium text-slate-600 dark:text-slate-400"
              >
                {strings.customPatternLabel}
              </label>
              <input
                id="gen-pattern"
                type="text"
                value={normalized.customPattern}
                onChange={(e) =>
                  onConfigChange(
                    normalizeGeneratorConfig({ ...normalized, customPattern: e.target.value })
                  )
                }
                placeholder={strings.customPatternPlaceholder}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
              />
              <label className="mt-2 flex items-center gap-2 text-xs text-slate-600 dark:text-slate-400">
                <input
                  type="checkbox"
                  checked={normalized.underscoreAsWildcard}
                  onChange={(e) =>
                    onConfigChange({ ...normalized, underscoreAsWildcard: e.target.checked })
                  }
                />
                <span>{strings.underscoreWildcardLabel}</span>
              </label>
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label
                  htmlFor="gen-order"
                  className="block text-xs font-medium text-slate-600 dark:text-slate-400"
                >
                  Order
                </label>
                <select
                  id="gen-order"
                  value={normalized.orderMode}
                  onChange={(e) =>
                    onConfigChange({ ...normalized, orderMode: e.target.value as OrderMode })
                  }
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
                >
                  <option value="sequential">{strings.orderSequential}</option>
                  <option value="random">{strings.orderRandom}</option>
                </select>
              </div>

              <div>
                <label
                  htmlFor="gen-batch-size"
                  className="block text-xs font-medium text-slate-600 dark:text-slate-400"
                >
                  {strings.batchSizeLabel}
                </label>
                <select
                  id="gen-batch-size"
                  value={batchSize}
                  onChange={(e) => setBatchSize(Number(e.target.value))}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm tabular-nums text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
                >
                  <option value={25}>25</option>
                  <option value={50}>50</option>
                  <option value={100}>100</option>
                  <option value={250}>250</option>
                  <option value={500}>500</option>
                </select>
              </div>
            </div>
          </div>
        ) : (
          <div className="space-y-3">
            <label
              htmlFor="gen-import-textarea"
              className="block text-xs font-medium text-slate-600 dark:text-slate-400"
            >
              {strings.importPlaceholder}
            </label>
            <textarea
              id="gen-import-textarea"
              rows={8}
              value={importText}
              onChange={(e) => {
                setImportText(e.target.value);
                onConfigChange({
                  ...normalized,
                  useImportedList: true,
                  importedList: parseImportedUsernameList(e.target.value),
                });
              }}
              placeholder={strings.importPlaceholder}
              className="w-full rounded-lg border border-slate-300 bg-white p-3 font-mono text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
            />
            <label className="inline-flex min-h-[38px] cursor-pointer items-center gap-2 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700 transition-colors hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200 dark:hover:bg-slate-700">
              <Upload className="h-3.5 w-3.5" aria-hidden="true" />
              <span>{strings.importFileBtn}</span>
              <input
                type="file"
                accept=".txt,.csv"
                onChange={handleFileImport}
                className="sr-only"
              />
            </label>
          </div>
        )}

        <div className="border-t border-slate-200 pt-4 dark:border-slate-800">
          <div className="flex items-center justify-between text-xs">
            <span className="text-slate-600 dark:text-slate-400">
              {strings.totalCombinationsLabel}
            </span>
            <span className="font-mono font-semibold tabular-nums text-slate-950 dark:text-slate-100">
              {formatCompactBigInt(totalSpace)} ({totalSpace.toLocaleString()})
            </span>
          </div>
          <p className="mt-1 font-mono text-[11px] tabular-nums text-slate-500 dark:text-slate-400">
            {strings.searchModeLabel}: {searchMode} · cursor {checkpoint.cursorIndex} · L
            {checkpoint.currentLength}
          </p>

          <div className="mt-4 flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => onGenerateBatch(batchSize)}
              className="inline-flex min-h-[40px] flex-1 items-center justify-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white transition-colors hover:bg-indigo-700 dark:bg-indigo-500 dark:hover:bg-indigo-600"
            >
              <Play className="h-4 w-4" aria-hidden="true" />
              <span>{strings.generateBatchBtn}</span>
            </button>
            <button
              type="button"
              onClick={onResetCursor}
              className="inline-flex min-h-[40px] items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700 transition-colors hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200 dark:hover:bg-slate-700"
            >
              <RotateCcw className="h-3.5 w-3.5" aria-hidden="true" />
              <span>{strings.resetCursorBtn}</span>
            </button>
          </div>
        </div>
      </section>

      <section className="flex flex-col rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 lg:col-span-7">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-200 pb-4 dark:border-slate-800">
          <div>
            <h2 className="text-base font-semibold text-slate-950 dark:text-slate-100">
              {strings.batchPreviewTitle}{' '}
              <span className="font-mono text-sm tabular-nums text-slate-500 dark:text-slate-400">
                ({batch.length})
              </span>
            </h2>
            <p className="mt-0.5 font-mono text-xs tabular-nums text-slate-500 dark:text-slate-400">
              {strings.skippedInvalidLabel}: {batchStats.skippedInvalid} ·{' '}
              {strings.skippedDuplicateLabel}: {batchStats.skippedDuplicates}
              {batchStats.exhausted ? ' · Exhausted' : ''}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              disabled={batch.length === 0}
              onClick={onSaveBatchAsUnknown}
              className="inline-flex min-h-[36px] items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-800 transition-colors hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100 dark:hover:bg-slate-700"
            >
              <Save className="h-3.5 w-3.5" aria-hidden="true" />
              <span>{strings.saveUnknownToResultsBtn}</span>
            </button>
            <button
              type="button"
              disabled={batch.length === 0}
              onClick={handleExportBatchTxt}
              className="inline-flex min-h-[36px] items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-800 transition-colors hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100 dark:hover:bg-slate-700"
            >
              <Download className="h-3.5 w-3.5" aria-hidden="true" />
              <span>{strings.exportBatchTxtBtn}</span>
            </button>
          </div>
        </div>

        {batch.length === 0 ? (
          <div className="flex flex-1 flex-col items-center justify-center py-16 text-center">
            <p className="text-sm font-semibold text-slate-900 dark:text-slate-100">
              {strings.batchEmptyTitle}
            </p>
            <p className="mt-1.5 max-w-md text-xs leading-relaxed text-slate-600 dark:text-slate-400">
              {strings.batchEmptyBody}
            </p>
          </div>
        ) : (
          <div className="mt-4 max-h-[560px] overflow-y-auto">
            <table className="w-full text-left text-xs">
              <thead className="sticky top-0 border-b border-slate-200 bg-slate-50 text-slate-600 dark:border-slate-800 dark:bg-slate-950 dark:text-slate-400">
                <tr>
                  <th className="px-3 py-2 font-medium">#</th>
                  <th className="px-3 py-2 font-medium">{strings.colUsername}</th>
                  <th className="px-3 py-2 font-medium">{strings.colLength}</th>
                  <th className="px-3 py-2 font-medium">{strings.colTag}</th>
                  <th className="px-3 py-2 text-right font-medium">{strings.colActions}</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                {batch.map((item, idx) => (
                  <tr
                    key={`${item.username}-${idx}`}
                    className="hover:bg-slate-50 dark:hover:bg-slate-800/50"
                  >
                    <td className="px-3 py-2 font-mono tabular-nums text-slate-500">
                      {idx + 1}
                    </td>
                    <td className="px-3 py-2 font-mono font-medium text-slate-950 dark:text-slate-100">
                      @{item.username}
                    </td>
                    <td className="px-3 py-2 font-mono tabular-nums text-slate-600 dark:text-slate-400">
                      {item.length}
                    </td>
                    <td className="px-3 py-2 text-slate-600 dark:text-slate-400">
                      {item.patternTag}
                    </td>
                    <td className="px-3 py-2 text-right">
                      <button
                        type="button"
                        onClick={() => handleCopy(item.username)}
                        aria-label={`Copy ${item.username}`}
                        className="inline-flex items-center gap-1 rounded px-2 py-1 text-slate-600 hover:bg-slate-200 hover:text-slate-950 dark:text-slate-400 dark:hover:bg-slate-700 dark:hover:text-white"
                      >
                        <Copy className="h-3.5 w-3.5" aria-hidden="true" />
                        <span>{copiedHandle === item.username ? strings.copiedLabel : ''}</span>
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}
