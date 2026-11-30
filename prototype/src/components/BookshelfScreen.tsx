import React, { useState } from 'react';
import { getBookSynthesisSummary } from '../data/chapterQueue';
import type {
  BookItem,
  PrimaryTab,
} from '../data/mockData';
import {
  AgentSparkIcon,
  BookCover,
  BookOpenIcon,
  ChevronRightIcon,
  CloseIcon,
  HeadphonesIcon,
  ImportIcon,
  PlayIcon,
  SearchIcon,
  WaveBars,
} from './Icons';

interface BookshelfScreenProps {
  activeTab: PrimaryTab;
  miniCollapsed: boolean;
  books: BookItem[];
  activeBook: BookItem;
  playingBookId: string;
  isPlaying: boolean;
  emptyMode: boolean;
  dismissedRecoveryIds: readonly string[];
  onSelectBook: (bookId: string) => void;
  onContinueListening: (bookId?: string) => void;
  onContinueReading: (bookId: string) => void;
  onDismissRecovery: (bookId: string) => void;
  onOpenBookProgress: (bookId: string, running: boolean) => void;
  onOpenAgentWithIntent: (intent?: string) => void;
  onOpenAgentSearch: (query?: string) => void;
  onExitEmptyMode: () => void;
  onImportLocalBook: (file: File) => void;
}

interface DiscoverCatalogItem {
  id: string;
  bookId: string;
  title: string;
  author: string;
  summary: string;
  hasAudio: boolean;
}

const DISCOVER_CATALOG: DiscoverCatalogItem[] = [
  {
    id: 'cat-mysteries',
    bookId: 'mysteries',
    title: '诡秘之主',
    author: '爱潜水的乌贼',
    summary: '起点书源 · 30/213 章有声',
    hasAudio: true,
  },
  {
    id: 'cat-teyvat',
    bookId: 'teyvat',
    title: '提瓦特的黄昏手记',
    author: '清风拾穗',
    summary: '同人书源 · 14/68 章有声',
    hasAudio: true,
  },
  {
    id: 'cat-deep-space',
    bookId: 'deep-space',
    title: '深空余烬',
    author: '北辰渡',
    summary: '星海书源 · 120 章',
    hasAudio: false,
  },
  {
    id: 'cat-changan',
    bookId: 'changan',
    title: '长安十二时辰',
    author: '马伯庸',
    summary: '经典书源 · 28 章有声',
    hasAudio: true,
  },
  {
    id: 'cat-dune',
    bookId: 'dune',
    title: '沙丘：厄拉科斯',
    author: '弗兰克·赫伯特',
    summary: '译文书源 · 48 章',
    hasAudio: false,
  },
  {
    id: 'cat-jiangnan',
    bookId: 'jiangnan',
    title: '江南烟雨录',
    author: '沈秋白',
    summary: '古风书源 · 5/46 章有声',
    hasAudio: true,
  },
];

export const BookshelfScreen = React.memo<BookshelfScreenProps>(({
  activeTab,
  miniCollapsed,
  books,
  activeBook,
  playingBookId,
  isPlaying,
  emptyMode,
  dismissedRecoveryIds,
  onSelectBook,
  onContinueListening,
  onContinueReading,
  onDismissRecovery,
  onOpenBookProgress,
  onOpenAgentWithIntent,
  onOpenAgentSearch,
  onExitEmptyMode,
  onImportLocalBook,
}) => {
  const [isImportingSample, setIsImportingSample] = useState(false);
  const importTimerRef = React.useRef<number | null>(null);
  const localBookInputRef = React.useRef<HTMLInputElement>(null);

  React.useEffect(() => {
    if (!emptyMode) setIsImportingSample(false);
  }, [emptyMode]);

  React.useEffect(
    () => () => {
      if (importTimerRef.current !== null) window.clearTimeout(importTimerRef.current);
    },
    []
  );

  const handleImportSample = React.useCallback(() => {
    if (isImportingSample) return;
    setIsImportingSample(true);
    if (importTimerRef.current !== null) window.clearTimeout(importTimerRef.current);
    importTimerRef.current = window.setTimeout(() => {
      importTimerRef.current = null;
      onExitEmptyMode();
      setIsImportingSample(false);
    }, 150);
  }, [isImportingSample, onExitEmptyMode]);

  const isEmpty = emptyMode || books.length === 0;
  const showEmptyCanvas = isEmpty && activeTab !== 'discover';
  const scrollClassName = [
    'screen-scroll',
    miniCollapsed ? 'screen-scroll--mini-collapsed' : '',
    showEmptyCanvas ? 'screen-scroll--empty' : '',
  ]
    .filter(Boolean)
    .join(' ');
  const heroTask = !isEmpty ? getBookSynthesisSummary(activeBook) : null;
  const showHeroRecovery = Boolean(
    heroTask && !heroTask.finished && !dismissedRecoveryIds.includes(activeBook.id)
  );
  const heroProgressLabel = heroTask
    ? `${heroTask.running ? '合成中' : '已缓存'} ${heroTask.completed}/${heroTask.total} 章`
    : '';

  const renderEmptyStateCard = ({
    stateKey,
    icon,
    title,
  }: {
    stateKey: string;
    icon: React.ReactNode;
    title: string;
  }) => (
    <section key={stateKey} className="surface-card empty-state-card shelf-state-enter">
      <div className="empty-icon-orb" aria-hidden="true">
        {icon}
      </div>
      <h2 className="editorial-card__title">{title}</h2>
      <button
        type="button"
        className="btn-well lg-well btn-full"
        disabled={isImportingSample}
        onClick={handleImportSample}
      >
        <ImportIcon size={15} />
        <span>{isImportingSample ? '正在导入…' : '导入示例书架'}</span>
      </button>
    </section>
  );

  /* ==========================================================================
     TAB 2: DISCOVER — Click Search Box -> Opens Agent w/ `/search ` Attached!
     ========================================================================== */
  if (activeTab === 'discover') {
    return (
      <div className={scrollClassName}>
        <header className="screen-header">
          <h1 className="screen-title">发现</h1>
          <button type="button" className="header-pill lg-surface lg-live lg-lens lg-lens--dock" onClick={() => localBookInputRef.current?.click()}>
            <ImportIcon size={14} />
            <span>导入</span>
          </button>
          <input ref={localBookInputRef} type="file" accept=".txt,text/plain" aria-label="导入 TXT" hidden onChange={(event) => {
            const file = event.currentTarget.files?.[0];
            event.currentTarget.value = '';
            if (file) onImportLocalBook(file);
          }} />
        </header>

        <div className="shelf-state-enter">
          <button
            type="button"
            className="discover-search-trigger lg-surface lg-live lg-lens lg-lens--dock"
            onClick={() => onOpenAgentSearch('')}
          >
            <SearchIcon size={16} className="discover-search-trigger__icon" />
            <span className="discover-search-trigger__placeholder">搜书名或作者</span>
          </button>

          <section aria-label="书源列表" className="surface-card list-card">
            {DISCOVER_CATALOG.map((item) => {
              const matchedBook = books.find((b) => b.id === item.bookId);
              const hasAudio = matchedBook ? matchedBook.hasMultiVoice : item.hasAudio;
              return (
                <div key={item.id} className="list-row">
                  <button
                    type="button"
                    className="list-row__trigger"
                    onClick={() =>
                      matchedBook
                        ? onContinueReading(matchedBook.id)
                        : onOpenAgentSearch(item.title)
                    }
                  >
                    {matchedBook && <BookCover book={matchedBook} size="xs" />}
                    <div className="list-row__main">
                      <div className="list-row__title-line">
                        <strong>{item.title}</strong>
                        <span className="list-row__author">{item.author}</span>
                      </div>
                      <span className="list-row__desc">
                        {matchedBook && item.bookId === 'mysteries'
                          ? `起点书源 · ${matchedBook.audioReadyChapters}/${matchedBook.totalChapters} 章有声`
                          : matchedBook && matchedBook.hasMultiVoice && !item.hasAudio
                            ? `${item.summary.split(' · ')[0]} · 已开启多角色配音`
                            : item.summary}
                      </span>
                    </div>
                  </button>
                  <button
                    type="button"
                    className={
                      hasAudio
                        ? 'btn-primary btn-primary--sm discover-action-btn'
                        : 'btn-well lg-well btn-well--sm discover-action-btn'
                    }
                    onClick={() =>
                      hasAudio
                        ? onContinueListening(item.bookId)
                        : onOpenAgentWithIntent(`把《${item.title}》做成多人有声书`)
                    }
                  >
                    {hasAudio ? '收听' : '配音'}
                  </button>
                </div>
              );
            })}
          </section>
        </div>
      </div>
    );
  }

  /* ==========================================================================
     TAB 3: LISTEN — ZERO Duplicate Now-Playing Bar! Pure Audio Library & Queue
     ========================================================================== */
  if (activeTab === 'listen') {
    const voicedBooks = books.filter((b) => b.hasMultiVoice);
    const unvoicedBooks = books.filter((b) => !b.hasMultiVoice);

    const renderListenRow = (book: BookItem) => {
      const task = getBookSynthesisSummary(book);
      const showProgress = Boolean(task && !task.finished);
      const taskPercent = task ? Math.round((task.completed / task.total) * 100) : 0;
      const taskLabel = task ? `${task.running ? '合成中' : '已缓存'} ${task.completed}/${task.total} 章` : '';
      const isNowActive = book.id === playingBookId && book.hasMultiVoice;
      const buttonStateClass = isNowActive ? ' lg-state' : book.hasMultiVoice ? '' : ' listen-btn--latent';
      return (
        <div
          key={book.id}
          className={`listen-block ${isNowActive ? 'is-now-active' : ''} ${showProgress ? 'has-progress' : ''}`}
        >
          <div className="list-row">
            <button
              type="button"
              className="list-row__trigger"
              onClick={() => onContinueListening(book.id)}
            >
              <BookCover book={book} size="xs" />
              <div className="list-row__main">
                <div className="list-row__title-line">
                  <strong>{book.title}</strong>
                  {book.hasMultiVoice && (
                    <span className="list-row__author">{`${book.cast.length || 1} 角色`}</span>
                  )}
                </div>
                <span className="list-row__desc">
                  {book.hasMultiVoice
                    ? book.audioReadyChapters > 0
                      ? `${book.audioReadyChapters}/${book.totalChapters} 章有声`
                      : '首章合成中'
                    : `${book.totalChapters} 章 · ${book.sourceLabel}`}
                </span>
              </div>
            </button>
            <button
              type="button"
              className={`btn-well btn-well--sm listen-btn${buttonStateClass}`}
              onClick={() => onContinueListening(book.id)}
            >
              {isNowActive ? (
                <>
                  <WaveBars active={isPlaying} compact />
                  <span>{isPlaying ? '播放中' : '继续'}</span>
                </>
              ) : book.hasMultiVoice ? (
                <>
                  <PlayIcon size={12} />
                  <span>收听</span>
                </>
              ) : (
                <>
                  <AgentSparkIcon size={12} />
                  <span>配音</span>
                </>
              )}
            </button>
          </div>

          {showProgress && task && (
            <button
              type="button"
              className="listen-progress-row"
              onClick={() => onOpenBookProgress(book.id, task.running)}
              aria-label={`《${book.title}》${taskLabel}，${task.running ? '查看进度' : '续跑'}`}
            >
              <span className="listen-progress-label">{taskLabel}</span>
              <div className="well-progress lg-well" aria-hidden="true">
                <div
                  className="well-progress__fill"
                  style={{ width: `${taskPercent}%` }}
                />
              </div>
              <span>{task.running ? '查看' : '续跑'}</span>
            </button>
          )}
        </div>
      );
    };

    return (
      <div className={scrollClassName}>
        <header className="screen-header">
          <h1 className="screen-title">听书</h1>
          <button type="button" className="header-pill lg-surface lg-live lg-lens lg-lens--dock" onClick={() => onOpenAgentWithIntent('新建配音')}>
            <AgentSparkIcon size={14} />
            <span>配音</span>
          </button>
        </header>

        {isEmpty ? (
          renderEmptyStateCard({
            stateKey: 'listen-empty',
            icon: <HeadphonesIcon size={24} />,
            title: '还没有有声书',
          })
        ) : (
          <div className="listen-cards-stack shelf-state-enter">
            {voicedBooks.length > 0 && (
              <section aria-label="多角色有声书库" className="surface-card list-card listen-card">
                {voicedBooks.map(renderListenRow)}
              </section>
            )}

            {unvoicedBooks.length > 0 && (
              <section aria-label="待生成多角色配音" className="surface-card list-card listen-card">
                {unvoicedBooks.map(renderListenRow)}
              </section>
            )}
          </div>
        )}
      </div>
    );
  }

  /* ==========================================================================
     TAB 1: BOOKSHELF — Clean Hero Card (Zero Nested Grey Box) + 3-Col Rack
     ========================================================================== */
  return (
    <div className={scrollClassName}>
      <header className="screen-header">
        <h1 className="screen-title">书架</h1>
        <button type="button" className="header-pill lg-surface lg-live lg-lens lg-lens--dock" onClick={() => onOpenAgentSearch('')}>
          <SearchIcon size={14} />
          <span>找书</span>
        </button>
      </header>

      {isEmpty ? (
        renderEmptyStateCard({
          stateKey: 'empty',
          icon: <BookOpenIcon size={24} />,
          title: '书架是空的',
        })
      ) : (
        <div key="populated" className="shelf-state-enter">
          {/* Clean Hero Current Book Card — 22px card, 11px cover & 11px buttons, hairline recovery row */}
          <section className="surface-card hero-showcase" aria-label="当前阅读">
            <div className="hero-book-row">
              <button
                type="button"
                className="hero-cover-btn"
                onClick={() => onContinueReading(activeBook.id)}
                aria-label={`阅读《${activeBook.title}》正文`}
              >
                <BookCover book={activeBook} size="md" />
              </button>
              <div className="hero-book-info">
                <div className="hero-head-line">
                  <h2 className="hero-title">{activeBook.title}</h2>
                  <span className="hero-progress-pct">{activeBook.readPercent}%</span>
                </div>

                <p className="hero-subtitle">{activeBook.currentChapterTitle}</p>

                <div className="well-progress lg-well hero-bar">
                  <div
                    className="well-progress__fill"
                    style={{ width: `${activeBook.readPercent}%` }}
                  />
                </div>

                <div className={`hero-cta-row ${activeBook.hasMultiVoice ? '' : 'hero-cta-row--equal'}`}>
                  <button
                    type="button"
                    className="btn-primary"
                    onClick={() => onContinueListening(activeBook.id)}
                  >
                    {activeBook.hasMultiVoice ? <PlayIcon size={14} /> : <AgentSparkIcon size={14} />}
                    <span>{activeBook.hasMultiVoice ? '继续听书' : '配音'}</span>
                  </button>
                  <button
                    type="button"
                    className="btn-well lg-well"
                    onClick={() => onContinueReading(activeBook.id)}
                  >
                    <BookOpenIcon size={14} />
                    <span>阅读</span>
                  </button>
                </div>
              </div>
            </div>

            {/* Clean Hairline Divider Row — ZERO Nested Box-in-Box! */}
            {showHeroRecovery && heroTask && (
              <div className="hero-recovery-line">
                <button
                  type="button"
                  className="hero-recovery-line__main"
                  onClick={() => onOpenBookProgress(activeBook.id, heroTask.running)}
                >
                  <span className="hero-recovery-line__text">{heroProgressLabel}</span>
                  <span className="hero-recovery-line__cta">
                    <span>{heroTask.running ? '查看' : '续跑'}</span>
                    <ChevronRightIcon size={13} />
                  </span>
                </button>
                <button
                  type="button"
                  className="hero-recovery-line__close"
                  onClick={() => onDismissRecovery(activeBook.id)}
                  aria-label="关闭提示"
                >
                  <CloseIcon size={12} />
                </button>
              </div>
            )}
          </section>

          {/* 3-Column Cover Rack */}
          <section className="shelf-rack-section" aria-label={`全部藏书，${books.length} 本`}>
            <div className="book-rack-grid">
              {books.map((book) => {
                const isSelected = book.id === activeBook.id;
                const isActivePlaying = book.id === playingBookId && isPlaying;
                const metaLine = book.hasMultiVoice
                  ? book.audioReadyChapters > 0
                    ? `${book.audioReadyChapters} 章有声`
                    : '首章合成中'
                  : book.readPercent > 0
                    ? `已读 ${book.readPercent}%`
                    : '未读';

                return (
                  <article key={book.id} className={`rack-item ${isSelected ? 'is-selected' : ''}`}>
                    <button
                      type="button"
                      className="rack-item__select-btn"
                      onClick={() => {
                        if (!isSelected) {
                          onSelectBook(book.id);
                          return;
                        }
                        if (book.hasMultiVoice) {
                          onContinueListening(book.id);
                        } else {
                          onContinueReading(book.id);
                        }
                      }}
                      aria-pressed={isSelected}
                    >
                      <div className="rack-item__cover-stage">
                        <BookCover book={book} size="shelf" />
                      </div>
                      <span className="rack-item__title">{book.title}</span>
                      <span className="rack-item__meta">{metaLine}</span>
                    </button>
                    {book.hasMultiVoice && (
                      <div className="rack-item__badge-layer">
                        <button
                          type="button"
                          className="rack-item__audio-hit"
                          onClick={() => onContinueListening(book.id)}
                          aria-label={`播放 ${book.title}`}
                        >
                          <span
                            className={`rack-item__audio-badge lg-action lg-live${isActivePlaying ? ' is-playing' : ''}`}
                            aria-hidden="true"
                          >
                            {isActivePlaying ? <WaveBars active compact /> : <HeadphonesIcon size={12} filled />}
                          </span>
                        </button>
                      </div>
                    )}
                  </article>
                );
              })}
            </div>
          </section>
        </div>
      )}
    </div>
  );
});

BookshelfScreen.displayName = 'BookshelfScreen';
