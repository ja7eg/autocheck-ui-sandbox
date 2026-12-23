import { Download } from 'lucide-react';
import type { TranslationCatalog } from '../core/i18n';
import type { NavTab } from '../core/types';

interface TopBarProps {
  activeTab: NavTab;
  onSelectTab: (tab: NavTab) => void;
  savedResultsCount: number;
  onQuickExport: () => void;
  strings: TranslationCatalog;
}

const NAV_ITEMS: Array<{ id: NavTab; labelKey: keyof TranslationCatalog }> = [
  { id: 'dashboard', labelKey: 'navDashboard' },
  { id: 'generator', labelKey: 'navGenerator' },
  { id: 'results', labelKey: 'navResults' },
  { id: 'history', labelKey: 'navHistory' },
  { id: 'settings', labelKey: 'navSettings' },
];

export function TopBar({
  activeTab,
  onSelectTab,
  savedResultsCount,
  onQuickExport,
  strings,
}: TopBarProps) {
  return (
    <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/95 backdrop-blur-sm dark:border-slate-800 dark:bg-slate-950/95">
      <div className="mx-auto flex max-w-[1360px] items-center justify-between gap-4 px-4 py-3 sm:gap-8 sm:px-6">
        <button
          type="button"
          onClick={() => onSelectTab('dashboard')}
          className="shrink-0 text-left text-base font-semibold tracking-tight text-slate-900 transition-colors hover:text-indigo-600 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-500 dark:text-slate-100 dark:hover:text-indigo-400"
        >
          {strings.appName}
        </button>

        <nav
          aria-label="Primary navigation"
          className="hidden items-center gap-6 md:flex"
        >
          {NAV_ITEMS.map((item) => {
            const active = activeTab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => onSelectTab(item.id)}
                aria-current={active ? 'page' : undefined}
                className={`shrink-0 whitespace-nowrap border-b-2 py-1 text-sm font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-500 ${
                  active
                    ? 'border-indigo-600 text-slate-950 dark:border-indigo-400 dark:text-white'
                    : 'border-transparent text-slate-600 hover:text-slate-950 dark:text-slate-400 dark:hover:text-slate-100'
                }`}
              >
                {strings[item.labelKey]}
              </button>
            );
          })}
        </nav>

        <button
          type="button"
          onClick={onQuickExport}
          className="inline-flex min-h-[38px] shrink-0 items-center gap-2 whitespace-nowrap rounded-lg bg-indigo-600 px-3.5 py-2 text-xs font-semibold text-white transition-colors hover:bg-indigo-700 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-500 dark:bg-indigo-500 dark:hover:bg-indigo-600"
        >
          <Download className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
          <span className="tabular-nums">
            {savedResultsCount > 0
              ? `${strings.quickExportBtn} (${savedResultsCount})`
              : strings.quickExportBtn}
          </span>
        </button>
      </div>

      <nav
        aria-label="Mobile navigation"
        className="flex items-center gap-4 overflow-x-auto border-t border-slate-200 px-4 py-2 dark:border-slate-800 md:hidden"
      >
        {NAV_ITEMS.map((item) => {
          const active = activeTab === item.id;
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => onSelectTab(item.id)}
              aria-current={active ? 'page' : undefined}
              className={`shrink-0 whitespace-nowrap rounded-md px-2.5 py-1.5 text-xs font-medium transition-colors ${
                active
                  ? 'bg-indigo-600 text-white dark:bg-indigo-500'
                  : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900 dark:text-slate-400 dark:hover:bg-slate-800 dark:hover:text-slate-100'
              }`}
            >
              {strings[item.labelKey]}
            </button>
          );
        })}
      </nav>
    </header>
  );
}
