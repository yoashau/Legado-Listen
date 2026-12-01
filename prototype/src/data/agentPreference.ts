import type { AgentOperation } from './agentOperations';
import type { ColorMode } from './mockData';
import { DEFAULT_READER_SETTINGS, PAPER_THEMES, type ReaderSettings } from './readerContent';

export interface AgentPreferences {
  mode: ColorMode;
  reader: ReaderSettings;
  speed: number;
  timer: string;
}

export const DEFAULT_AGENT_PREFERENCES: AgentPreferences = {
  mode: 'light',
  reader: DEFAULT_READER_SETTINGS,
  speed: 1,
  timer: '关闭',
};

export interface VoiceChange {
  bookId: string;
  roleId: string;
  before: { voiceId: string; locked: boolean };
  after: { voiceId: string; locked: boolean };
}

export interface AgentUndo {
  before: AgentPreferences;
  after: AgentPreferences;
  voices: VoiceChange[];
}

export type PreferenceOperation = Extract<AgentOperation, { type: 'theme' | 'reader' | 'speed' | 'timer' }>;

export function applyPreferenceOperation(current: AgentPreferences, operation: PreferenceOperation): AgentPreferences {
  switch (operation.type) {
    case 'theme':
      return { ...current, mode: operation.mode };
    case 'speed':
      return { ...current, speed: operation.speed };
    case 'timer':
      return { ...current, timer: operation.timer };
    case 'reader':
      return {
        ...current,
        reader: {
          ...current.reader,
          ...operation.settings,
          fontSize: operation.settings.fontSize ?? Math.max(14, Math.min(26, current.reader.fontSize + (Math.round(operation.fontDelta ?? 0)))),
        },
      };
  }
}

export function describePreferenceChanges(before: AgentPreferences, after: AgentPreferences) {
  const messages: string[] = [];
  const reader = after.reader;
  const oldReader = before.reader;
  if (before.mode !== after.mode) messages.push(after.mode === 'dark' ? '深色模式' : '浅色模式');
  if (oldReader.fontSize !== reader.fontSize) messages.push(`字号 ${reader.fontSize}`);
  if (oldReader.lineHeight !== reader.lineHeight) messages.push(`行距 ${reader.lineHeight}`);
  if (oldReader.brightness !== reader.brightness) messages.push(`阅读亮度 ${reader.brightness}%`);
  if (oldReader.fontFamily !== reader.fontFamily) messages.push({ serif: '衬线字体', sans: '无衬线字体', kai: '楷体' }[reader.fontFamily]);
  if (oldReader.margin !== reader.margin) messages.push({ narrow: '窄边距', standard: '标准边距', wide: '宽边距' }[reader.margin]);
  if (oldReader.indent !== reader.indent) messages.push(reader.indent ? '开启首行缩进' : '关闭首行缩进');
  if (oldReader.autoScrollSpeed !== reader.autoScrollSpeed) messages.push(`自动滚动 ${reader.autoScrollSpeed} 倍速`);
  for (const key of ['lightPaper', 'darkPaper'] as const) {
    if (oldReader[key] !== reader[key]) {
      const paper = PAPER_THEMES.find((theme) => theme.id === reader[key]);
      if (paper) messages.push(paper.label + '纸张');
    }
  }
  if (before.speed !== after.speed) messages.push(`听书 ${after.speed} 倍速`);
  if (before.timer !== after.timer) messages.push(after.timer === '关闭' ? '关闭睡眠定时' : `定时 ${after.timer}`);
  return messages;
}

export function restoreAgentPreferences(current: AgentPreferences, undo: AgentUndo): AgentPreferences {
  const result = { ...current, reader: { ...current.reader } };
  function restore<Key extends keyof ReaderSettings>(key: Key) {
    if (undo.before.reader[key] !== undo.after.reader[key] && current.reader[key] === undo.after.reader[key]) {
      result.reader[key] = undo.before.reader[key];
    }
  }
  (Object.keys(current.reader) as (keyof ReaderSettings)[]).forEach(restore);
  for (const key of ['mode', 'speed', 'timer'] as const) {
    if (undo.before[key] !== undo.after[key] && current[key] === undo.after[key]) {
      Object.assign(result, { [key]: undo.before[key] });
    }
  }
  return result;
}
