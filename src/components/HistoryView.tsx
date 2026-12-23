import { useMemo, useState } from 'react';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import type { TranslationCatalog } from '../core/i18n';
import type {
  CheckedUsernameRecord,
  ErrorLogRecord,
  SearchSessionRecord,
  TargetPlatform,
} from '../core/types';

interface HistoryViewProps {
  strings: TranslationCatalog;
  sessions: SearchSessionRecord[];
  checkedHistory: CheckedUsernameRecord[];
  errorLogs: ErrorLogRecord[];
}

type HistorySubTab = 'sessions' | 'checked' | 'errors';

const PAGE_SIZE = 50;

export function HistoryView({
  strings,
  sessions,
  checkedHistory,
  errorLogs,
}: HistoryViewProps) {
  const [subTab, setSubTab] = useState<HistorySubTab>('sessions');
  const [platformFilter, setPlatformFilter] = useState<'all' | TargetPlatform>('all');
  const [page, setPage] = useState(1);

  const filteredSessions = useMemo(
    () =>
      sessions.filter((s) => (platformFilter === 'all' ? true : s.platform === platformFilter)),
    [sessions, platformFilter]
  );

  const filteredChecked = useMemo(
    () =>
      checkedHistory.filter((c) =>
        platformFilter === 'all' ? true : c.platform === platformFilter
      ),
    [checkedHistory, platformFilter]
  );

  const filteredErrors = useMemo(
    () =>
      errorLogs.filter((e) => (platformFilter === 'all' ? true : e.platform === platformFilter)),
    [errorLogs, platformFilter]
  );

  const activeListLength =
    subTab === 'sessions'
      ? filteredSessions.length
      : subTab === 'checked'
        ? filteredChecked.length
        : filteredErrors.length;
  const totalPages = Math.max(1, Math.ceil(activeListLength / PAGE_SIZE));
  const safePage = Math.min(page, totalPages);
  const startIdx = (safePage - 1) * PAGE_SIZE;

  return (
    <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
      <div className="flex flex-wrap items-start justify-between gap-4 border-b border-slate-200 pb-4 dark:border-slate-800">
        <div>
          <h1 className="text-lg font-semibold text-slate-950 dark:text-slate-100">
            {strings.historyTitle}
          </h1>
          <p className="mt-1 text-xs leading-relaxed text-slate-600 dark:text-slate-400">
            {strings.historySubtitle}
          </p>
        </div>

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
      </div>

      <div className="mt-4 flex flex-wrap gap-2 border-b border-slate-200 pb-3 dark:border-slate-800">
        {(
          [
            { id: 'sessions', label: `${strings.historySessionsTab} (${filteredSessions.length})` },
            { id: 'checked', label: `${strings.historyCheckedTab} (${filteredChecked.length})` },
            { id: 'errors', label: `${strings.historyErrorsTab} (${filteredErrors.length})` },
          ] as const
        ).map((tab) => {
          const active = subTab === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => {
                setSubTab(tab.id);
                setPage(1);
              }}
              className={`min-h-[36px] rounded-lg px-3 py-1.5 text-xs font-medium transition-colors ${
                active
                  ? 'bg-indigo-600 text-white dark:bg-indigo-500'
                  : 'text-slate-600 hover:bg-slate-100 dark:text-slate-400 dark:hover:bg-slate-800'
              }`}
            >
              {tab.label}
            </button>
          );
        })}
      </div>

      {activeListLength === 0 ? (
        <div className="py-16 text-center text-sm text-slate-500 dark:text-slate-400">
          {strings.historyEmpty}
        </div>
      ) : (
        <>
          <div className="mt-4 overflow-x-auto">
            {subTab === 'sessions' && (
              <table className="w-full text-left text-xs">
                <thead className="border-b border-slate-200 text-slate-600 dark:border-slate-800 dark:text-slate-400">
                  <tr>
                    <th className="px-3 py-2 font-medium">Session ID</th>
                    <th className="px-3 py-2 font-medium">{strings.colPlatform}</th>
                    <th className="px-3 py-2 font-medium">Mode</th>
                    <th className="px-3 py-2 font-medium">{strings.colStatus}</th>
                    <th className="px-3 py-2 font-medium">Generated / Checked</th>
                    <th className="px-3 py-2 font-medium">{strings.colDate}</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                  {filteredSessions.slice(startIdx, startIdx + PAGE_SIZE).map((s) => (
                    <tr key={s.id}>
                      <td className="px-3 py-2.5 font-mono text-slate-700 dark:text-slate-300">
                        {s.id}
                      </td>
                      <td className="px-3 py-2.5 uppercase text-slate-600 dark:text-slate-400">
                        {s.platform}
                      </td>
                      <td className="px-3 py-2.5 font-mono text-slate-600 dark:text-slate-400">
                        {s.searchMode}
                      </td>
                      <td className="px-3 py-2.5 font-mono text-slate-800 dark:text-slate-200">
                        {s.state}
                      </td>
                      <td className="px-3 py-2.5 font-mono tabular-nums text-slate-600 dark:text-slate-400">
                        {s.generatedCount} / {s.checkedCount}
                      </td>
                      <td className="px-3 py-2.5 font-mono tabular-nums text-slate-500 dark:text-slate-400">
                        {new Date(s.startedAt).toLocaleString()}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}

            {subTab === 'checked' && (
              <table className="w-full text-left text-xs">
                <thead className="border-b border-slate-200 text-slate-600 dark:border-slate-800 dark:text-slate-400">
                  <tr>
                    <th className="px-3 py-2 font-medium">{strings.colUsername}</th>
                    <th className="px-3 py-2 font-medium">{strings.colPlatform}</th>
                    <th className="px-3 py-2 font-medium">{strings.colStatus}</th>
                    <th className="px-3 py-2 font-medium">Source</th>
                    <th className="px-3 py-2 font-medium">{strings.colDate}</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                  {filteredChecked.slice(startIdx, startIdx + PAGE_SIZE).map((c) => (
                    <tr key={c.key}>
                      <td className="px-3 py-2.5 font-mono font-medium text-slate-900 dark:text-slate-100">
                        @{c.username}
                      </td>
                      <td className="px-3 py-2.5 uppercase text-slate-600 dark:text-slate-400">
                        {c.platform}
                      </td>
                      <td className="px-3 py-2.5 font-mono text-slate-700 dark:text-slate-300">
                        {c.status}
                      </td>
                      <td className="px-3 py-2.5 text-slate-600 dark:text-slate-400">
                        {c.source}
                      </td>
                      <td className="px-3 py-2.5 font-mono tabular-nums text-slate-500 dark:text-slate-400">
                        {new Date(c.checkedAt).toLocaleString()}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}

            {subTab === 'errors' && (
              <table className="w-full text-left text-xs">
                <thead className="border-b border-slate-200 text-slate-600 dark:border-slate-800 dark:text-slate-400">
                  <tr>
                    <th className="px-3 py-2 font-medium">Code</th>
                    <th className="px-3 py-2 font-medium">{strings.colPlatform}</th>
                    <th className="px-3 py-2 font-medium">Message</th>
                    <th className="px-3 py-2 font-medium">{strings.colDate}</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                  {filteredErrors.slice(startIdx, startIdx + PAGE_SIZE).map((err) => (
                    <tr key={err.id}>
                      <td className="px-3 py-2.5 font-mono font-medium text-rose-600 dark:text-rose-400">
                        {err.code}
                      </td>
                      <td className="px-3 py-2.5 uppercase text-slate-600 dark:text-slate-400">
                        {err.platform}
                      </td>
                      <td className="px-3 py-2.5 text-slate-700 dark:text-slate-300">
                        {err.message}
                      </td>
                      <td className="px-3 py-2.5 font-mono tabular-nums text-slate-500 dark:text-slate-400">
                        {new Date(err.createdAt).toLocaleString()}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>

          <div className="mt-4 flex items-center justify-between border-t border-slate-200 pt-3 text-xs text-slate-600 dark:border-slate-800 dark:text-slate-400">
            <span className="font-mono tabular-nums">
              Page {safePage} / {totalPages} · {activeListLength.toLocaleString()} items
            </span>
            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={safePage <= 1}
                onClick={() => setPage((p) => Math.max(1, p - 1))}
                aria-label="Previous history page"
                className="inline-flex items-center rounded-lg border border-slate-300 px-2.5 py-1.5 disabled:opacity-40 dark:border-slate-700"
              >
                <ChevronLeft className="h-4 w-4" aria-hidden="true" />
              </button>
              <button
                type="button"
                disabled={safePage >= totalPages}
                onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                aria-label="Next history page"
                className="inline-flex items-center rounded-lg border border-slate-300 px-2.5 py-1.5 disabled:opacity-40 dark:border-slate-700"
              >
                <ChevronRight className="h-4 w-4" aria-hidden="true" />
              </button>
            </div>
          </div>
        </>
      )}
    </section>
  );
}
