export type TargetPlatform = 'instagram' | 'telegram';

export type EngineState =
  | 'IDLE'
  | 'INITIALIZING'
  | 'WAITING_FOR_PERMISSION'
  | 'WAITING_FOR_UI'
  | 'UI_DETECTED'
  | 'READY'
  | 'RUNNING'
  | 'VERIFYING'
  | 'SAVING'
  | 'PAUSED'
  | 'UI_LOST'
  | 'NETWORK_ERROR'
  | 'RATE_LIMITED'
  | 'RECOVERING'
  | 'COMPLETED'
  | 'STOPPED'
  | 'ERROR';

export type UsernameStatus =
  | 'AVAILABLE'
  | 'TAKEN'
  | 'RESERVED'
  | 'INVALID'
  | 'UNKNOWN'
  | 'TIMEOUT'
  | 'NETWORK_ERROR'
  | 'RATE_LIMITED';

export type SearchMode = 'CONTINUE' | 'SKIP_CHECKED' | 'RESTART_FROM_ZERO';
export type SpeedMode = 'STANDARD' | 'ADAPTIVE';
export type OrderMode = 'sequential' | 'random';
export type AppLanguage = 'uz' | 'ru' | 'en';
export type AppTheme = 'dark' | 'light';
export type OverlaySize = 'compact' | 'standard' | 'large';
export type NavTab = 'dashboard' | 'generator' | 'results' | 'history' | 'settings';

export interface GeneratorConfig {
  platform: TargetPlatform;
  minLength: number;
  maxLength: number;
  includeLowercase: boolean;
  includeDigits: boolean;
  includeUnderscore: boolean;
  includeDot: boolean;
  prefix: string;
  suffix: string;
  contains: string;
  excludeChars: string;
  customPattern: string;
  underscoreAsWildcard: boolean;
  orderMode: OrderMode;
  useImportedList: boolean;
  importedList: string[];
}

export interface SearchSessionRecord {
  id: string;
  platform: TargetPlatform;
  searchMode: SearchMode;
  speedMode: SpeedMode;
  state: EngineState;
  startedAt: number;
  updatedAt: number;
  endedAt: number | null;
  generatedCount: number;
  checkedCount: number;
  availableCount: number;
  takenCount: number;
  invalidCount: number;
  unknownCount: number;
  skippedDuplicatesCount: number;
  errorCount: number;
  currentUsername: string;
  configSnapshotJson: string;
}

export interface CheckedUsernameRecord {
  key: string; // `${platform}:${normalizedUsername}`
  platform: TargetPlatform;
  username: string;
  normalizedUsername: string;
  status: UsernameStatus;
  sessionId: string;
  checkedAt: number;
  source: 'generator' | 'import' | 'manual';
}

export interface AvailableUsernameRecord {
  key: string; // `${platform}:${normalizedUsername}`
  platform: TargetPlatform;
  username: string;
  normalizedUsername: string;
  length: number;
  status: UsernameStatus;
  isFavorite: boolean;
  sessionId: string;
  patternTag: string;
  verifiedAt: number;
  notes: string;
}

export interface SearchConfigurationRecord {
  id: string;
  name: string;
  platform: TargetPlatform;
  config: GeneratorConfig;
  updatedAt: number;
}

export interface GeneratorCheckpointRecord {
  key: string; // `${platform}`
  platform: TargetPlatform;
  sessionId: string;
  currentLength: number;
  cursorIndex: string; // BigInt serialized as decimal string
  shuffleSeed: string; // BigInt serialized as decimal string
  importIndex: number;
  generatedCount: number;
  updatedAt: number;
}

export interface RetryQueueRecord {
  id: string;
  platform: TargetPlatform;
  normalizedUsername: string;
  reason: UsernameStatus;
  attempts: number;
  nextRetryAt: number;
  createdAt: number;
}

export interface ErrorLogRecord {
  id: string;
  sessionId: string;
  platform: TargetPlatform;
  code: string;
  message: string;
  createdAt: number;
}

export interface NotificationSettings {
  enabled: boolean;
  sound: boolean;
  vibration: boolean;
  onUsernameFound: boolean;
  onSearchCompleted: boolean;
  onUiLost: boolean;
  onPermissionRevoked: boolean;
  onNetworkLost: boolean;
  onRateLimited: boolean;
  onLowStorage: boolean;
  onStopped: boolean;
}

export interface AppSettingsRecord {
  id: 'global';
  language: AppLanguage;
  theme: AppTheme;
  activePlatform: TargetPlatform;
  searchMode: SearchMode;
  speedMode: SpeedMode;
  autoResumeOnUiReturn: boolean;
  overlaySize: OverlaySize;
  overlayTransparency: number; // 0.5 .. 1.0
  defaultExportFormat: 'txt' | 'csv' | 'json';
  notifications: NotificationSettings;
  updatedAt: number;
}

export interface TargetPoint {
  x: number;
  y: number;
}

export interface TargetConfigurationRecord {
  platform: TargetPlatform;
  inputTarget: TargetPoint;
  availabilityTarget: TargetPoint;
  errorTarget: TargetPoint;
  screenWidth: number;
  screenHeight: number;
  densityDpi: number;
  orientation: 'portrait' | 'landscape';
  updatedAt: number;
}

export interface RuntimeStatistics {
  generated: number;
  checked: number;
  available: number;
  taken: number;
  invalid: number;
  unknown: number;
  skippedDuplicates: number;
  errors: number;
  checksPerMinute: number;
  elapsedMs: number;
  currentUsername: string;
  currentSessionId: string | null;
  checkedInRange: bigint;
  totalCombinations: bigint;
  remainingCombinations: bigint;
}

export const DEFAULT_GENERATOR_CONFIG: GeneratorConfig = {
  platform: 'instagram',
  minLength: 4,
  maxLength: 5,
  includeLowercase: true,
  includeDigits: true,
  includeUnderscore: false,
  includeDot: false,
  prefix: '',
  suffix: '',
  contains: '',
  excludeChars: '',
  customPattern: '',
  underscoreAsWildcard: true,
  orderMode: 'sequential',
  useImportedList: false,
  importedList: [],
};

export const DEFAULT_APP_SETTINGS: AppSettingsRecord = {
  id: 'global',
  language: 'uz',
  theme: 'dark',
  activePlatform: 'instagram',
  searchMode: 'SKIP_CHECKED',
  speedMode: 'STANDARD',
  autoResumeOnUiReturn: false,
  overlaySize: 'standard',
  overlayTransparency: 0.94,
  defaultExportFormat: 'txt',
  notifications: {
    enabled: true,
    sound: true,
    vibration: true,
    onUsernameFound: true,
    onSearchCompleted: true,
    onUiLost: true,
    onPermissionRevoked: true,
    onNetworkLost: true,
    onRateLimited: true,
    onLowStorage: true,
    onStopped: true,
  },
  updatedAt: Date.now(),
};
