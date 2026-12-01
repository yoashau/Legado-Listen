import { identifyCast } from '../data/audiobook';
import { useEffect, useLayoutEffect, useMemo, useRef, useState, type RefObject } from 'react';
import type { CastFocus } from '../data/agentIntent';
import { getBookCast, withVoice } from '../data/bookCasting';
import { getBookSynthesisSummary, getChapterScope } from '../data/chapterQueue';
import type { BookItem, CastCharacter, ChapterRange, VoiceAlternative } from '../data/mockData';
import { ChapterRangeSlider } from './ChapterRangeSlider';
import { BookCover, ChevronDownIcon, ChevronRightIcon, LockIcon, UnlockIcon, VolumeIcon, WaveBars } from './Icons';

export interface CastDraft {
  range: ChapterRange;
  expandedRole: string | null;
  proposedCast: CastCharacter[] | null;
}

interface BookCastWorkspaceProps {
  book: BookItem;
  focus?: CastFocus;
  charId?: string;
  chapterIndex?: number;
  draft?: CastDraft;
  onSaveDraft: (bookId: string, draft: CastDraft) => void;
  bodyRef: RefObject<HTMLDivElement | null>;
  bodyClassName: string;
  scrollTop?: number;
  onScroll: () => void;
  onPickBook: () => void;
  onConfigureAI?: () => void;
  auditioningId: string | null;
  onAudition: (voice: VoiceAlternative) => void;
  onSaveCast: (bookId: string, cast: CastCharacter[]) => void;
  onShowToast: (message: string) => void;
  onStopAudition: () => void;
  onToggleLock: (bookId: string, charId: string) => void;
  onSelectVoice: (bookId: string, charId: string, voiceId: string) => void;
  onResume: (bookId: string) => void;
  onStart: (bookId: string, range: ChapterRange, cast: CastCharacter[]) => void;
  onListen: (bookId: string) => void;
}

function scopeLabel({ start, end }: ChapterRange) {
  return start === end ? `第 ${start} 章` : `第 ${start}–${end} 章`;
}

function VoicePreview({ active, label, onClick }: { active: boolean; label: string; onClick: () => void }) {
  return (
    <button type="button" className={`circle-utility-btn lg-well${active ? ' is-active lg-state' : ''}`}
      aria-label={label} aria-pressed={active} onClick={onClick}>
      {active ? <WaveBars active compact /> : <VolumeIcon size={15} />}
    </button>
  );
}

export function BookCastWorkspace({
  book, focus, charId, chapterIndex, draft, onSaveDraft, bodyRef, bodyClassName, scrollTop, onScroll, onPickBook,
  onConfigureAI, auditioningId, onAudition, onStopAudition, onToggleLock, onSelectVoice, onResume, onStart, onListen, onSaveCast, onShowToast,
}: BookCastWorkspaceProps) {
  const total = book.totalChapters;
  const currentChapter = Math.max(1, Math.min(book.currentChapterIndex, total));
  const synthesisTask = useMemo(() => getBookSynthesisSummary(book), [book]);
  const watchingProgress = focus === 'progress' || focus === 'resume';
  const progressRange = synthesisTask?.range ?? null;
  const cachedRanges = useMemo(() => {
    if (total <= 1 || book.audioReadyChapters <= 0) return [];
    const all = getChapterScope(book, total, 1);
    const ranges: ChapterRange[] = [];
    let segStart: number | null = null;
    for (const ch of all) {
      if (ch.status === 'ready') {
        if (segStart === null) segStart = ch.index;
      } else if (segStart !== null) {
        ranges.push({ start: segStart, end: ch.index - 1 });
        segStart = null;
      }
    }
    if (segStart !== null) ranges.push({ start: segStart, end: total });
    return ranges;
  }, [book, total]);
  const [defaultRange] = useState<ChapterRange>(() => {
    if (chapterIndex) return { start: chapterIndex, end: chapterIndex };
    if (progressRange) return progressRange;
    if (book.audioReadyChapters > 0 && book.audioReadyChapters < total) {
      const all = getChapterScope(book, total, 1);
      const next = all.find((ch) => ch.index >= currentChapter && ch.status !== 'ready')
        ?? all.find((ch) => ch.status !== 'ready');
      if (next) return { start: next.index, end: next.index };
    }
    return { start: currentChapter, end: currentChapter };
  });
  const [range, setRange] = useState(() => (chapterIndex || (watchingProgress && scrollTop === undefined) ? undefined : draft?.range) ?? defaultRange);
  const [proposedCast, setProposedCast] = useState(draft?.proposedCast ?? null);
  const cast = book.cast.length ? book.cast : proposedCast ?? getBookCast(book);
  const latestCast = useRef(cast);
  latestCast.current = cast;
  const analysis = useRef<AbortController | null>(null);
  const [analyzing, setAnalyzing] = useState(false);
  useEffect(() => () => analysis.current?.abort(), []);

  const analyze = async () => {
    if (analysis.current) return;
    const controller = new AbortController();
    analysis.current = controller;
    setAnalyzing(true);
    try {
      const analyzed = await identifyCast(book, getChapterScope(book, range.end, range.start), cast, controller.signal);
      if (controller.signal.aborted) return;
      const latest = latestCast.current;
      const merged = analyzed.map((role) => {
        const original = cast.find((entry) => entry.id === role.id);
        const edited = latest.find((entry) => entry.id === role.id);
        return edited && edited !== original ? edited : role;
      });
      onSaveCast(book.id, merged);
      onShowToast(merged.length > 1 ? `已整理 ${merged.length - 1} 个角色` : '未识别到有明确台词的角色，可使用旁白');
    } catch (error) {
      if (!controller.signal.aborted) onShowToast(error instanceof Error ? error.message : '角色识别失败');
    } finally {
      if (!controller.signal.aborted) {
        analysis.current = null;
        setAnalyzing(false);
      }
    }
  };
  const requestedRole = charId ? cast.find((role) => role.id === charId) : undefined;
  const [expandedRole, setExpandedRole] = useState<string | null>(requestedRole?.id ?? draft?.expandedRole ?? null);
  const voicesRef = useRef<HTMLElement>(null);
  const progressRef = useRef<HTMLElement>(null);
  const requestedRoleRef = useRef<HTMLDivElement>(null);

  useLayoutEffect(() => {
    onSaveDraft(book.id, { range, expandedRole, proposedCast });
  }, [book.id, range, expandedRole, proposedCast, onSaveDraft]);

  useLayoutEffect(() => {
    const body = bodyRef.current;
    if (!body) return;
    const target = focus === 'voices' ? requestedRoleRef.current ?? voicesRef.current : watchingProgress ? progressRef.current : null;
    body.scrollTop = scrollTop ?? (target ? target.getBoundingClientRect().top - body.getBoundingClientRect().top - 14 : 0);
    onScroll();
  }, [bodyRef, focus, watchingProgress, scrollTop, onScroll]);

  const selected = getChapterScope(book, range.end, range.start);
  const cached = selected.filter((chapter) => chapter.status === 'ready').length;
  const unqueued = selected.filter(
    (chapter) => chapter.status !== 'ready' && chapter.status !== 'generating' && !chapter.generationScheduled
  ).length;
  const isResuming = Boolean(
    progressRange
      && !synthesisTask?.running
      && range.start === progressRange.start
      && range.end === progressRange.end
      && (unqueued > 0 || book.generationPaused)
  );
  const taskRange = progressRange ?? (watchingProgress ? { start: 1, end: total } : null);
  const task = taskRange ? getChapterScope(book, taskRange.end, taskRange.start) : [];
  const completed = task.filter((chapter) => chapter.status === 'ready').length;
  const running = !book.generationPaused && task.some((chapter) => chapter.generationScheduled && chapter.status !== 'ready');
  const progressStatus = running ? '合成中' : book.generationPaused ? '已暂停' : completed === task.length ? '已完成' : '待继续';
  const scopeMeta = unqueued === 0
    ? (cached === selected.length ? '已有声' : '队列中')
    : cached > 0
      ? `待配 ${unqueued} 章`
      : `${selected.length} 章`;
  const failed = task.find((chapter) => chapter.generationError);
  const action = isResuming ? `继续合成剩余 ${selected.length - cached} 章`
    : unqueued > 0 ? '开始生成并收听' : cached < selected.length ? '查看合成并等待收听' : '收听所选章节';
  const singleFooterAction = !(isResuming && cached > 0);

  const chooseVoice = (role: CastCharacter, voice: VoiceAlternative) => {
    if (voice.id === role.voiceId) return;
    if (book.cast.length) onSelectVoice(book.id, role.id, voice.id);
    else setProposedCast(cast.map((item) => item.id === role.id ? withVoice(item, voice) : item));
  };

  const toggleLock = (role: CastCharacter) => {
    if (book.cast.length) onToggleLock(book.id, role.id);
    else setProposedCast(cast.map((item) => item.id === role.id ? { ...item, locked: !item.locked } : item));
  };

  return (
    <div className="cast-workspace" aria-label="书籍配音">
      <div className="cast-book-bar">
        <BookCover book={book} size="mini" />
        <div className="cast-book-bar__title">
          <h3>{book.title}</h3>
          <span>{book.audioReadyChapters > 0 ? `${book.audioReadyChapters}/${total} 章有声` : `共 ${total} 章`}</span>
        </div>
        <button type="button" className="btn-well lg-well btn-well--sm" onClick={onPickBook}>
          换书 <ChevronRightIcon size={12} />
        </button>
      </div>

      <div ref={bodyRef} className={`${bodyClassName} cast-workspace__body`} onScroll={onScroll}>
        {taskRange && task.length > 0 && (
          <section ref={progressRef} className="cast-section agent-glass lg-plaque" aria-labelledby="cast-progress-title">
            <div className="cast-section__head">
              <h4 id="cast-progress-title">合成进度</h4>
              {progressStatus && <span className="cast-progress__status" data-running={running}>{progressStatus}</span>}
            </div>
            <div className="well-progress lg-well" role="progressbar" aria-label="已合成章节"
              aria-valuenow={completed} aria-valuemax={task.length}>
              {completed > 0 && <div className="well-progress__fill" style={{ width: `${100 * completed / task.length}%` }} />}
            </div>
            <p className="cast-section__note">
              {(taskRange.start !== 1 || taskRange.end !== total) && `${scopeLabel(taskRange)} · `}已合成 {completed}/{task.length} 章
            </p>
            {failed && <p className="cast-section__note" role="status">{failed.generationError}</p>}
          </section>
        )}

        {total > 1 && (
          <section className="cast-section agent-glass lg-plaque" aria-labelledby="cast-scope-title">
            <div className="cast-section__head">
              <h4 id="cast-scope-title">配音章节</h4>
              <span className="cast-progress__status num-tabular">{scopeMeta}</span>
            </div>
            <ChapterRangeSlider total={total} range={range} cachedRanges={cachedRanges} onChange={setRange} />
          </section>
        )}

        {onConfigureAI && (
          <button type="button" className="btn-well lg-well btn-full" onClick={onConfigureAI}>
            添加 OpenRouter API 密钥 <ChevronRightIcon size={13} />
          </button>
        )}

        <section ref={voicesRef} className="cast-section agent-glass lg-plaque" aria-labelledby="cast-roles-title">
          <div className="cast-section__head">
            <h4 id="cast-roles-title">角色声线</h4>
            <button type="button" className="btn-well lg-well btn-well--sm" disabled={analyzing} onClick={() => void analyze()}>
              {analyzing ? '识别中…' : '识别角色'}
            </button>
          </div>
          <div className="cast-roles">
            {cast.map((role) => {
              const expanded = expandedRole === role.id;
              const voiceId = `cast-voice-${role.id}`;
              return (
                <div className="cast-role" key={role.id} ref={requestedRole?.id === role.id ? requestedRoleRef : undefined}>
                  <div className="cast-role__row">
                    <button type="button" className="cast-role__choice" aria-label={`调整 ${role.name} 声线`}
                      aria-expanded={expanded} aria-controls={voiceId} onClick={() => {
                        onStopAudition();
                        setExpandedRole(expanded ? null : role.id);
                      }}>
                      <span><strong>{role.name}</strong><span>{role.voiceName}</span></span>
                      <ChevronDownIcon size={15} />
                    </button>
                    <button type="button" className={`circle-utility-btn lg-well${role.locked ? ' is-locked lg-state' : ''}`}
                      aria-label={role.locked ? `解锁 ${role.name}` : `锁定 ${role.name}`} aria-pressed={role.locked} onClick={() => toggleLock(role)}>
                      {role.locked ? <LockIcon size={14} /> : <UnlockIcon size={14} />}
                    </button>
                  </div>
                  <div id={voiceId} className="cast-voice-options" hidden={!expanded}>
                    {expanded && role.alternatives.map((voice) => {
                      const current = role.voiceId === voice.id;
                      return (
                        <div className="cast-voice-option" key={voice.id}>
                          <div className="hairline-row__main">
                            <strong>{voice.name}</strong>
                            <span className="hairline-row__desc">{voice.styleSummary}</span>
                          </div>
                          <VoicePreview active={auditioningId === voice.id} label={`试听 ${voice.name}`} onClick={() => onAudition(voice)} />
                          <button type="button" className={`pill-select-btn lg-well${current ? ' is-selected lg-state' : ''}`}
                            aria-label={`${current ? '当前' : '选用'} ${voice.name}`} aria-pressed={current} onClick={() => chooseVoice(role, voice)}>
                            {current ? '当前' : '选用'}
                          </button>
                        </div>
                      );
                    })}
                  </div>
                </div>
              );
            })}
          </div>
        </section>
      </div>

      <div className="cast-workspace__footer">
        {singleFooterAction ? (
          <button
            type="button"
            className="btn-primary btn-full cast-workspace__solo-btn"
            disabled={analyzing}
            onClick={() => isResuming ? onResume(book.id) : onStart(book.id, range, cast)}
          >
            {action}
          </button>
        ) : (
          <div className="cast-workspace__actions agent-glass lg-plaque">
            <button type="button" className="btn-primary btn-full" disabled={analyzing}
              onClick={() => isResuming ? onResume(book.id) : onStart(book.id, range, cast)}>{action}</button>
            {isResuming && cached > 0 && <button type="button" className="btn-well lg-well" onClick={() => onListen(book.id)}>收听</button>}
          </div>
        )}
      </div>
    </div>
  );
}
