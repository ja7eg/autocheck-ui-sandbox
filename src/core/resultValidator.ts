import { normalizeUsername, validatePlatformHandle } from './generator';
import type { AvailableUsernameRecord, TargetPlatform, UsernameStatus } from './types';

export interface SignalValidationInput {
  platform: TargetPlatform;
  checkedUsername: string;
  observedInputText: string;
  accessibilityTexts: string[];
  hasGreenIndicatorPixel: boolean;
  hasRedIndicatorPixel: boolean;
  timedOut?: boolean;
  networkDisconnected?: boolean;
}

export interface ValidatedOutcome {
  status: UsernameStatus;
  confidenceReason: string;
  shouldPersistAvailable: boolean;
}

const RATE_LIMIT_PATTERNS = [
  'try again later',
  'too many requests',
  'rate limit',
  'please wait a few minutes',
  'flood',
  'captcha',
  'слишком много запросов',
  'попробуйте позже',
  'подождите',
  'juda ko‘p so‘rov',
  'keyinroq urinib ko‘ring',
];

const NETWORK_ERROR_PATTERNS = [
  'no internet',
  'network error',
  'couldn\'t connect',
  'connection lost',
  'offline',
  'нет подключения',
  'ошибка сети',
  'internet yo‘q',
  'tarmoq xatosi',
];

const RESERVED_PATTERNS = [
  'available for purchase',
  'collectible',
  'reserved',
  'fragment',
  'зарезервировано',
  'доступно для покупки',
];

const TAKEN_PATTERNS = [
  'username is not available',
  'this username is already taken',
  'already taken',
  'isn\'t available',
  'имя пользователя недоступно',
  'имя пользователя уже занято',
  'bu foydalanuvchi nomi band',
];

const INVALID_PATTERNS = [
  'contains invalid characters',
  'sorry, this username is invalid',
  'choose a username to continue',
  'at least 5 characters',
  'недопустимые символы',
  'некорректное имя',
  'noto‘g‘ri belgilar',
];

/**
 * Strict multi-signal verification.
 * - Never assumes AVAILABLE from green pixel alone.
 * - Rejects stale UI readouts where observedInputText != checkedUsername.
 * - Returns UNKNOWN whenever signals conflict or lack semantic confirmation.
 */
export function validateObservedOutcome(input: SignalValidationInput): ValidatedOutcome {
  const checkedNorm = normalizeUsername(input.checkedUsername);
  const observedNorm = normalizeUsername(input.observedInputText);

  if (input.networkDisconnected) {
    return {
      status: 'NETWORK_ERROR',
      confidenceReason: 'Network disconnected during verification',
      shouldPersistAvailable: false,
    };
  }

  if (!checkedNorm || observedNorm !== checkedNorm) {
    return {
      status: 'UNKNOWN',
      confidenceReason: 'Input field mismatch (stale readout prevented)',
      shouldPersistAvailable: false,
    };
  }

  const syntax = validatePlatformHandle(checkedNorm, input.platform);
  if (!syntax.valid) {
    return {
      status: 'INVALID',
      confidenceReason: syntax.reason ?? 'Failed platform syntax validation',
      shouldPersistAvailable: false,
    };
  }

  const joined = input.accessibilityTexts.join('\n').toLowerCase();

  if (RATE_LIMIT_PATTERNS.some((p) => joined.includes(p))) {
    return {
      status: 'RATE_LIMITED',
      confidenceReason: 'Platform restriction or rate-limit text detected',
      shouldPersistAvailable: false,
    };
  }

  if (NETWORK_ERROR_PATTERNS.some((p) => joined.includes(p))) {
    return {
      status: 'NETWORK_ERROR',
      confidenceReason: 'Network error banner detected',
      shouldPersistAvailable: false,
    };
  }

  if (input.timedOut) {
    return {
      status: 'TIMEOUT',
      confidenceReason: 'Verification timed out before confirmation',
      shouldPersistAvailable: false,
    };
  }

  const textReserved = RESERVED_PATTERNS.some((p) => joined.includes(p));
  const textTaken = TAKEN_PATTERNS.some((p) => joined.includes(p));
  const textInvalid = INVALID_PATTERNS.some((p) => joined.includes(p));

  const tgAvailableText =
    input.platform === 'telegram' &&
    joined.includes(`${checkedNorm} is available`);
  const igAvailableConfirmed =
    input.platform === 'instagram' &&
    input.hasGreenIndicatorPixel &&
    !input.hasRedIndicatorPixel &&
    !textTaken &&
    !textInvalid &&
    !textReserved &&
    input.accessibilityTexts.some((line) => line.trim().toLowerCase() === checkedNorm);

  // Conflicting signals -> strictly UNKNOWN
  if ((tgAvailableText || igAvailableConfirmed) && (input.hasRedIndicatorPixel || textTaken || textInvalid)) {
    return {
      status: 'UNKNOWN',
      confidenceReason: 'Conflicting positive and negative UI signals',
      shouldPersistAvailable: false,
    };
  }

  if (textReserved) {
    return {
      status: 'RESERVED',
      confidenceReason: 'Collectible / reserved notice detected',
      shouldPersistAvailable: false,
    };
  }

  if (textInvalid) {
    return {
      status: 'INVALID',
      confidenceReason: 'Platform reported invalid characters/format',
      shouldPersistAvailable: false,
    };
  }

  if (textTaken || (input.hasRedIndicatorPixel && !input.hasGreenIndicatorPixel)) {
    return {
      status: 'TAKEN',
      confidenceReason: 'Confirmed unavailable by screen state',
      shouldPersistAvailable: false,
    };
  }

  if (tgAvailableText || igAvailableConfirmed) {
    return {
      status: 'AVAILABLE',
      confidenceReason: 'Multi-signal availability confirmation matched checked handle',
      shouldPersistAvailable: true,
    };
  }

  // Green color alone without input/semantic corroboration is NOT sufficient
  if (input.hasGreenIndicatorPixel) {
    return {
      status: 'UNKNOWN',
      confidenceReason: 'Green indicator without semantic handle confirmation -> UNKNOWN',
      shouldPersistAvailable: false,
    };
  }

  return {
    status: 'UNKNOWN',
    confidenceReason: 'Insufficient confirmation signals',
    shouldPersistAvailable: false,
  };
}

export function formatResultsAsTxt(records: AvailableUsernameRecord[]): string {
  if (records.length === 0) {
    return '# HandleProbe — No confirmed records in selection\n';
  }
  const lines = new Array<string>(records.length);
  for (let i = 0; i < records.length; i++) {
    const r = records[i];
    lines[i] = `${r.username} | ${r.platform.toUpperCase()} | ${r.status} | ${r.patternTag} | ${new Date(r.verifiedAt).toISOString()}`;
  }
  return `${lines.join('\n')}\n`;
}

function escapeCsvCell(value: string): string {
  if (value.includes(',') || value.includes('"') || value.includes('\n')) {
    return `"${value.replace(/"/g, '""')}"`;
  }
  return value;
}

export function formatResultsAsCsv(records: AvailableUsernameRecord[]): string {
  const header = 'username,platform,length,status,favorite,pattern_tag,verified_at,notes';
  const lines = new Array<string>(records.length + 1);
  lines[0] = header;
  for (let i = 0; i < records.length; i++) {
    const r = records[i];
    lines[i + 1] = [
      escapeCsvCell(r.username),
      r.platform,
      String(r.length),
      r.status,
      r.isFavorite ? 'true' : 'false',
      escapeCsvCell(r.patternTag),
      new Date(r.verifiedAt).toISOString(),
      escapeCsvCell(r.notes),
    ].join(',');
  }
  return `${lines.join('\n')}\n`;
}

export function formatResultsAsJson(records: AvailableUsernameRecord[]): string {
  return JSON.stringify(
    {
      exportedAt: new Date().toISOString(),
      total: records.length,
      records,
    },
    null,
    2
  );
}
