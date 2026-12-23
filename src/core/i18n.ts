import type { AppLanguage } from './types';

export interface TranslationCatalog {
  appName: string;
  navDashboard: string;
  navGenerator: string;
  navResults: string;
  navHistory: string;
  navSettings: string;
  themeDark: string;
  themeLight: string;
  honestPlatformTitle: string;
  honestPlatformBody: string;
  platformInstagram: string;
  platformTelegram: string;
  searchModeLabel: string;
  modeContinue: string;
  modeSkipChecked: string;
  modeRestart: string;
  speedStandard: string;
  speedAdaptive: string;
  dashboardOverview: string;
  storageQuotaLabel: string;
  storageLowWarning: string;
  activeSessionLabel: string;
  noActiveSession: string;
  quickExportBtn: string;
  openGeneratorBtn: string;
  openResultsBtn: string;
  statTotalAvailable: string;
  statTotalChecked: string;
  statTotalSessions: string;
  statErrorLogs: string;
  generatorTitle: string;
  generatorSubtitle: string;
  minLengthLabel: string;
  maxLengthLabel: string;
  charsetLetters: string;
  charsetDigits: string;
  charsetUnderscore: string;
  charsetDot: string;
  prefixLabel: string;
  suffixLabel: string;
  containsLabel: string;
  excludeLabel: string;
  customPatternLabel: string;
  customPatternPlaceholder: string;
  underscoreWildcardLabel: string;
  orderSequential: string;
  orderRandom: string;
  importListTab: string;
  patternBuilderTab: string;
  importPlaceholder: string;
  importFileBtn: string;
  totalCombinationsLabel: string;
  batchSizeLabel: string;
  generateBatchBtn: string;
  resetCursorBtn: string;
  exportBatchTxtBtn: string;
  batchPreviewTitle: string;
  batchEmptyTitle: string;
  batchEmptyBody: string;
  saveUnknownToResultsBtn: string;
  skippedInvalidLabel: string;
  skippedDuplicateLabel: string;
  resultsTitle: string;
  resultsSubtitle: string;
  searchPlaceholder: string;
  filterAllPlatforms: string;
  filterAllLengths: string;
  filterAllStatuses: string;
  filterFavoritesOnly: string;
  sortNewest: string;
  sortAlpha: string;
  sortLength: string;
  selectAllBtn: string;
  clearSelectionBtn: string;
  copySelectedBtn: string;
  deleteSelectedBtn: string;
  exportSelectedBtn: string;
  exportAllBtn: string;
  addVerifiedTitle: string;
  addVerifiedPlaceholder: string;
  addVerifiedBtn: string;
  resultsEmptyTitle: string;
  resultsEmptyBody: string;
  colUsername: string;
  colPlatform: string;
  colLength: string;
  colStatus: string;
  colTag: string;
  colDate: string;
  colActions: string;
  copiedLabel: string;
  historyTitle: string;
  historySubtitle: string;
  historySessionsTab: string;
  historyCheckedTab: string;
  historyErrorsTab: string;
  historyEmpty: string;
  settingsTitle: string;
  settingsSubtitle: string;
  languageLabel: string;
  themeLabel: string;
  overlayPrefsTitle: string;
  overlaySizeLabel: string;
  overlayTransparencyLabel: string;
  autoResumeLabel: string;
  notificationsTitle: string;
  notifSoundLabel: string;
  notifVibrationLabel: string;
  dangerZoneTitle: string;
  clearHistoryBtn: string;
  clearResultsBtn: string;
  confirmClearHistoryTitle: string;
  confirmClearHistoryBody: string;
  confirmClearResultsTitle: string;
  confirmClearResultsBody: string;
  confirmBtn: string;
  cancelBtn: string;
  configSyncTitle: string;
  exportConfigBtn: string;
  importConfigBtn: string;
  androidBuildSectionTitle: string;
  androidCapabilitiesList: string;
}

export const TRANSLATIONS: Record<AppLanguage, TranslationCatalog> = {
  uz: {
    appName: 'HandleProbe',
    navDashboard: 'Boshqaruv',
    navGenerator: 'Generator',
    navResults: 'Natijalar',
    navHistory: 'Tarix',
    navSettings: 'Sozlamalar',
    themeDark: 'Tungi mavzu',
    themeLight: 'Kunduzgi mavzu',
    honestPlatformTitle: 'Web boshqaruv markazi · Android Native asosiy ijrochi',
    honestPlatformBody:
      'Brauzer muhitida suzuvchi panel (Overlay), Accessibility Service va boshqa ilovalar ekranini o‘qish texnik jihatdan mavjud emas. Web qism real kombinatsiya generatsiyasi, tarix, eksport va Android konfiguratsiya sinxronizatsiyasi uchun ishlaydi; haqiqiy ekran tekshiruvi Android ilovasida bajariladi.',
    platformInstagram: 'Instagram (4+)',
    platformTelegram: 'Telegram (5+)',
    searchModeLabel: 'Qidiruv rejimi',
    modeContinue: 'Continue (Davom etish)',
    modeSkipChecked: 'Skip Checked (Tekshirilganni o‘tkazish)',
    modeRestart: 'Restart from Zero (Noldan boshlash)',
    speedStandard: 'Standart',
    speedAdaptive: 'Adaptiv',
    dashboardOverview: 'Umumiy ko‘rsatkichlar',
    storageQuotaLabel: 'Lokal xotira bandligi',
    storageLowWarning: 'Qurilma xotirasi kam qoldi — eski tarixni tozalash tavsiya etiladi.',
    activeSessionLabel: 'Oxirgi saqlangan checkpoint',
    noActiveSession: 'Hali generatsiya sessiyasi boshlanmagan',
    quickExportBtn: 'Natijalarni eksport qilish',
    openGeneratorBtn: 'Generatorni ochish',
    openResultsBtn: 'Natijalar menejeri',
    statTotalAvailable: 'Tasdiqlangan natijalar',
    statTotalChecked: 'Tekshirilgan tarix',
    statTotalSessions: 'Sessiyalar soni',
    statErrorLogs: 'Xatolik jurnali',
    generatorTitle: 'Professional Username Generator',
    generatorSubtitle:
      'BigInt lazy iterator, platforma qoidalari filtri va dublikatlardan himoyalangan partiya generatsiyasi.',
    minLengthLabel: 'Min uzunlik',
    maxLengthLabel: 'Max uzunlik',
    charsetLetters: 'Harflar (a–z)',
    charsetDigits: 'Raqamlar (0–9)',
    charsetUnderscore: 'Pastki chiziq (_)',
    charsetDot: 'Nuqta (.)',
    prefixLabel: 'Prefix (boshlanishi)',
    suffixLabel: 'Suffix (tugashi)',
    containsLabel: 'Ichida bo‘lsin',
    excludeLabel: 'Istisno belgilar',
    customPatternLabel: 'Maxsus shablon (masalan: uzb**, **777, j***r)',
    customPatternPlaceholder: 'uzb** yoki *uzb*',
    underscoreWildcardLabel: '_ belgisini wildcard slot sifatida ishlatish',
    orderSequential: 'Ketma-ket',
    orderRandom: 'Tasodifiy (takrorsiz)',
    importListTab: 'Ro‘yxat importi',
    patternBuilderTab: 'Parametrlar / Shablon',
    importPlaceholder: 'Username ro‘yxatini kiriting (har bir qatorda bitta yoki vergul bilan)...',
    importFileBtn: '.TXT / .CSV fayl yuklash',
    totalCombinationsLabel: 'Jami mumkin bo‘lgan kombinatsiyalar',
    batchSizeLabel: 'Partiya hajmi',
    generateBatchBtn: 'Partiya generatsiya qilish',
    resetCursorBtn: 'Kursorni nolga qaytarish',
    exportBatchTxtBtn: 'Partiyani .TXT yuklash',
    batchPreviewTitle: 'Generatsiya qilingan partiya',
    batchEmptyTitle: 'Hali partiya yaratilmagan',
    batchEmptyBody:
      'Parametrlarni tanlang va "Partiya generatsiya qilish" tugmasini bosing. Yaroqsiz kombinatsiyalar avtomatik chiqarib tashlanadi.',
    saveUnknownToResultsBtn: 'UNKNOWN sifatida saqlash',
    skippedInvalidLabel: 'Yaroqsiz o‘tkazildi',
    skippedDuplicateLabel: 'Dublikat o‘tkazildi',
    resultsTitle: 'Natijalar menejeri',
    resultsSubtitle:
      'Sun’iy limitsiz IndexedDB ombori. Faqat tasdiqlangan yoki foydalanuvchi kiritgan yozuvlar saqlanadi.',
    searchPlaceholder: 'Username yoki teg bo‘yicha qidirish...',
    filterAllPlatforms: 'Barcha platformalar',
    filterAllLengths: 'Barcha uzunliklar',
    filterAllStatuses: 'Barcha holatlar',
    filterFavoritesOnly: 'Faqat saralanganlar',
    sortNewest: 'Eng yangi',
    sortAlpha: 'Alifbo (A–Z)',
    sortLength: 'Uzunlik bo‘yicha',
    selectAllBtn: 'Barchasini tanlash',
    clearSelectionBtn: 'Tanlovni bekor qilish',
    copySelectedBtn: 'Tanlanganlarni nusxalash',
    deleteSelectedBtn: 'Tanlanganlarni o‘chirish',
    exportSelectedBtn: 'Tanlanganni eksport',
    exportAllBtn: 'Barchasini eksport',
    addVerifiedTitle: 'Tasdiqlangan yozuv qo‘shish',
    addVerifiedPlaceholder: 'username kiriting',
    addVerifiedBtn: 'Qo‘shish',
    resultsEmptyTitle: 'Saqlangan natijalar yo‘q',
    resultsEmptyBody:
      'Soxta yoki taxminiy natijalar qo‘shilmaydi. Android ilovadan eksport qilingan yoki qo‘lda tasdiqlangan yozuvlar bu yerda ko‘rinadi.',
    colUsername: 'Username',
    colPlatform: 'Platforma',
    colLength: 'Uzunlik',
    colStatus: 'Holat',
    colTag: 'Teg',
    colDate: 'Sana',
    colActions: 'Amallar',
    copiedLabel: 'Nusxalandi',
    historyTitle: 'Qidiruv tarixi va jurnallar',
    historySubtitle: 'Platforma kesimida tekshiruv tarixi, sessiyalar va xatoliklar jurnali.',
    historySessionsTab: 'Sessiyalar',
    historyCheckedTab: 'Tekshirilganlar',
    historyErrorsTab: 'Xatoliklar',
    historyEmpty: 'Hozircha yozuvlar mavjud emas.',
    settingsTitle: 'Ilova va Android sinxronizatsiya sozlamalari',
    settingsSubtitle: 'Til, mavzu, suzuvchi panel parametrlari va ma’lumotlarni boshqarish.',
    languageLabel: 'Interfeys tili',
    themeLabel: 'Mavzu (Theme)',
    overlayPrefsTitle: 'Android suzuvchi panel sozlamalari (sinxron eksport uchun)',
    overlaySizeLabel: 'Panel o‘lchami',
    overlayTransparencyLabel: 'Shaffoflik',
    autoResumeLabel: 'UI qaytganda ruxsat etilgan xavfsiz davom etish',
    notificationsTitle: 'Bildirishnoma sozlamalari',
    notifSoundLabel: 'Ovoz',
    notifVibrationLabel: 'Vibratsiya',
    dangerZoneTitle: 'Ma’lumotlarni tozalash',
    clearHistoryBtn: 'Tarixni tozalash (Clear History)',
    clearResultsBtn: 'Natijalarni tozalash (Clear Results)',
    confirmClearHistoryTitle: 'Qidiruv tarixini tozalaysizmi?',
    confirmClearHistoryBody:
      'Tekshirilgan username’lar tarixi va checkpointlar o‘chiriladi. Saqlangan Natijalar kolleksiyasiga tegilmaydi.',
    confirmClearResultsTitle: 'Saqlangan natijalarni o‘chirasizmi?',
    confirmClearResultsBody:
      'Barcha saqlangan natijalar va saralanganlar butunlay o‘chiriladi. Bu amalni ortga qaytarib bo‘lmaydi.',
    confirmBtn: 'Tasdiqlash',
    cancelBtn: 'Bekor qilish',
    configSyncTitle: 'Android ↔ Web Konfiguratsiya sinxronizatsiyasi',
    exportConfigBtn: 'Konfiguratsiyani eksport (.json)',
    importConfigBtn: 'Konfiguratsiyani import (.json)',
    androidBuildSectionTitle: 'Android Native Arxitektura',
    androidCapabilitiesList:
      'SQLite (9 jadval) · 17-holatli State Machine · Drag/Minimize Overlay · Multi-Signal UZ/RU/EN UI Adapter · Trilingual Compose UI',
  },
  ru: {
    appName: 'HandleProbe',
    navDashboard: 'Обзор',
    navGenerator: 'Генератор',
    navResults: 'Результаты',
    navHistory: 'История',
    navSettings: 'Настройки',
    themeDark: 'Тёмная тема',
    themeLight: 'Светлая тема',
    honestPlatformTitle: 'Веб-консоль управления · Основной движок на Android Native',
    honestPlatformBody:
      'В браузере технически недоступны плавающая панель (Overlay), Accessibility Service и чтение экранов других приложений. Веб-версия выполняет реальную генерацию комбинаций, ведение истории, экспорт и синхронизацию настроек; проверка экранов выполняется в Android-приложении.',
    platformInstagram: 'Instagram (4+)',
    platformTelegram: 'Telegram (5+)',
    searchModeLabel: 'Режим поиска',
    modeContinue: 'Continue (Продолжить)',
    modeSkipChecked: 'Skip Checked (Пропускать проверенные)',
    modeRestart: 'Restart from Zero (Сначала)',
    speedStandard: 'Стандарт',
    speedAdaptive: 'Адаптивный',
    dashboardOverview: 'Сводка по базе',
    storageQuotaLabel: 'Локальное хранилище',
    storageLowWarning: 'Мало свободного места — рекомендуется очистить старую историю.',
    activeSessionLabel: 'Последний сохранённый checkpoint',
    noActiveSession: 'Сессия генерации ещё не запускалась',
    quickExportBtn: 'Экспорт результатов',
    openGeneratorBtn: 'Открыть генератор',
    openResultsBtn: 'Менеджер результатов',
    statTotalAvailable: 'Подтверждённые результаты',
    statTotalChecked: 'История проверок',
    statTotalSessions: 'Сессии',
    statErrorLogs: 'Журнал ошибок',
    generatorTitle: 'Профессиональный генератор Username',
    generatorSubtitle:
      'Ленивый BigInt-итератор, строгая валидация правил платформ и защита от дубликатов.',
    minLengthLabel: 'Мин. длина',
    maxLengthLabel: 'Макс. длина',
    charsetLetters: 'Буквы (a–z)',
    charsetDigits: 'Цифры (0–9)',
    charsetUnderscore: 'Подчёркивание (_)',
    charsetDot: 'Точка (.)',
    prefixLabel: 'Prefix (начало)',
    suffixLabel: 'Suffix (окончание)',
    containsLabel: 'Содержит',
    excludeLabel: 'Исключить символы',
    customPatternLabel: 'Свой шаблон (например: uzb**, **777, j***r)',
    customPatternPlaceholder: 'uzb** или *uzb*',
    underscoreWildcardLabel: 'Считать _ слотом подстановки',
    orderSequential: 'Последовательно',
    orderRandom: 'Случайно (без повторов)',
    importListTab: 'Импорт списка',
    patternBuilderTab: 'Параметры / Шаблон',
    importPlaceholder: 'Вставьте список username (по одному в строке или через запятую)...',
    importFileBtn: 'Загрузить .TXT / .CSV',
    totalCombinationsLabel: 'Всего допустимых комбинаций',
    batchSizeLabel: 'Размер пакета',
    generateBatchBtn: 'Сгенерировать пакет',
    resetCursorBtn: 'Сбросить курсор',
    exportBatchTxtBtn: 'Скачать пакет .TXT',
    batchPreviewTitle: 'Сгенерированный пакет',
    batchEmptyTitle: 'Пакет ещё не сформирован',
    batchEmptyBody:
      'Настройте параметры и нажмите «Сгенерировать пакет». Невалидные комбинации отфильтровываются автоматически.',
    saveUnknownToResultsBtn: 'Сохранить как UNKNOWN',
    skippedInvalidLabel: 'Пропущено невалидных',
    skippedDuplicateLabel: 'Пропущено дубликатов',
    resultsTitle: 'Менеджер результатов',
    resultsSubtitle:
      'Хранилище IndexedDB без искусственных лимитов. Сохраняются только подтверждённые или добавленные пользователем записи.',
    searchPlaceholder: 'Поиск по username или тегу...',
    filterAllPlatforms: 'Все платформы',
    filterAllLengths: 'Любая длина',
    filterAllStatuses: 'Все статусы',
    filterFavoritesOnly: 'Только избранное',
    sortNewest: 'Сначала новые',
    sortAlpha: 'По алфавиту',
    sortLength: 'По длине',
    selectAllBtn: 'Выбрать все',
    clearSelectionBtn: 'Снять выбор',
    copySelectedBtn: 'Копировать выбранные',
    deleteSelectedBtn: 'Удалить выбранные',
    exportSelectedBtn: 'Экспорт выбранных',
    exportAllBtn: 'Экспорт всех',
    addVerifiedTitle: 'Добавить проверенную запись',
    addVerifiedPlaceholder: 'введите username',
    addVerifiedBtn: 'Добавить',
    resultsEmptyTitle: 'Сохранённых результатов нет',
    resultsEmptyBody:
      'Фиктивные или случайные результаты не создаются. Здесь отображаются импортированные или подтверждённые записи.',
    colUsername: 'Username',
    colPlatform: 'Платформа',
    colLength: 'Длина',
    colStatus: 'Статус',
    colTag: 'Тег',
    colDate: 'Дата',
    colActions: 'Действия',
    copiedLabel: 'Скопировано',
    historyTitle: 'История проверок и журналы',
    historySubtitle: 'Раздельная история по платформам, сессии и лог ошибок.',
    historySessionsTab: 'Сессии',
    historyCheckedTab: 'Проверенные',
    historyErrorsTab: 'Ошибки',
    historyEmpty: 'Записи пока отсутствуют.',
    settingsTitle: 'Настройки приложения и синхронизации с Android',
    settingsSubtitle: 'Язык, тема, параметры плавающей панели и управление базой.',
    languageLabel: 'Язык интерфейса',
    themeLabel: 'Тема оформления',
    overlayPrefsTitle: 'Параметры плавающей панели Android (для экспорта)',
    overlaySizeLabel: 'Размер панели',
    overlayTransparencyLabel: 'Прозрачность',
    autoResumeLabel: 'Безопасное автопродолжение при возврате UI',
    notificationsTitle: 'Настройки уведомлений',
    notifSoundLabel: 'Звук',
    notifVibrationLabel: 'Вибрация',
    dangerZoneTitle: 'Очистка данных',
    clearHistoryBtn: 'Очистить историю (Clear History)',
    clearResultsBtn: 'Очистить результаты (Clear Results)',
    confirmClearHistoryTitle: 'Очистить историю проверок?',
    confirmClearHistoryBody:
      'История проверенных username и контрольные точки будут удалены. Коллекция результатов останется нетронутой.',
    confirmClearResultsTitle: 'Удалить все сохранённые результаты?',
    confirmClearResultsBody:
      'Все сохранённые результаты и избранное будут безвозвратно удалены.',
    confirmBtn: 'Подтвердить',
    cancelBtn: 'Отмена',
    configSyncTitle: 'Синхронизация конфигурации Android ↔ Web',
    exportConfigBtn: 'Экспорт конфигурации (.json)',
    importConfigBtn: 'Импорт конфигурации (.json)',
    androidBuildSectionTitle: 'Архитектура Android Native',
    androidCapabilitiesList:
      'SQLite (9 таблиц) · State Machine (17 состояний) · Плавающая панель · Мультиязычный UI-адаптер UZ/RU/EN · Compose UI',
  },
  en: {
    appName: 'HandleProbe',
    navDashboard: 'Dashboard',
    navGenerator: 'Generator',
    navResults: 'Results',
    navHistory: 'History',
    navSettings: 'Settings',
    themeDark: 'Dark Mode',
    themeLight: 'Light Mode',
    honestPlatformTitle: 'Web Management Console · Android Native Execution Engine',
    honestPlatformBody:
      'Browser sandboxes cannot render system-wide floating overlays, run AccessibilityService, or inspect other apps. This Web console handles real username generation, history, export, and Android config sync without any simulated availability results.',
    platformInstagram: 'Instagram (4+)',
    platformTelegram: 'Telegram (5+)',
    searchModeLabel: 'Search Mode',
    modeContinue: 'Continue (Resume Checkpoint)',
    modeSkipChecked: 'Skip Checked',
    modeRestart: 'Restart from Zero',
    speedStandard: 'Standard',
    speedAdaptive: 'Adaptive',
    dashboardOverview: 'Workspace Overview',
    storageQuotaLabel: 'Local Storage Usage',
    storageLowWarning: 'Device storage is running low — consider clearing old history.',
    activeSessionLabel: 'Latest Saved Checkpoint',
    noActiveSession: 'No generation session started yet',
    quickExportBtn: 'Export Results',
    openGeneratorBtn: 'Open Generator',
    openResultsBtn: 'Open Results Manager',
    statTotalAvailable: 'Saved Results',
    statTotalChecked: 'Checked History',
    statTotalSessions: 'Sessions',
    statErrorLogs: 'Error Logs',
    generatorTitle: 'Username Generator',
    generatorSubtitle:
      'O(1) RAM BigInt lazy iterator, platform rule validation, and duplicate-free batch generation.',
    minLengthLabel: 'Min Length',
    maxLengthLabel: 'Max Length',
    charsetLetters: 'Letters (a–z)',
    charsetDigits: 'Digits (0–9)',
    charsetUnderscore: 'Underscore (_)',
    charsetDot: 'Dot (.)',
    prefixLabel: 'Prefix',
    suffixLabel: 'Suffix',
    containsLabel: 'Contains',
    excludeLabel: 'Exclude Characters',
    customPatternLabel: 'Custom Pattern (e.g. uzb**, **777, j***r)',
    customPatternPlaceholder: 'uzb** or *uzb*',
    underscoreWildcardLabel: 'Treat _ as wildcard slot',
    orderSequential: 'Sequential',
    orderRandom: 'Random (Non-repeating)',
    importListTab: 'Custom List Import',
    patternBuilderTab: 'Rules / Pattern',
    importPlaceholder: 'Paste usernames (one per line or comma-separated)...',
    importFileBtn: 'Load .TXT / .CSV',
    totalCombinationsLabel: 'Total Valid Combination Space',
    batchSizeLabel: 'Batch Size',
    generateBatchBtn: 'Generate Batch',
    resetCursorBtn: 'Reset Cursor',
    exportBatchTxtBtn: 'Download Batch .TXT',
    batchPreviewTitle: 'Generated Batch',
    batchEmptyTitle: 'No batch generated yet',
    batchEmptyBody:
      'Configure constraints and click "Generate Batch". Invalid platform combinations are automatically filtered out.',
    saveUnknownToResultsBtn: 'Save as UNKNOWN',
    skippedInvalidLabel: 'Skipped invalid',
    skippedDuplicateLabel: 'Skipped duplicates',
    resultsTitle: 'Results Manager',
    resultsSubtitle:
      'Unlimited local IndexedDB storage. Only verified or explicitly imported records are persisted.',
    searchPlaceholder: 'Search username or tag...',
    filterAllPlatforms: 'All Platforms',
    filterAllLengths: 'All Lengths',
    filterAllStatuses: 'All Statuses',
    filterFavoritesOnly: 'Favorites Only',
    sortNewest: 'Newest First',
    sortAlpha: 'Alphabetical',
    sortLength: 'By Length',
    selectAllBtn: 'Select All',
    clearSelectionBtn: 'Clear Selection',
    copySelectedBtn: 'Copy Selected',
    deleteSelectedBtn: 'Delete Selected',
    exportSelectedBtn: 'Export Selected',
    exportAllBtn: 'Export All',
    addVerifiedTitle: 'Record Verified Handle',
    addVerifiedPlaceholder: 'enter username',
    addVerifiedBtn: 'Add',
    resultsEmptyTitle: 'No saved results yet',
    resultsEmptyBody:
      'Simulated or guessed results are disabled. Verified records or imported results appear here.',
    colUsername: 'Username',
    colPlatform: 'Platform',
    colLength: 'Length',
    colStatus: 'Status',
    colTag: 'Tag',
    colDate: 'Date',
    colActions: 'Actions',
    copiedLabel: 'Copied',
    historyTitle: 'Search History & Logs',
    historySubtitle: 'Per-platform check history, search sessions, and error logs.',
    historySessionsTab: 'Sessions',
    historyCheckedTab: 'Checked Handles',
    historyErrorsTab: 'Error Logs',
    historyEmpty: 'No records recorded yet.',
    settingsTitle: 'App & Android Sync Settings',
    settingsSubtitle: 'Language, theme, floating overlay preferences, and storage controls.',
    languageLabel: 'Language',
    themeLabel: 'Theme',
    overlayPrefsTitle: 'Android Floating Overlay Preferences (for config sync)',
    overlaySizeLabel: 'Overlay Size',
    overlayTransparencyLabel: 'Transparency',
    autoResumeLabel: 'Safe auto-resume when target UI returns',
    notificationsTitle: 'Notification Preferences',
    notifSoundLabel: 'Sound',
    notifVibrationLabel: 'Vibration',
    dangerZoneTitle: 'Data Management',
    clearHistoryBtn: 'Clear History',
    clearResultsBtn: 'Clear Results',
    confirmClearHistoryTitle: 'Clear search history?',
    confirmClearHistoryBody:
      'This deletes checked handle history and generator checkpoints. Saved Results are preserved.',
    confirmClearResultsTitle: 'Clear all saved results?',
    confirmClearResultsBody:
      'This permanently deletes all saved handles and favorites.',
    confirmBtn: 'Confirm',
    cancelBtn: 'Cancel',
    configSyncTitle: 'Android ↔ Web Config Sync',
    exportConfigBtn: 'Export Config (.json)',
    importConfigBtn: 'Import Config (.json)',
    androidBuildSectionTitle: 'Android Native Architecture',
    androidCapabilitiesList:
      'SQLite (9 tables) · 17-State Engine · Floating Overlay · Multi-Language UZ/RU/EN UI Adapters · Compose UI',
  },
};

export function t(lang: AppLanguage): TranslationCatalog {
  return TRANSLATIONS[lang] ?? TRANSLATIONS.uz;
}

export function validateTranslationParity(): { ok: boolean; missing: string[] } {
  const baseKeys = Object.keys(TRANSLATIONS.en).sort();
  const missing: string[] = [];
  (['uz', 'ru'] as const).forEach((lang) => {
    const dict = TRANSLATIONS[lang] as unknown as Record<string, string>;
    for (const key of baseKeys) {
      if (typeof dict[key] !== 'string' || dict[key].trim().length === 0) {
        missing.push(`${lang}.${key}`);
      }
    }
  });
  return { ok: missing.length === 0, missing };
}
