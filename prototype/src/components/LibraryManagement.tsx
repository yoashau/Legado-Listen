import { useRef, useState } from 'react';
import type { AgentTool } from '../data/agentIntent';
import type { BookItem } from '../data/mockData';
import { getBookSynthesisSummary } from '../data/chapterQueue';
import { downloadChapterAudio } from '../data/storage';
import { BookCover, ChevronRightIcon } from './Icons';

type OpenTool = (tool: AgentTool) => void;

function ConfirmAction({ children, label, onConfirm }: { children: string; label: string; onConfirm: () => void }) {
  const [confirm, setConfirm] = useState(false);
  return confirm ? (
    <div className="manage-entry">
      <p>{children}</p>
      <div className="manage-actions">
        <button type="button" className="btn-well lg-well btn-well--sm" onClick={() => setConfirm(false)}>返回</button>
        <button type="button" className="btn-primary btn-primary--sm" onClick={() => { setConfirm(false); onConfirm(); }}>{label}</button>
      </div>
    </div>
  ) : <button type="button" className="btn-well lg-well btn-well--sm" onClick={() => setConfirm(true)}>{label}</button>;
}

export function LibraryDataPanel({ onExport, onRestore, onClearAudio, onReset, onOpenTool, canUndo, onUndo }: {
  onExport: () => void;
  onRestore: (file: File) => Promise<void>;
  onClearAudio: () => Promise<void>;
  onReset: () => void;
  canUndo: boolean;
  onUndo: () => void;
  onOpenTool: OpenTool;
}) {
  const input = useRef<HTMLInputElement>(null);
  const [busy, setBusy] = useState(false);
  const [status, setStatus] = useState('');
  async function run(operation: () => Promise<void>, success: string) {
    setBusy(true);
    setStatus('');
    try {
      await operation();
      setStatus(success);
    } catch (failure) {
      setStatus(failure instanceof Error ? failure.message : '操作失败，请重试');
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="manage-card agent-glass lg-plaque">
      <h3>偏好与数据</h3>
      <div className="manage-actions">
        <button type="button" className="btn-well lg-well btn-well--sm" disabled={busy} onClick={onExport}>导出备份</button>
        <button type="button" className="btn-well lg-well btn-well--sm" disabled={busy} onClick={() => input.current?.click()}>导入备份</button>
        <input type="file" accept=".json,application/json" aria-label="选择书架备份" hidden ref={input} onChange={(event) => {
          const file = event.target.files?.[0];
          event.target.value = '';
          if (file) void run(() => onRestore(file), '已合并书籍和标记，并恢复阅读偏好。');
        }} />
        <button type="button" className="btn-well lg-well btn-well--sm" onClick={onReset}>恢复默认偏好</button>
        {canUndo && <button type="button" className="btn-well lg-well btn-well--sm" onClick={onUndo}>撤销上次 AI 设置</button>}
      </div>
      <p>备份包括正文、书源、书签、划线和阅读偏好。音频可在书籍详情里单独导出。</p>
      <div className="manage-actions">
        <button type="button" className="btn-well lg-well btn-well--sm" onClick={() => onOpenTool({ view: 'sources' })}>管理书源</button>
        {!busy && <ConfirmAction label="清理音频缓存" onConfirm={() => void run(onClearAudio, '已清理音频缓存。')}>
          会移除已生成的音频，书籍和角色声线会保留。
        </ConfirmAction>}
      </div>
      {status && <p role="status">{status}</p>}
    </section>
  );
}

export function BookDetailsPanel({ book, onRead, onOpenTool, onRemove, onError }: {
  book: BookItem;
  onRead: (bookId: string, chapterIndex?: number) => void;
  onOpenTool: OpenTool;
  onRemove: (bookId: string) => void;
  onError: (message: string) => void;
}) {
  const downloaded = book.chapters.filter((chapter) => chapter.audioKey);
  const hasPlayableText = book.chapters.some((chapter) => chapter.paragraphs?.length);
  const rows = book.chapters.filter((chapter) => chapter.paragraphs?.length || chapter.audioKey);
  const [expanded, setExpanded] = useState(false);
  return (
    <>
      <section className="manage-card agent-glass lg-plaque">
        <div className="manage-book-heading">
          <BookCover book={book} size="sm" />
          <div className="hairline-row__main">
            <h3>{book.title}</h3>
            {book.author && <span className="manage-meta">{book.author}</span>}
            <span className="manage-meta">{book.sourceLabel} · {book.totalChapters} 章 · 已读 {book.readPercent}%</span>
            {downloaded.length > 0 && <span className="manage-meta">{downloaded.length} 章本地音频</span>}
          </div>
        </div>
        <div className="manage-actions">
          <button type="button" className="btn-primary btn-primary--sm" onClick={() => onRead(book.id)}>继续阅读</button>
          <button type="button" className="btn-well lg-well btn-well--sm" disabled={!hasPlayableText} onClick={() => onOpenTool({ view: 'cast', bookId: book.id })}>配音</button>
        </div>
      </section>
      {rows.length > 0 && <section className="manage-card agent-glass lg-plaque">
        <h3>章节目录</h3>
        <div className="manage-list">
          {(expanded ? rows : rows.slice(0, 12)).map((chapter) => (
            <div className="hairline-row" key={chapter.index}>
              <button type="button" className="manage-chapter-link" onClick={() => onRead(book.id, chapter.index)}>{chapter.title} <ChevronRightIcon size={13} /></button>
              {chapter.audioKey && <button type="button" className="btn-well lg-well btn-well--sm" aria-label={`导出 ${chapter.title} 音频`}
                onClick={() => void downloadChapterAudio(chapter.audioKey!, `${book.title} - ${chapter.title}`).catch((failure) => onError(failure.message))}>WAV</button>}
            </div>
          ))}
        </div>
        {rows.length > 12 && <button type="button" className="btn-well lg-well btn-well--sm" onClick={() => setExpanded(!expanded)}>{expanded ? '收起目录' : `查看全部 ${rows.length} 章`}</button>}
      </section>}
      <section className="manage-card agent-glass lg-plaque">
        <ConfirmAction label="从书架移除" onConfirm={() => onRemove(book.id)}>移除这本书及其阅读记录？</ConfirmAction>
      </section>
    </>
  );
}

export function AudiobookTasksPanel({ books, progress, onOpenTool, onPause, onResume, onCancel }: {
  books: BookItem[];
  progress?: { bookId: string; chapterIndex: number; percent: number };
  onOpenTool: OpenTool;
  onPause: (id: string) => void;
  onResume: (id: string) => void;
  onCancel: (id: string) => void;
}) {
  const tasks = books.flatMap((book) => {
    const summary = getBookSynthesisSummary(book);
    return summary ? [{ book, summary }] : [];
  });
  if (!tasks.length) return (
    <section className="manage-card agent-glass lg-plaque">
      <h3>暂无配音任务</h3>
      <button type="button" className="btn-primary" onClick={() => onOpenTool({ view: 'cast-picker' })}>选择书籍配音</button>
    </section>
  );
  return tasks.map(({ book, summary }) => {
    const failed = book.chapters.find((chapter) => chapter.generationError);
    const active = progress?.bookId === book.id && summary.running ? progress : undefined;
    const state = summary.finished ? '已完成' : summary.paused ? '已暂停' : summary.running ? active ? '合成中' : '排队中' : failed ? '合成中断' : '待继续';
    const ratio = Math.min(100, (summary.completed + (active?.percent ?? 0) / 100) / summary.total * 100);
    return (
      <section className="manage-card agent-glass lg-plaque" key={book.id}>
        <div className="manage-row"><h3>{book.title}</h3><span className="manage-status">{state}</span></div>
        <p>{summary.completed}/{summary.total} 章已合成{active && ` · 第 ${active.chapterIndex} 章 ${active.percent}%`}</p>
        <div className="well-progress lg-well" role="progressbar" aria-label={`${book.title}合成进度`} aria-valuenow={Math.round(ratio)}>
          <div className="well-progress__fill" style={{ width: `${ratio}%` }} />
        </div>
        {failed && !summary.running && <p role="status">{failed.generationError}</p>}
        <div className="manage-actions">
          <button type="button" className="btn-well lg-well btn-well--sm" onClick={() => onOpenTool({ view: 'cast', bookId: book.id, focus: 'progress' })}>查看配音</button>
          {summary.running && <button type="button" className="btn-well lg-well btn-well--sm" aria-label={`暂停《${book.title}》`} onClick={() => onPause(book.id)}>暂停</button>}
          {!summary.finished && !summary.running && <button type="button" className="btn-primary btn-primary--sm" onClick={() => onResume(book.id)}>继续合成</button>}
          {!summary.finished && <ConfirmAction label="取消任务" onConfirm={() => onCancel(book.id)}>已完成的音频会保留。</ConfirmAction>}
        </div>
      </section>
    );
  });
}
