import { useLayoutEffect, useRef } from 'react';
import type { AgentReply, AgentTool } from '../data/agentIntent';
import type { BookItem, VoiceAlternative } from '../data/mockData';
import { AgentSparkIcon, ChevronRightIcon, VolumeIcon, WaveBars } from './Icons';
import { agentMotionEnabled } from './useAgentMotion';

export interface AgentTurn extends AgentReply {
  id: number;
  prompt: string;
}

interface AgentConversationProps {
  turns: AgentTurn[];
  book?: BookItem;
  contextSource: 'bookshelf' | 'player' | 'reader';
  auditioningId: string | null;
  onPrompt: (prompt: string) => void;
  onOpenTool: (tool: AgentTool) => void;
  onAudition: (voice: VoiceAlternative) => void;
}

export function AgentConversation({ turns, book, contextSource, auditioningId, onPrompt, onOpenTool, onAudition }: AgentConversationProps) {
  const latestTurnRef = useRef<HTMLDivElement>(null);
  const previousCount = useRef(turns.length);
  useLayoutEffect(() => {
    const latest = latestTurnRef.current;
    const appended = turns.length > previousCount.current;
    previousCount.current = turns.length;
    if (!appended || !latest || !agentMotionEnabled() || typeof latest.animate !== 'function') return;
    const animation = latest.animate([
      { transform: 'translateY(7px)', opacity: 0 },
      { transform: 'translateY(0)', opacity: 1 },
    ], { duration: 190, easing: 'cubic-bezier(.22, 1, .36, 1)' });
    return () => animation.cancel();
  }, [turns.length]);

  if (!turns.length) {
    const inPlayer = contextSource === 'player';
    const inReader = contextSource === 'reader';
    const contextPrompt = book?.hasMultiVoice ? '换个旁白声线' : book ? '给这本书配音' : null;
    return (
      <div className="agent-chat-welcome">
        <AgentSparkIcon size={27} className="agent-chat-welcome__icon" />
        <h2>{inReader ? '想聊这一章？' : inPlayer ? '想怎么听？' : '想读点什么？'}</h2>
        <div className="agent-chat-welcome__actions">
          {inReader && book ? (
            <>
              <button type="button" className="agent-chat-chip lg-well" onClick={() => onPrompt('总结本章剧情')}>
                总结本章
              </button>
              <button type="button" className="agent-chat-chip lg-well" onClick={() => onPrompt('梳理出场人物')}>
                出场人物
              </button>
              <button type="button" className="agent-chat-chip lg-well" onClick={() => onPrompt('字号大一点')}>
                放大字号
              </button>
            </>
          ) : (
            <>
              {contextPrompt && (
                <button type="button" className="agent-chat-chip lg-well" onClick={() => onPrompt(contextPrompt)}>
                  {contextPrompt}
                </button>
              )}
              <button type="button" className="agent-chat-chip lg-well" onClick={() => onOpenTool({ view: 'book-search', mode: 'direct', query: '' })}>
                找一本书
              </button>
            </>
          )}
        </div>
      </div>
    );
  }

  return (
    <div className="agent-chat-log" role="log" aria-label="对话">
      {turns.map(({ id, prompt, reply, action, voices }) => (
        <div className="agent-chat-turn" key={id} ref={id === turns.at(-1)?.id ? latestTurnRef : undefined}>
          <p className="agent-chat-prompt lg-state">{prompt}</p>
          <div className="agent-chat-reply">
            <AgentSparkIcon className="agent-chat-reply__icon" size={16} />
            <div className="agent-chat-reply__body lg-plaque agent-glass">
              <p>{reply}</p>
              {voices && voices.length > 0 && (
                <div className="agent-chat-voices">
                  {voices.map((voice) => {
                    const playing = auditioningId === voice.id;
                    return (
                      <button key={voice.id} type="button" className="agent-chat-voice" onClick={() => onAudition(voice)}
                        aria-label={`试听 ${voice.name}`} aria-pressed={playing}>
                        <span className={`agent-chat-voice__play ${playing ? 'lg-state' : 'lg-well'}`}>
                          {playing ? <WaveBars active compact /> : <VolumeIcon size={14} />}
                        </span>
                        <span>{voice.name}</span>
                      </button>
                    );
                  })}
                </div>
              )}
              {action && (
                <button type="button" className="agent-chat-reply__action" onClick={() => onOpenTool(action.tool)}>
                  {action.label}
                  <ChevronRightIcon size={13} />
                </button>
              )}
            </div>
          </div>
        </div>
      ))}
    </div>
  );
}
