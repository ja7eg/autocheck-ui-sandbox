import type { GeneratorCheckpointRecord, GeneratorConfig, TargetPlatform } from './types';

export const LETTERS = 'abcdefghijklmnopqrstuvwxyz';
export const DIGITS = '0123456789';

export interface ValidationResult {
  valid: boolean;
  reason: string | null;
}

export function minLengthForPlatform(platform: TargetPlatform): number {
  return platform === 'telegram' ? 5 : 1;
}

export function maxLengthForPlatform(platform: TargetPlatform): number {
  return platform === 'telegram' ? 32 : 30;
}

export function recommendedMinLength(platform: TargetPlatform): number {
  return platform === 'telegram' ? 5 : 4;
}

export function normalizeUsername(raw: string): string {
  return raw.trim().replace(/^@+/, '').toLowerCase();
}

export function normalizeGeneratorConfig(cfg: GeneratorConfig): GeneratorConfig {
  const minAllowed = minLengthForPlatform(cfg.platform);
  const maxAllowed = maxLengthForPlatform(cfg.platform);
  const safeMin = Math.max(minAllowed, Math.min(maxAllowed, Math.floor(cfg.minLength || minAllowed)));
  const safeMax = Math.max(safeMin, Math.min(maxAllowed, Math.floor(cfg.maxLength || safeMin)));

  const sanitizeAffix = (val: string) => {
    const clean = val.toLowerCase();
    return cfg.platform === 'telegram'
      ? clean.replace(/[^a-z0-9_]/g, '').slice(0, 20)
      : clean.replace(/[^a-z0-9_.]/g, '').slice(0, 20);
  };

  const sanitizePattern = (val: string) => {
    const clean = val.toLowerCase();
    return cfg.platform === 'telegram'
      ? clean.replace(/[^a-z0-9_*]/g, '').slice(0, 32)
      : clean.replace(/[^a-z0-9_.*]/g, '').slice(0, 30);
  };

  return {
    ...cfg,
    minLength: safeMin,
    maxLength: safeMax,
    includeDot: cfg.platform === 'telegram' ? false : cfg.includeDot,
    prefix: sanitizeAffix(cfg.prefix),
    suffix: sanitizeAffix(cfg.suffix),
    contains: sanitizeAffix(cfg.contains),
    excludeChars: cfg.excludeChars.toLowerCase().replace(/[^a-z0-9_.]/g, ''),
    customPattern: sanitizePattern(cfg.customPattern),
  };
}

export function buildCharsetFromConfig(cfg: GeneratorConfig): string {
  const norm = normalizeGeneratorConfig(cfg);
  const excluded = new Set(norm.excludeChars.split(''));
  let raw = '';
  if (norm.includeLowercase) raw += LETTERS;
  if (norm.includeDigits) raw += DIGITS;
  if (norm.includeUnderscore) raw += '_';
  if (norm.platform === 'instagram' && norm.includeDot) raw += '.';

  let out = '';
  for (let i = 0; i < raw.length; i++) {
    const ch = raw[i];
    if (!excluded.has(ch) && !out.includes(ch)) {
      out += ch;
    }
  }
  return out;
}

export function isWildcardSlot(ch: string, underscoreAsWildcard: boolean): boolean {
  return ch === '*' || (underscoreAsWildcard && ch === '_');
}

export function hasFourConsecutiveSameChars(value: string): boolean {
  let run = 1;
  for (let i = 1; i < value.length; i++) {
    if (value[i] === value[i - 1]) {
      run += 1;
      if (run >= 4) return true;
    } else {
      run = 1;
    }
  }
  return false;
}

export function validatePlatformHandle(
  raw: string,
  platform: TargetPlatform,
  opts?: { minLength?: number; maxLength?: number; allowFourRepeat?: boolean; excludeChars?: string }
): ValidationResult {
  const value = normalizeUsername(raw);
  if (!value) {
    return { valid: false, reason: 'Empty username' };
  }

  const minLen = opts?.minLength ?? minLengthForPlatform(platform);
  const maxLen = opts?.maxLength ?? maxLengthForPlatform(platform);
  if (value.length < minLen || value.length > maxLen) {
    return { valid: false, reason: `Length must be ${minLen}..${maxLen}` };
  }

  if (opts?.excludeChars) {
    for (let i = 0; i < opts.excludeChars.length; i++) {
      if (value.includes(opts.excludeChars[i])) {
        return { valid: false, reason: `Contains excluded char '${opts.excludeChars[i]}'` };
      }
    }
  }

  if (platform === 'telegram') {
    if (!/^[a-z][a-z0-9_]*$/.test(value)) {
      return { valid: false, reason: 'Telegram requires a-z start and only a-z, 0-9, _' };
    }
    if (value.endsWith('_') || value.includes('__')) {
      return { valid: false, reason: 'Telegram forbids trailing _ and __' };
    }
    if (!opts?.allowFourRepeat && hasFourConsecutiveSameChars(value)) {
      return { valid: false, reason: 'Too many consecutive identical chars' };
    }
    return { valid: true, reason: null };
  }

  // Instagram rules
  if (!/^[a-z0-9_.]+$/.test(value)) {
    return { valid: false, reason: 'Instagram allows only a-z, 0-9, _, .' };
  }
  if (value.startsWith('.') || value.endsWith('.') || value.includes('..')) {
    return { valid: false, reason: 'Instagram forbids leading/trailing/consecutive dots' };
  }
  if (/^\d+$/.test(value)) {
    return { valid: false, reason: 'Instagram forbids all-numeric usernames' };
  }
  if (!opts?.allowFourRepeat && hasFourConsecutiveSameChars(value)) {
    return { valid: false, reason: 'Too many consecutive identical chars' };
  }
  return { valid: true, reason: null };
}

export interface EffectiveMaskPlan {
  kind: 'pattern' | 'length';
  mask: string;
  length: number;
  wildcardPositions: number[];
  combinations: bigint;
}

export function buildPlansForConfig(cfg: GeneratorConfig): EffectiveMaskPlan[] {
  const norm = normalizeGeneratorConfig(cfg);
  const charset = buildCharsetFromConfig(norm);
  if (charset.length === 0) return [];
  const base = BigInt(charset.length);

  if (norm.customPattern.trim().length > 0) {
    const mask = norm.customPattern.trim();
    const minReq = minLengthForPlatform(norm.platform);
    if (mask.length < minReq) return [];
    const wildcardPositions: number[] = [];
    for (let i = 0; i < mask.length; i++) {
      if (isWildcardSlot(mask[i], norm.underscoreAsWildcard)) {
        wildcardPositions.push(i);
      }
    }
    const combinations =
      wildcardPositions.length === 0 ? 1n : base ** BigInt(wildcardPositions.length);
    return [
      {
        kind: 'pattern',
        mask,
        length: mask.length,
        wildcardPositions,
        combinations,
      },
    ];
  }

  const plans: EffectiveMaskPlan[] = [];
  for (let len = norm.minLength; len <= norm.maxLength; len++) {
    const fixedAffixLen = norm.prefix.length + norm.suffix.length;
    if (fixedAffixLen > len) continue;
    const midWildcards = len - fixedAffixLen;
    const mask = `${norm.prefix}${'*'.repeat(midWildcards)}${norm.suffix}`;
    const wildcardPositions: number[] = [];
    for (let i = 0; i < mask.length; i++) {
      if (mask[i] === '*') wildcardPositions.push(i);
    }
    const combinations =
      wildcardPositions.length === 0 ? 1n : base ** BigInt(wildcardPositions.length);
    plans.push({
      kind: 'length',
      mask,
      length: len,
      wildcardPositions,
      combinations,
    });
  }
  return plans;
}

export function computeExactSpace(cfg: GeneratorConfig): bigint {
  const norm = normalizeGeneratorConfig(cfg);
  if (norm.useImportedList) {
    return BigInt(parseImportedUsernameList(norm.importedList.join('\n')).length);
  }
  const plans = buildPlansForConfig(norm);
  let total = 0n;
  for (const plan of plans) {
    total += plan.combinations;
  }
  return total;
}

export function formatCompactBigInt(value: bigint): string {
  if (value < 1000n) return value.toString();
  const units: Array<{ divisor: bigint; suffix: string }> = [
    { divisor: 1_000_000_000_000n, suffix: 'T' },
    { divisor: 1_000_000_000n, suffix: 'B' },
    { divisor: 1_000_000n, suffix: 'M' },
    { divisor: 1_000n, suffix: 'K' },
  ];
  for (const u of units) {
    if (value >= u.divisor) {
      const scaled = Number((value * 10n) / u.divisor) / 10;
      return `${scaled.toFixed(scaled >= 100 ? 0 : 1)}${u.suffix}`;
    }
  }
  return value.toString();
}

export function parseImportedUsernameList(rawText: string): string[] {
  const seen = new Set<string>();
  const out: string[] = [];
  const tokens = rawText.split(/[\r\n,;\s]+/);
  for (const tok of tokens) {
    const clean = normalizeUsername(tok);
    if (!clean) continue;
    if (!seen.has(clean)) {
      seen.add(clean);
      out.push(clean);
    }
  }
  return out;
}

const GOLDEN_MIX_64 = 0x9e3779b97f4a7c15n;
const MASK_64 = 0xffffffffffffffffn;

function mix64Big(input: bigint): bigint {
  let z = (input + GOLDEN_MIX_64) & MASK_64;
  z = ((z ^ (z >> 30n)) * 0xbf58476d1ce4e5b9n) & MASK_64;
  z = ((z ^ (z >> 27n)) * 0x94d049bb133111ebn) & MASK_64;
  return (z ^ (z >> 31n)) & MASK_64;
}

export function feistelPermuteBigInt(index: bigint, total: bigint, seed: bigint): bigint {
  if (total <= 1n) return 0n;
  let bits = 2n;
  while ((1n << bits) < total) {
    bits += 2n;
  }
  const halfBits = bits / 2n;
  const halfMask = (1n << halfBits) - 1n;

  let current = index;
  do {
    let left = (current >> halfBits) & halfMask;
    let right = current & halfMask;
    for (let round = 0n; round < 4n; round += 1n) {
      const roundKey = seed ^ (round * GOLDEN_MIX_64);
      const f = mix64Big(right ^ roundKey) & halfMask;
      const nextLeft = right;
      const nextRight = left ^ f;
      left = nextLeft;
      right = nextRight;
    }
    current = (left << halfBits) | right;
  } while (current >= total);

  return current;
}

function decodeMaskAtIndex(
  index: bigint,
  mask: string,
  wildcardPositions: number[],
  charset: string
): string {
  if (wildcardPositions.length === 0) return mask;
  const base = BigInt(charset.length);
  const chars = mask.split('');
  let remainder = index;
  for (let i = wildcardPositions.length - 1; i >= 0; i--) {
    const slot = wildcardPositions[i];
    const digit = Number(remainder % base);
    chars[slot] = charset[digit];
    remainder /= base;
  }
  return chars.join('');
}

export interface GeneratedCandidateStep {
  username: string;
  length: number;
  patternTag: string;
  checkpointLength: number;
  checkpointCursor: bigint;
  importIndex: number;
}

export interface LazyGenerationResult {
  items: GeneratedCandidateStep[];
  exhausted: boolean;
  skippedInvalid: number;
  skippedDuplicates: number;
  nextCheckpoint: GeneratorCheckpointRecord;
}

export function generateCandidateBatch(
  cfg: GeneratorConfig,
  checkpoint: GeneratorCheckpointRecord,
  options: {
    batchSize: number;
    skipSet?: ReadonlySet<string>;
    sessionId: string;
  }
): LazyGenerationResult {
  const norm = normalizeGeneratorConfig(cfg);
  const skipSet = options.skipSet;
  const sessionSeen = new Set<string>();
  const items: GeneratedCandidateStep[] = [];
  let skippedInvalid = 0;
  let skippedDuplicates = 0;

  if (norm.useImportedList) {
    const list = parseImportedUsernameList(norm.importedList.join('\n'));
    let idx = Math.max(0, checkpoint.importIndex);
    while (idx < list.length && items.length < options.batchSize) {
      const candidate = list[idx];
      idx += 1;
      const check = validatePlatformHandle(candidate, norm.platform, {
        minLength: norm.minLength,
        maxLength: norm.maxLength,
        excludeChars: norm.excludeChars,
      });
      if (!check.valid || (norm.contains && !candidate.includes(norm.contains))) {
        skippedInvalid += 1;
        continue;
      }
      if (sessionSeen.has(candidate) || skipSet?.has(candidate)) {
        skippedDuplicates += 1;
        continue;
      }
      sessionSeen.add(candidate);
      items.push({
        username: candidate,
        length: candidate.length,
        patternTag: 'Import',
        checkpointLength: candidate.length,
        checkpointCursor: 0n,
        importIndex: idx,
      });
    }
    return {
      items,
      exhausted: idx >= list.length,
      skippedInvalid,
      skippedDuplicates,
      nextCheckpoint: {
        ...checkpoint,
        sessionId: options.sessionId,
        importIndex: idx,
        generatedCount: checkpoint.generatedCount + items.length,
        updatedAt: Date.now(),
      },
    };
  }

  const charset = buildCharsetFromConfig(norm);
  const plans = buildPlansForConfig(norm);
  if (charset.length === 0 || plans.length === 0) {
    return {
      items: [],
      exhausted: true,
      skippedInvalid: 0,
      skippedDuplicates: 0,
      nextCheckpoint: checkpoint,
    };
  }

  let planIdx = plans.findIndex((p) => p.length >= checkpoint.currentLength);
  if (planIdx === -1) planIdx = 0;

  let cursor = BigInt(checkpoint.cursorIndex || '0');
  const seed = BigInt(checkpoint.shuffleSeed || '1');
  let safetyEvaluations = 0;
  const maxSafetyEvaluations = Math.max(options.batchSize * 120, 5000);

  while (planIdx < plans.length && items.length < options.batchSize && safetyEvaluations < maxSafetyEvaluations) {
    const plan = plans[planIdx];
    if (cursor >= plan.combinations) {
      planIdx += 1;
      cursor = 0n;
      continue;
    }

    const fixedOnly = plan.mask
      .split('')
      .filter((ch) => !isWildcardSlot(ch, norm.underscoreAsWildcard))
      .join('');
    const allowFourRepeat = hasFourConsecutiveSameChars(fixedOnly);

    while (
      cursor < plan.combinations &&
      items.length < options.batchSize &&
      safetyEvaluations < maxSafetyEvaluations
    ) {
      safetyEvaluations += 1;
      const mapped =
        norm.orderMode === 'random'
          ? feistelPermuteBigInt(cursor, plan.combinations, seed ^ BigInt(plan.length))
          : cursor;
      cursor += 1n;

      const candidate = decodeMaskAtIndex(mapped, plan.mask, plan.wildcardPositions, charset);

      if (norm.contains && !candidate.includes(norm.contains)) {
        skippedInvalid += 1;
        continue;
      }

      const valid = validatePlatformHandle(candidate, norm.platform, {
        minLength: plan.kind === 'pattern' ? minLengthForPlatform(norm.platform) : plan.length,
        maxLength: maxLengthForPlatform(norm.platform),
        allowFourRepeat,
        excludeChars: norm.excludeChars,
      });

      if (!valid.valid) {
        skippedInvalid += 1;
        continue;
      }

      if (sessionSeen.has(candidate) || skipSet?.has(candidate)) {
        skippedDuplicates += 1;
        continue;
      }

      sessionSeen.add(candidate);
      const tagPrefix = norm.platform === 'telegram' ? 'TG · ' : 'IG · ';
      items.push({
        username: candidate,
        length: candidate.length,
        patternTag:
          plan.kind === 'pattern' ? `${tagPrefix}Pattern (${plan.mask})` : `${tagPrefix}${plan.length}-Char`,
        checkpointLength: plan.length,
        checkpointCursor: cursor,
        importIndex: 0,
      });
    }

    if (cursor >= plan.combinations) {
      planIdx += 1;
      cursor = 0n;
    }
  }

  const exhausted = planIdx >= plans.length;
  const savedLength = exhausted
    ? plans[plans.length - 1].length
    : plans[planIdx].length;

  return {
    items,
    exhausted,
    skippedInvalid,
    skippedDuplicates,
    nextCheckpoint: {
      key: norm.platform,
      platform: norm.platform,
      sessionId: options.sessionId,
      currentLength: savedLength,
      cursorIndex: cursor.toString(),
      shuffleSeed: seed.toString(),
      importIndex: 0,
      generatedCount: checkpoint.generatedCount + items.length,
      updatedAt: Date.now(),
    },
  };
}
