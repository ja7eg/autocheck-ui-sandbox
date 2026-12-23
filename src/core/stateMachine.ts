import type { EngineState } from './types';

export const ALLOWED_TRANSITIONS: Record<EngineState, ReadonlySet<EngineState>> = {
  IDLE: new Set([
    'INITIALIZING',
    'WAITING_FOR_PERMISSION',
    'WAITING_FOR_UI',
    'READY',
    'STOPPED',
    'ERROR',
  ]),
  INITIALIZING: new Set([
    'WAITING_FOR_PERMISSION',
    'WAITING_FOR_UI',
    'READY',
    'STOPPED',
    'ERROR',
  ]),
  WAITING_FOR_PERMISSION: new Set([
    'WAITING_FOR_UI',
    'READY',
    'IDLE',
    'STOPPED',
    'ERROR',
  ]),
  WAITING_FOR_UI: new Set([
    'UI_DETECTED',
    'WAITING_FOR_PERMISSION',
    'PAUSED',
    'STOPPED',
    'IDLE',
    'ERROR',
  ]),
  UI_DETECTED: new Set([
    'READY',
    'RUNNING',
    'WAITING_FOR_UI',
    'UI_LOST',
    'PAUSED',
    'STOPPED',
    'ERROR',
  ]),
  READY: new Set([
    'RUNNING',
    'WAITING_FOR_PERMISSION',
    'WAITING_FOR_UI',
    'UI_LOST',
    'PAUSED',
    'STOPPED',
    'ERROR',
  ]),
  RUNNING: new Set([
    'VERIFYING',
    'PAUSED',
    'UI_LOST',
    'NETWORK_ERROR',
    'RATE_LIMITED',
    'WAITING_FOR_PERMISSION',
    'COMPLETED',
    'STOPPED',
    'ERROR',
  ]),
  VERIFYING: new Set([
    'SAVING',
    'RUNNING',
    'PAUSED',
    'UI_LOST',
    'NETWORK_ERROR',
    'RATE_LIMITED',
    'WAITING_FOR_PERMISSION',
    'COMPLETED',
    'STOPPED',
    'ERROR',
  ]),
  SAVING: new Set([
    'RUNNING',
    'PAUSED',
    'UI_LOST',
    'COMPLETED',
    'STOPPED',
    'ERROR',
  ]),
  PAUSED: new Set([
    'RUNNING',
    'READY',
    'WAITING_FOR_UI',
    'WAITING_FOR_PERMISSION',
    'RECOVERING',
    'STOPPED',
    'IDLE',
    'ERROR',
  ]),
  UI_LOST: new Set([
    'UI_DETECTED',
    'WAITING_FOR_UI',
    'PAUSED',
    'RECOVERING',
    'STOPPED',
    'IDLE',
    'ERROR',
  ]),
  NETWORK_ERROR: new Set([
    'RECOVERING',
    'PAUSED',
    'RUNNING',
    'STOPPED',
    'ERROR',
  ]),
  RATE_LIMITED: new Set([
    'PAUSED',
    'RECOVERING',
    'STOPPED',
    'ERROR',
  ]),
  RECOVERING: new Set([
    'READY',
    'RUNNING',
    'WAITING_FOR_UI',
    'WAITING_FOR_PERMISSION',
    'PAUSED',
    'STOPPED',
    'ERROR',
  ]),
  COMPLETED: new Set([
    'IDLE',
    'INITIALIZING',
    'READY',
    'STOPPED',
  ]),
  STOPPED: new Set([
    'IDLE',
    'INITIALIZING',
    'READY',
  ]),
  ERROR: new Set([
    'IDLE',
    'RECOVERING',
    'STOPPED',
  ]),
};

export interface StateMachineContext {
  state: EngineState;
  activeSessionId: string | null;
  pausedByUser: boolean;
  stoppedByUser: boolean;
  lastTransitionReason: string;
  updatedAt: number;
}

export function createInitialStateContext(): StateMachineContext {
  return {
    state: 'IDLE',
    activeSessionId: null,
    pausedByUser: false,
    stoppedByUser: false,
    lastTransitionReason: 'Initialized',
    updatedAt: Date.now(),
  };
}

export function canTransition(from: EngineState, to: EngineState): boolean {
  if (from === to) return true;
  return ALLOWED_TRANSITIONS[from]?.has(to) ?? false;
}

export interface TransitionResult {
  ok: boolean;
  context: StateMachineContext;
  error?: string;
}

export function transitionEngineState(
  ctx: StateMachineContext,
  to: EngineState,
  opts?: {
    reason?: string;
    sessionId?: string | null;
    manualUserAction?: boolean;
    now?: number;
  }
): TransitionResult {
  const now = opts?.now ?? Date.now();
  const reason = opts?.reason ?? `${ctx.state} -> ${to}`;

  // Prevent starting a second parallel active session when one is already running
  if (
    to === 'INITIALIZING' &&
    ctx.activeSessionId &&
    (ctx.state === 'RUNNING' || ctx.state === 'VERIFYING' || ctx.state === 'SAVING')
  ) {
    return {
      ok: false,
      context: ctx,
      error: `Parallel session blocked: ${ctx.activeSessionId} is already active`,
    };
  }

  // Prevent automatic resume if user explicitly paused or stopped
  if (
    (to === 'RUNNING' || to === 'READY') &&
    !opts?.manualUserAction &&
    (ctx.pausedByUser || ctx.stoppedByUser) &&
    (ctx.state === 'PAUSED' || ctx.state === 'STOPPED' || ctx.state === 'UI_LOST')
  ) {
    return {
      ok: false,
      context: ctx,
      error: 'Auto-resume blocked: user manually paused or stopped',
    };
  }

  if (!canTransition(ctx.state, to)) {
    return {
      ok: false,
      context: ctx,
      error: `Illegal state transition: ${ctx.state} -> ${to}`,
    };
  }

  let nextPausedByUser = ctx.pausedByUser;
  let nextStoppedByUser = ctx.stoppedByUser;
  let nextSessionId = opts?.sessionId !== undefined ? opts.sessionId : ctx.activeSessionId;

  if (to === 'PAUSED' && opts?.manualUserAction) {
    nextPausedByUser = true;
  } else if (to === 'STOPPED') {
    nextStoppedByUser = Boolean(opts?.manualUserAction);
    nextPausedByUser = false;
    nextSessionId = null;
  } else if (to === 'IDLE' || to === 'COMPLETED') {
    nextPausedByUser = false;
    nextStoppedByUser = false;
    if (to === 'IDLE') nextSessionId = null;
  } else if (to === 'RUNNING' && opts?.manualUserAction) {
    nextPausedByUser = false;
    nextStoppedByUser = false;
  } else if (to === 'INITIALIZING') {
    nextPausedByUser = false;
    nextStoppedByUser = false;
  }

  return {
    ok: true,
    context: {
      state: to,
      activeSessionId: nextSessionId,
      pausedByUser: nextPausedByUser,
      stoppedByUser: nextStoppedByUser,
      lastTransitionReason: reason,
      updatedAt: now,
    },
  };
}

export type StateVisualTone = 'neutral' | 'amber' | 'green' | 'blue' | 'red' | 'orange';

export function getStateVisualTone(state: EngineState): StateVisualTone {
  switch (state) {
    case 'IDLE':
    case 'STOPPED':
    case 'COMPLETED':
      return 'neutral';
    case 'INITIALIZING':
    case 'WAITING_FOR_PERMISSION':
    case 'WAITING_FOR_UI':
    case 'UI_DETECTED':
    case 'READY':
    case 'UI_LOST':
    case 'RECOVERING':
      return 'amber';
    case 'RUNNING':
    case 'VERIFYING':
    case 'SAVING':
      return 'green';
    case 'PAUSED':
      return 'blue';
    case 'RATE_LIMITED':
      return 'orange';
    case 'NETWORK_ERROR':
    case 'ERROR':
      return 'red';
  }
}
