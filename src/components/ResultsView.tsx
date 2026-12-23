import { type FormEvent, useMemo, useState } from 'react';
import {
  ChevronLeft,
  ChevronRight,
  Copy,
  Download,
  Plus,
  Star,
  Trash2,
} from 'lucide-react';
import { normalizeUsername, validatePlatformHandle } from '../core/generator';
import type { TranslationCatalog } from '../core/i18n';
import {
  formatResultsAsCsv,
  formatResultsAsJson,
  formatResultsAsTxt,
} from '../core/resultValidator';
import type {
  AvailableUsernameRecord,
  TargetPlatform,
  UsernameStatus,
} from '../core/types';

interface ResultsViewProps {
  strings: TranslationCatalog;
  results: AvailableUsernameRecord[];
  onAddManualRecord: (record: AvailableUsernameRecord) => void;
  onToggleFavorite: (key: string) => void;
  onDeleteKeys: (keys: string[]) => void;
}

type SortMode = 'newest' | 'alpha' | 'length';

const PAGE_SIZE = 50;

function statusDotClass(status: UsernameStatus): string {
  switch (status) {
    case 'AVAILABLE':
      return 'bg-emerald-500';
    case 'TAKEN':
      return 'bg-rose-500';
    case 'RESERVED':
      return 'bg-amber-500';
    case 'RATE_LIMITED':
      return 'bg-orange-500';
    case 'NETWORK_ERROR':
      return 'bg-red-600';
    case 'TIMEOUT':
      return 'bg-amber-400';
    case 'INVALID':
      return 'bg-slate-400';
    case 'UNKNOWN':
      return 'bg-sky-500';
  }
}

export function ResultsView({
  strings,
  results,
  onAddManualRecord,
  onToggleFavorite,
  onDeleteKeys,
}: ResultsViewProps) {
  const [search, setSearch] = useState('');
  const [platformFilter, setPlatformFilter] = useState<'all' | TargetPlatform>('all');
  const [lengthFilter, setLengthFilter] = useState<'all' | '4' | '5' | '6+'>('all');
  const [statusFilter, setStatusFilter] = useState<'all' | UsernameStatus>('all');
  const [favoritesOnly, setFavoritesOnly] = useState(false);
  const [sortMode, setSortMode] = useState<SortMode>('newest');
  const [page, setPage] = useState(1);
  const [selectedKeys, setSelectedKeys] = useState<Set<string>>(new Set());
  const [copiedId, setCopiedId] = useState<string | null>(null);
  const [bulkCopied, setBulkCopied] = useState(false);

  // Manual verified entry form
  const [newHandle, setNewHandle] = useState('');
  const [newPlatform, setNewPlatform] = useState<TargetPlatform>('instagram');
  const [newStatus, setNewStatus] = useState<UsernameStatus>('AVAILABLE');
  const [newTag, setNewTag] = useState('Manual');
  const [formError, setFormError] = useState<string | null>(null);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    const list = results.filter((r) => {
      if (platformFilter !== 'all' && r.platform !== platformFilter) return false;
      if (statusFilter !== 'all' && r.status !== statusFilter) return false;
      if (favoritesOnly && !r.isFavorite) return false;
      if (lengthFilter === '4' && r.length !== 4) return false;
      if (lengthFilter === '5' && r.length !== 5) return false;
      if (lengthFilter === '6+' && r.length < 6) return false;
      if (q && !r.normalizedUsername.includes(q) && !r.patternTag.toLowerCase().includes(q)) {
        return false;
      }
      return true;
    });

    list.sort((a, b) => {
      if (sortMode === 'alpha') return a.normalizedUsername.localeCompare(b.normalizedUsername);
      if (sortMode === 'length') {
        return a.length - b.length || a.normalizedUsername.localeCompare(b.normalizedUsername);
      }
      return b.verifiedAt - a.verifiedAt;
    });
    return list;
  }, [results, search, platformFilter, lengthFilter, statusFilter, favoritesOnly, sortMode]);

  const totalPages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const safePage = Math.min(page, totalPages);
  const pageItems = filtered.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE);

  const downloadContent = (content: string, filename: string, mime: string) => {
    const blob = new Blob([content], { type: mime });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = filename;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    setTimeout(() => URL.revokeObjectURL(url), 500);
  };

  const handleExport = (scope: 'selected' | 'all', format: 'txt' | 'csv' | 'json') => {
    const targetList =
      scope === 'selected'
        ? filtered.filter((r) => selectedKeys.has(r.key))
        : filtered;
    const content =
      format === 'txt'
        ? formatResultsAsTxt(targetList)
        : format === 'csv'
          ? formatResultsAsCsv(targetList)
          : formatResultsAsJson(targetList);
    const mime =
      format === 'csv'
        ? 'text/csv;charset=utf-8'
        : format === 'json'
          ? 'application/json;charset=utf-8'
          : 'text/plain;charset=utf-8';
    downloadContent(content, `handleprobe-${scope}.${format}`, mime);
  };

  const handleManualSubmit = (e: FormEvent) => {
    e.preventDefault();
    const norm = normalizeUsername(newHandle);
    const check = validatePlatformHandle(norm, newPlatform);
    if (!check.valid) {
      setFormError(check.reason ?? 'Invalid username');
      return;
    }
    setFormError(null);
    onAddManualRecord({
      key: `${newPlatform}:${norm}`,
      platform: newPlatform,
      username: norm,
      normalizedUsername: norm,
      length: norm.length,
      status: newStatus,
      isFavorite: false,
      sessionId: 'manual',
      patternTag: newTag.trim() || 'Manual',
      verifiedAt: Date.now(),
      notes: '',
    });
    setNewHandle('');
  };

  const toggleSelectRow = (key: string) => {
    setSelectedKeys((prev) => {
      const next = new Set(prev);
      if (next.has(key)) next.delete(key);
      else next.add(key);
      return next;
    });
  };

  const handleCopySelected = async () => {
    const chosen = filtered.filter((r) => selectedKeys.has(r.key));
    if (chosen.length === 0) return;
    try {
      await navigator.clipboard.writeText(chosen.map((c) => c.username).join('\n'));
      setBulkCopied(true);
      setTimeout(() => setBulkCopied(false), 1500);
    } catch {
      // Clipboard blocked
    }
  };

  const handleCopyOne = async (record: AvailableUsernameRecord) => {
    try {
      await navigator.clipboard.writeText(record.username);
      setCopiedId(record.key);
      setTimeout(() => setCopiedId(null), 1500);
    } catch {
      // Clipboard blocked
    }
  };

  return (
    <div className="space-y-6">
      <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <h1 className="text-lg font-semibold text-slate-950 dark:text-slate-100">
              {strings.resultsTitle}
            </h1>
            <p className="mt-1 text-xs leading-relaxed text-slate-600 dark:text-slate-400">
              {strings.resultsSubtitle}
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => handleExport('all', 'txt')}
              className="inline-flex min-h-[36px] items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-800 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100 dark:hover:bg-slate-700"
            >
              <Download className="h-3.5 w-3.5" aria-hidden="true" />
              <span>{strings.exportAllBtn} .TXT</span>
            </button>
            <button
              type="button"
              onClick={() => handleExport('all', 'csv')}
              className="inline-flex min-h-[36px] items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-800 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100 dark:hover:bg-slate-700"
            >
              <span>.CSV</span>
            </button>
            <button
              type="button"
              onClick={() => handleExport('all', 'json')}
              className="inline-flex min-h-[36px] items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-800 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100 dark:hover:bg-slate-700"
            >
              <span>.JSON</span>
            </button>
          </div>
        </div>

        <form
          onSubmit={handleManualSubmit}
          className="mt-5 grid grid-cols-1 gap-3 border-t border-slate-200 pt-4 dark:border-slate-800 sm:grid-cols-12"
        >
          <div className="sm:col-span-4">
            <label
              htmlFor="manual-handle-input"
              className="block text-xs font-medium text-slate-600 dark:text-slate-400"
            >
              {strings.addVerifiedTitle}
            </label>
            <input
              id="manual-handle-input"
              type="text"
              value={newHandle}
              onChange={(e) => {
                setNewHandle(e.target.value);
                if (formError) setFormError(null);
              }}
              placeholder={strings.addVerifiedPlaceholder}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
            />
          </div>

          <div className="sm:col-span-2">
            <label
              htmlFor="manual-platform-select"
              className="block text-xs font-medium text-slate-600 dark:text-slate-400"
            >
              {strings.colPlatform}
            </label>
            <select
              id="manual-platform-select"
              value={newPlatform}
              onChange={(e) => setNewPlatform(e.target.value as TargetPlatform)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
            >
              <option value="instagram">Instagram</option>
              <option value="telegram">Telegram</option>
            </select>
          </div>

          <div className="sm:col-span-2">
            <label
              htmlFor="manual-status-select"
              className="block text-xs font-medium text-slate-600 dark:text-slate-400"
            >
              {strings.colStatus}
            </label>
            <select
              id="manual-status-select"
              value={newStatus}
              onChange={(e) => setNewStatus(e.target.value as UsernameStatus)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
            >
              <option value="AVAILABLE">AVAILABLE</option>
              <option value="TAKEN">TAKEN</option>
              <option value="RESERVED">RESERVED</option>
              <option value="UNKNOWN">UNKNOWN</option>
            </select>
          </div>

          <div className="sm:col-span-2">
            <label
              htmlFor="manual-tag-input"
              className="block text-xs font-medium text-slate-600 dark:text-slate-400"
            >
              {strings.colTag}
            </label>
            <input
              id="manual-tag-input"
              type="text"
              value={newTag}
              onChange={(e) => setNewTag(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
            />
          </div>

          <div className="flex items-end sm:col-span-2">
            <button
              type="submit"
              className="inline-flex min-h-[38px] w-full items-center justify-center gap-1.5 rounded-lg bg-indigo-600 px-3 py-2 text-xs font-semibold text-white transition-colors hover:bg-indigo-700 dark:bg-indigo-500 dark:hover:bg-indigo-600"
            >
              <Plus className="h-3.5 w-3.5" aria-hidden="true" />
              <span>{strings.addVerifiedBtn}</span>
            </button>
          </div>

          {formError && (
            <p className="text-xs font-medium text-rose-600 dark:text-rose-400 sm:col-span-12">
              {formError}
            </p>
          )}
        </form>
      </section>

      <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-6">
          <input
            type="search"
            aria-label={strings.searchPlaceholder}
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(1);
            }}
            placeholder={strings.searchPlaceholder}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100 lg:col-span-2"
          />

          <select
            aria-label={strings.filterAllPlatforms}
            value={platformFilter}
            onChange={(e) => {
              setPlatformFilter(e.target.value as 'all' | TargetPlatform);
              setPage(1);
            }}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
          >
            <option value="all">{strings.filterAllPlatforms}</option>
            <option value="instagram">Instagram</option>
            <option value="telegram">Telegram</option>
          </select>

          <select
            aria-label={strings.filterAllLengths}
            value={lengthFilter}
            onChange={(e) => {
              setLengthFilter(e.target.value as 'all' | '4' | '5' | '6+');
              setPage(1);
            }}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
          >
            <option value="all">{strings.filterAllLengths}</option>
            <option value="4">4</option>
            <option value="5">5</option>
            <option value="6+">6+</option>
          </select>

          <select
            aria-label={strings.filterAllStatuses}
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value as 'all' | UsernameStatus);
              setPage(1);
            }}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
          >
            <option value="all">{strings.filterAllStatuses}</option>
            <option value="AVAILABLE">AVAILABLE</option>
            <option value="TAKEN">TAKEN</option>
            <option value="RESERVED">RESERVED</option>
            <option value="UNKNOWN">UNKNOWN</option>
            <option value="INVALID">INVALID</option>
            <option value="RATE_LIMITED">RATE_LIMITED</option>
          </select>

          <select
            aria-label="Sort results"
            value={sortMode}
            onChange={(e) => setSortMode(e.target.value as SortMode)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
          >
            <option value="newest">{strings.sortNewest}</option>
            <option value="alpha">{strings.sortAlpha}</option>
            <option value="length">{strings.sortLength}</option>
          </select>
        </div>

        <div className="mt-3 flex flex-wrap items-center justify-between gap-3 border-b border-slate-200 pb-3 dark:border-slate-800">
          <label className="flex items-center gap-2 text-xs font-medium text-slate-700 dark:text-slate-300">
            <input
              type="checkbox"
              checked={favoritesOnly}
              onChange={(e) => {
                setFavoritesOnly(e.target.checked);
                setPage(1);
              }}
              className="h-4 w-4 rounded"
            />
            <span>{strings.filterFavoritesOnly}</span>
          </label>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => setSelectedKeys(new Set(filtered.map((r) => r.key)))}
              disabled={filtered.length === 0}
              className="rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800"
            >
              {strings.selectAllBtn}
            </button>
            <button
              type="button"
              onClick={() => setSelectedKeys(new Set())}
              disabled={selectedKeys.size === 0}
              className="rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800"
            >
              {strings.clearSelectionBtn}
            </button>
            <button
              type="button"
              onClick={handleCopySelected}
              disabled={selectedKeys.size === 0}
              className="rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800"
            >
              {bulkCopied ? strings.copiedLabel : `${strings.copySelectedBtn} (${selectedKeys.size})`}
            </button>
            <button
              type="button"
              onClick={() => handleExport('selected', 'txt')}
              disabled={selectedKeys.size === 0}
              className="rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800"
            >
              {strings.exportSelectedBtn}
            </button>
            <button
              type="button"
              onClick={() => {
                onDeleteKeys(Array.from(selectedKeys));
                setSelectedKeys(new Set());
              }}
              disabled={selectedKeys.size === 0}
              className="rounded-lg border border-rose-300 px-2.5 py-1.5 text-xs font-medium text-rose-700 hover:bg-rose-50 disabled:opacity-50 dark:border-rose-900 dark:text-rose-400 dark:hover:bg-rose-950/40"
            >
              {strings.deleteSelectedBtn}
            </button>
          </div>
        </div>

        {pageItems.length === 0 ? (
          <div className="py-16 text-center">
            <p className="text-sm font-semibold text-slate-900 dark:text-slate-100">
              {strings.resultsEmptyTitle}
            </p>
            <p className="mx-auto mt-1.5 max-w-md text-xs leading-relaxed text-slate-600 dark:text-slate-400">
              {strings.resultsEmptyBody}
            </p>
          </div>
        ) : (
          <>
            <div className="mt-3 overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="border-b border-slate-200 text-slate-600 dark:border-slate-800 dark:text-slate-400">
                  <tr>
                    <th className="w-8 px-2 py-2.5 font-medium" aria-label="Select" />
                    <th className="px-3 py-2.5 font-medium">{strings.colUsername}</th>
                    <th className="px-3 py-2.5 font-medium">{strings.colPlatform}</th>
                    <th className="px-3 py-2.5 font-medium">{strings.colLength}</th>
                    <th className="px-3 py-2.5 font-medium">{strings.colStatus}</th>
                    <th className="px-3 py-2.5 font-medium">{strings.colTag}</th>
                    <th className="px-3 py-2.5 font-medium">{strings.colDate}</th>
                    <th className="px-3 py-2.5 text-right font-medium">{strings.colActions}</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                  {pageItems.map((record) => {
                    const checked = selectedKeys.has(record.key);
                    return (
                      <tr
                        key={record.key}
                        className="hover:bg-slate-50 dark:hover:bg-slate-800/50"
                      >
                        <td className="px-2 py-2.5">
                          <input
                            type="checkbox"
                            aria-label={`Select ${record.username}`}
                            checked={checked}
                            onChange={() => toggleSelectRow(record.key)}
                            className="h-4 w-4 rounded"
                          />
                        </td>
                        <td className="px-3 py-2.5 font-mono font-medium text-slate-950 dark:text-slate-100">
                          @{record.username}
                        </td>
                        <td className="px-3 py-2.5 uppercase text-slate-600 dark:text-slate-400">
                          {record.platform}
                        </td>
                        <td className="px-3 py-2.5 font-mono tabular-nums text-slate-600 dark:text-slate-400">
                          {record.length}
                        </td>
                        <td className="px-3 py-2.5">
                          <span className="inline-flex items-center gap-1.5 font-mono text-[11px] font-medium text-slate-800 dark:text-slate-200">
                            <span
                              className={`h-2 w-2 rounded-full ${statusDotClass(record.status)}`}
                              aria-hidden="true"
                            />
                            {record.status}
                          </span>
                        </td>
                        <td className="px-3 py-2.5 text-slate-600 dark:text-slate-400">
                          {record.patternTag}
                        </td>
                        <td className="px-3 py-2.5 font-mono tabular-nums text-slate-500 dark:text-slate-400">
                          {new Date(record.verifiedAt).toLocaleString()}
                        </td>
                        <td className="px-3 py-2.5 text-right">
                          <div className="inline-flex items-center gap-1">
                            <button
                              type="button"
                              onClick={() => onToggleFavorite(record.key)}
                              aria-label={`Favorite ${record.username}`}
                              className={`rounded p-1.5 ${
                                record.isFavorite
                                  ? 'text-amber-500'
                                  : 'text-slate-400 hover:text-amber-500'
                              }`}
                            >
                              <Star
                                className="h-3.5 w-3.5"
                                fill={record.isFavorite ? 'currentColor' : 'none'}
                                aria-hidden="true"
                              />
                            </button>
                            <button
                              type="button"
                              onClick={() => handleCopyOne(record)}
                              aria-label={`Copy ${record.username}`}
                              className="inline-flex items-center gap-1 rounded p-1.5 text-slate-500 hover:bg-slate-200 hover:text-slate-950 dark:text-slate-400 dark:hover:bg-slate-700 dark:hover:text-white"
                            >
                              <Copy className="h-3.5 w-3.5" aria-hidden="true" />
                              {copiedId === record.key && (
                                <span className="text-[11px]">{strings.copiedLabel}</span>
                              )}
                            </button>
                            <button
                              type="button"
                              onClick={() => onDeleteKeys([record.key])}
                              aria-label={`Delete ${record.username}`}
                              className="rounded p-1.5 text-slate-400 hover:bg-rose-50 hover:text-rose-600 dark:hover:bg-rose-950/50 dark:hover:text-rose-400"
                            >
                              <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                            </button>
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>

            <div className="mt-4 flex items-center justify-between border-t border-slate-200 pt-3 text-xs text-slate-600 dark:border-slate-800 dark:text-slate-400">
              <span className="font-mono tabular-nums">
                Page {safePage} / {totalPages} · {filtered.length.toLocaleString()} items
              </span>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  disabled={safePage <= 1}
                  onClick={() => setPage((p) => Math.max(1, p - 1))}
                  aria-label="Previous page"
                  className="inline-flex items-center rounded-lg border border-slate-300 px-2.5 py-1.5 disabled:opacity-40 dark:border-slate-700"
                >
                  <ChevronLeft className="h-4 w-4" aria-hidden="true" />
                </button>
                <button
                  type="button"
                  disabled={safePage >= totalPages}
                  onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                  aria-label="Next page"
                  className="inline-flex items-center rounded-lg border border-slate-300 px-2.5 py-1.5 disabled:opacity-40 dark:border-slate-700"
                >
                  <ChevronRight className="h-4 w-4" aria-hidden="true" />
                </button>
              </div>
            </div>
          </>
        )}
      </section>
    </div>
  );
}
