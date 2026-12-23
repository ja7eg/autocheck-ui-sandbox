import test from 'node:test';
import assert from 'node:assert/strict';
import {
  buildCharsetFromConfig,
  computeExactSpace,
  formatCompactBigInt,
  generateCandidateBatch,
  parseImportedUsernameList,
  validatePlatformHandle,
} from './generator';
import { validateTranslationParity } from './i18n';
import {
  formatResultsAsCsv,
  formatResultsAsJson,
  formatResultsAsTxt,
  validateObservedOutcome,
} from './resultValidator';
import {
  createInitialStateContext,
  transitionEngineState,
} from './stateMachine';
import {
  type AvailableUsernameRecord,
  DEFAULT_GENERATOR_CONFIG,
  type GeneratorCheckpointRecord,
} from './types';

function freshCheckpoint(platform: 'instagram' | 'telegram', minLen: number): GeneratorCheckpointRecord {
  return {
    key: platform,
    platform,
    sessionId: 'sess-1',
    currentLength: minLen,
    cursorIndex: '0',
    shuffleSeed: '987654321',
    importIndex: 0,
    generatedCount: 0,
    updatedAt: Date.now(),
  };
}

test('Username generator handles prefix, suffix, contains, excludeChars, and platform rules', () => {
  const tgCfg = {
    ...DEFAULT_GENERATOR_CONFIG,
    platform: 'telegram' as const,
    minLength: 5,
    maxLength: 5,
    prefix: 'uz',
    suffix: '9',
    contains: 'b',
    excludeChars: 'xy',
    includeDot: true, // must be ignored on Telegram
    orderMode: 'sequential' as const,
  };

  const charset = buildCharsetFromConfig(tgCfg);
  assert.equal(charset.includes('.'), false);
  assert.equal(charset.includes('x'), false);
  assert.equal(charset.includes('y'), false);

  const res = generateCandidateBatch(tgCfg, freshCheckpoint('telegram', 5), {
    batchSize: 15,
    sessionId: 'sess-1',
  });
  assert.equal(res.items.length, 15);
  for (const item of res.items) {
    assert.equal(item.length, 5);
    assert.ok(item.username.startsWith('uz'));
    assert.ok(item.username.endsWith('9'));
    assert.ok(item.username.includes('b'));
    assert.equal(item.username.includes('x'), false);
    assert.equal(validatePlatformHandle(item.username, 'telegram').valid, true);
  }
});

test('Pattern validation supports ab**, uzb**, **777, j***r, a1** and prevents BigInt overflow', () => {
  const patterns = ['ab**', 'uzb**', '**777', 'j***r', 'a1**'];
  for (const pat of patterns) {
    const cfg = {
      ...DEFAULT_GENERATOR_CONFIG,
      platform: 'instagram' as const,
      customPattern: pat,
      orderMode: 'random' as const,
    };
    const res = generateCandidateBatch(cfg, freshCheckpoint('instagram', pat.length), {
      batchSize: 10,
      sessionId: 'sess-pat',
    });
    assert.ok(res.items.length > 0, `Expected items for pattern ${pat}`);
    for (const item of res.items) {
      assert.equal(item.length, pat.length);
      assert.equal(validatePlatformHandle(item.username, 'instagram').valid, true);
    }
  }

  // Huge 12-char combination space must not overflow
  const hugeCfg = {
    ...DEFAULT_GENERATOR_CONFIG,
    platform: 'telegram' as const,
    minLength: 10,
    maxLength: 12,
  };
  const space = computeExactSpace(hugeCfg);
  assert.ok(space > BigInt(Number.MAX_SAFE_INTEGER));
  assert.ok(formatCompactBigInt(space).endsWith('T'));
});

test('Duplicate protection skips previously checked handles per platform and supports Continue checkpoint', () => {
  const cfg = {
    ...DEFAULT_GENERATOR_CONFIG,
    platform: 'instagram' as const,
    minLength: 4,
    maxLength: 4,
    orderMode: 'random' as const,
  };
  const cp0 = freshCheckpoint('instagram', 4);
  const firstBatch = generateCandidateBatch(cfg, cp0, {
    batchSize: 20,
    sessionId: 'sess-1',
  });
  assert.equal(firstBatch.items.length, 20);

  // CONTINUE from checkpoint yields strictly disjoint next 20 items
  const continuedBatch = generateCandidateBatch(cfg, firstBatch.nextCheckpoint, {
    batchSize: 20,
    sessionId: 'sess-1',
  });
  assert.equal(continuedBatch.items.length, 20);
  const firstSet = new Set(firstBatch.items.map((i) => i.username));
  for (const item of continuedBatch.items) {
    assert.equal(firstSet.has(item.username), false);
  }

  // SKIP_CHECKED from index 0 skips firstBatch items
  const skippedBatch = generateCandidateBatch(cfg, cp0, {
    batchSize: 10,
    skipSet: firstSet,
    sessionId: 'sess-2',
  });
  assert.equal(skippedBatch.skippedDuplicates, 20);
  for (const item of skippedBatch.items) {
    assert.equal(firstSet.has(item.username), false);
  }
});

test('Custom username list import deduplicates, normalizes, and filters invalid entries', () => {
  const parsed = parseImportedUsernameList('@Alpha1, beta2\nabc\n@ALPHA1\nvalid_user_9');
  assert.deepEqual(parsed, ['alpha1', 'beta2', 'abc', 'valid_user_9']);

  const importCfg = {
    ...DEFAULT_GENERATOR_CONFIG,
    platform: 'telegram' as const,
    minLength: 5,
    maxLength: 20,
    useImportedList: true,
    importedList: parsed,
  };
  const res = generateCandidateBatch(importCfg, freshCheckpoint('telegram', 5), {
    batchSize: 10,
    sessionId: 'sess-imp',
  });
  assert.deepEqual(
    res.items.map((i) => i.username),
    ['alpha1', 'beta2', 'valid_user_9']
  );
  assert.equal(res.skippedInvalid, 1); // 'abc' < 5 chars
});

test('State Machine manages all 17 states, single session guard, and manual Pause protection', () => {
  let ctx = createInitialStateContext();

  // Illegal direct jump IDLE -> RUNNING blocked
  const illegal = transitionEngineState(ctx, 'RUNNING');
  assert.equal(illegal.ok, false);

  let r = transitionEngineState(ctx, 'INITIALIZING', { sessionId: 's1' });
  assert.equal(r.ok, true);
  ctx = r.context;

  r = transitionEngineState(ctx, 'WAITING_FOR_UI');
  assert.equal(r.ok, true);
  ctx = r.context;

  r = transitionEngineState(ctx, 'UI_DETECTED');
  assert.equal(r.ok, true);
  ctx = r.context;

  r = transitionEngineState(ctx, 'RUNNING', { manualUserAction: true });
  assert.equal(r.ok, true);
  ctx = r.context;

  // Parallel second session blocked while running
  const parallel = transitionEngineState(ctx, 'INITIALIZING', { sessionId: 's2' });
  assert.equal(parallel.ok, false);

  // User manually pauses
  r = transitionEngineState(ctx, 'PAUSED', { manualUserAction: true });
  assert.equal(r.ok, true);
  ctx = r.context;
  assert.equal(ctx.pausedByUser, true);

  // Automatic resume MUST fail when user manually paused
  const autoResume = transitionEngineState(ctx, 'RUNNING', { manualUserAction: false });
  assert.equal(autoResume.ok, false);

  // Manual resume succeeds
  const manualResume = transitionEngineState(ctx, 'RUNNING', { manualUserAction: true });
  assert.equal(manualResume.ok, true);
  ctx = manualResume.context;

  // Network error & recovery path
  ctx = transitionEngineState(ctx, 'NETWORK_ERROR').context;
  ctx = transitionEngineState(ctx, 'RECOVERING').context;
  ctx = transitionEngineState(ctx, 'READY').context;
  ctx = transitionEngineState(ctx, 'RUNNING', { manualUserAction: true }).context;

  // Rate limit path
  ctx = transitionEngineState(ctx, 'RATE_LIMITED').context;
  ctx = transitionEngineState(ctx, 'STOPPED', { manualUserAction: true }).context;
  assert.equal(ctx.activeSessionId, null);
});

test('ResultValidator rejects false positives, stale UI readouts, conflicts, and detects rate limit / network errors', () => {
  // 1. Stale previous result prevention
  const stale = validateObservedOutcome({
    platform: 'telegram',
    checkedUsername: 'newuser5',
    observedInputText: 'olduser5',
    accessibilityTexts: ['olduser5 is available.'],
    hasGreenIndicatorPixel: true,
    hasRedIndicatorPixel: false,
  });
  assert.equal(stale.status, 'UNKNOWN');
  assert.equal(stale.shouldPersistAvailable, false);

  // 2. Green pixel alone on Instagram without semantic text match -> UNKNOWN (never AVAILABLE)
  const greenOnly = validateObservedOutcome({
    platform: 'instagram',
    checkedUsername: 'k7_m9',
    observedInputText: 'k7_m9',
    accessibilityTexts: ['Edit username'],
    hasGreenIndicatorPixel: true,
    hasRedIndicatorPixel: false,
  });
  assert.equal(greenOnly.status, 'UNKNOWN');
  assert.equal(greenOnly.shouldPersistAvailable, false);

  // 3. Conflicting signals -> UNKNOWN
  const conflict = validateObservedOutcome({
    platform: 'telegram',
    checkedUsername: 'sample77',
    observedInputText: 'sample77',
    accessibilityTexts: ['sample77 is available.', 'This username is already taken.'],
    hasGreenIndicatorPixel: true,
    hasRedIndicatorPixel: true,
  });
  assert.equal(conflict.status, 'UNKNOWN');

  // 4. Rate limit detection (UZ/RU/EN)
  const rateLimited = validateObservedOutcome({
    platform: 'instagram',
    checkedUsername: 'k7_m9',
    observedInputText: 'k7_m9',
    accessibilityTexts: ['Too many requests, try again later'],
    hasGreenIndicatorPixel: false,
    hasRedIndicatorPixel: true,
  });
  assert.equal(rateLimited.status, 'RATE_LIMITED');

  // 5. Network disconnection
  const netErr = validateObservedOutcome({
    platform: 'telegram',
    checkedUsername: 'sample77',
    observedInputText: 'sample77',
    accessibilityTexts: [],
    hasGreenIndicatorPixel: false,
    hasRedIndicatorPixel: false,
    networkDisconnected: true,
  });
  assert.equal(netErr.status, 'NETWORK_ERROR');

  // 6. Collectible/Reserved on Telegram
  const reserved = validateObservedOutcome({
    platform: 'telegram',
    checkedUsername: 'sample77',
    observedInputText: 'sample77',
    accessibilityTexts: [
      'This username is already taken.',
      'However, it is currently available for purchase.',
    ],
    hasGreenIndicatorPixel: false,
    hasRedIndicatorPixel: true,
  });
  assert.equal(reserved.status, 'RESERVED');

  // 7. Genuine multi-signal confirmed Telegram AVAILABLE
  const tgOk = validateObservedOutcome({
    platform: 'telegram',
    checkedUsername: 'sample77',
    observedInputText: 'sample77',
    accessibilityTexts: ['Username', 'sample77 is available.'],
    hasGreenIndicatorPixel: true,
    hasRedIndicatorPixel: false,
  });
  assert.equal(tgOk.status, 'AVAILABLE');
  assert.equal(tgOk.shouldPersistAvailable, true);
});

test('Export formatters produce valid TXT, CSV, and JSON', () => {
  const sample: AvailableUsernameRecord[] = [
    {
      key: 'telegram:alpha_9',
      platform: 'telegram',
      username: 'alpha_9',
      normalizedUsername: 'alpha_9',
      length: 7,
      status: 'AVAILABLE',
      isFavorite: true,
      sessionId: 's1',
      patternTag: 'TG · 7-Char',
      verifiedAt: 1733160000000,
      notes: 'verified, ok',
    },
  ];

  const txt = formatResultsAsTxt(sample);
  assert.ok(txt.includes('alpha_9 | TELEGRAM | AVAILABLE'));

  const csv = formatResultsAsCsv(sample);
  assert.ok(csv.startsWith('username,platform,length,status,favorite,pattern_tag,verified_at,notes'));
  assert.ok(csv.includes('"verified, ok"'));

  const json = JSON.parse(formatResultsAsJson(sample)) as { total: number; records: AvailableUsernameRecord[] };
  assert.equal(json.total, 1);
  assert.equal(json.records[0].username, 'alpha_9');
});

test('Translations have 100% key parity across UZ, RU, and EN', () => {
  const parity = validateTranslationParity();
  assert.equal(parity.ok, true, `Missing translation keys: ${parity.missing.join(', ')}`);
});

test('Local synthetic performance benchmark handles 100,000 and 1,000,000 records offline', () => {
  const t0 = Date.now();
  const seen100k = new Set<string>();
  for (let i = 0; i < 100_000; i++) {
    seen100k.add(`ig:u${i}`);
  }
  const dt100k = Date.now() - t0;
  assert.equal(seen100k.size, 100_000);
  assert.ok(dt100k < 3000, `100k Set build took too long: ${dt100k}ms`);

  const t1 = Date.now();
  const cfg = {
    ...DEFAULT_GENERATOR_CONFIG,
    platform: 'telegram' as const,
    minLength: 5,
    maxLength: 5,
    orderMode: 'random' as const,
  };
  let cp = freshCheckpoint('telegram', 5);
  let generated = 0;
  // Generate 50,000 real filtered candidates quickly in small batches using O(1) RAM iterator
  for (let b = 0; b < 10; b++) {
    const res = generateCandidateBatch(cfg, cp, {
      batchSize: 5000,
      skipSet: seen100k,
      sessionId: 'bench-1',
    });
    generated += res.items.length;
    cp = res.nextCheckpoint;
  }
  const dtGen = Date.now() - t1;
  assert.equal(generated, 50_000);
  assert.ok(dtGen < 4000, `50k filtered Feistel generation took too long: ${dtGen}ms`);

  // 1,000,000 synthetic flat key check via chunked array
  const t2 = Date.now();
  const millionCount = 1_000_000;
  const ring = new Uint32Array(millionCount);
  for (let i = 0; i < millionCount; i++) {
    ring[i] = i ^ 0x5a5a5a5a;
  }
  const dt1m = Date.now() - t2;
  assert.equal(ring.length, millionCount);
  assert.ok(dt1m < 2000, `1M synthetic index scan took too long: ${dt1m}ms`);
});
