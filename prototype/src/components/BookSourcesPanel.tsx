import { useRef, useState } from 'react';
import { loadSource, parseBookSource, type BookSource } from '../data/bookSources';

const example = '{"name":"我的书单","books":[{"title":"书名","author":"作者","url":"https://example.com/book.epub"}]}';

interface BookSourcesPanelProps {
  items: BookSource[];
  gutenberg: boolean;
  onChangeGutenberg: (enabled: boolean) => void;
  onChange: (items: BookSource[] | ((current: BookSource[]) => BookSource[])) => void;
}

export function BookSourcesPanel({ items, gutenberg, onChangeGutenberg, onChange }: BookSourcesPanelProps) {
  const [format, setFormat] = useState<'url' | 'paste'>('url');
  const [input, setInput] = useState('');
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');
  const fileRef = useRef<HTMLInputElement>(null);

  async function add(load: () => ReturnType<typeof parseBookSource> | Promise<ReturnType<typeof parseBookSource>>, replace?: string) {
    if (busy) return;
    setBusy(true);
    setNotice('');
    setError('');
    try {
      const { source, skipped } = await load();
      const existing = items.find((item) => item.id === replace || (item.url && item.url === source.url) ||
        (item.name === source.name && item.books.map(({ url }) => url).join('\n') === source.books.map(({ url }) => url).join('\n')));
      if (existing) {
        onChange((current) => current.map((item) => item.id === existing.id ? { ...source, id: item.id, enabled: item.enabled } : item));
      } else {
        onChange((current) => [...current, source]);
      }
      setInput('');
      setNotice(`${existing ? '已更新' : '已导入'}「${source.name}」 · ${source.books.length} 本${skipped ? ` · 跳过 ${skipped} 项` : ''}`);
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : '导入书源失败');
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <section className="manage-card agent-glass lg-plaque">
        <h3>已启用书源</h3>
        <div className="manage-list">
          <div className="hairline-row">
            <div className="hairline-row__main"><strong>古腾堡计划</strong><span className="manage-meta">内置公版书库</span></div>
            <button type="button" className={`btn-well lg-well btn-well--sm${gutenberg ? ' lg-state' : ''}`} aria-pressed={gutenberg}
              aria-label={gutenberg ? '停用古腾堡计划' : '启用古腾堡计划'} onClick={() => onChangeGutenberg(!gutenberg)}>
              {gutenberg ? '已启用' : '已停用'}
            </button>
          </div>
        </div>
        {items.map((item) => (
          <div className="manage-entry" key={item.id}>
            <div className="manage-row">
              <div><strong>{item.name}</strong><span className="manage-meta">{item.books.length} 本</span></div>
              <button type="button" className={`btn-well lg-well btn-well--sm${item.enabled ? ' lg-state' : ''}`} aria-pressed={item.enabled}
                aria-label={`${item.enabled ? '停用' : '启用'}${item.name}`}
                onClick={() => onChange((current) => current.map((source) => source.id === item.id ? { ...source, enabled: !source.enabled } : source))}>
                {item.enabled ? '已启用' : '已停用'}
              </button>
            </div>
            <div className="manage-actions">
              {item.url && <button type="button" className="btn-well lg-well btn-well--sm" disabled={busy}
                onClick={() => void add(() => loadSource(item.url!), item.id)}>刷新目录</button>}
              <button type="button" className="btn-well lg-well btn-well--sm" disabled={busy} aria-label={`移除${item.name}`}
                onClick={() => onChange((current) => current.filter((source) => source.id !== item.id))}>移除</button>
            </div>
          </div>
        ))}
      </section>
      <section className="manage-card agent-glass lg-plaque">
        <h3>导入书源</h3>
        <p>支持 OPDS 或含 TXT、EPUB 下载链接的 JSON 书单。</p>
        <div className="manage-actions">
          <button type="button" className={`btn-well lg-well btn-well--sm${format === 'url' ? ' lg-state' : ''}`} aria-pressed={format === 'url'} onClick={() => { setFormat('url'); setInput(''); }}>网址</button>
          <button type="button" className={`btn-well lg-well btn-well--sm${format === 'paste' ? ' lg-state' : ''}`} aria-pressed={format === 'paste'} onClick={() => { setFormat('paste'); setInput(''); }}>粘贴</button>
          <button type="button" className="btn-well lg-well btn-well--sm" disabled={busy} onClick={() => fileRef.current?.click()}>选择文件</button>
          <input type="file" hidden ref={fileRef} accept=".json,.opds,.xml" aria-label="选择书源文件" onChange={(event) => {
            const file = event.target.files?.[0];
            event.target.value = '';
            if (!file) return;
            void add(async () => {
              if (file.size > 2_000_000) throw new Error('书源文件超过 2 MB');
              return parseBookSource(await file.text(), file.name.replace(/\.[^.]+$/, ''));
            });
          }} />
        </div>
        <form className="manage-form" onSubmit={(event) => {
          event.preventDefault();
          void add(() => format === 'url' ? loadSource(input.trim()) : parseBookSource(input, '导入书源'));
        }}>
          {format === 'url' ? (
            <input type="url" className="manage-input lg-well" aria-label="书源网址" placeholder="https://…" value={input} onChange={(event) => setInput(event.target.value)} />
          ) : (
            <textarea className="manage-input lg-well" rows={4} aria-label="书源内容" placeholder={example} value={input} onChange={(event) => setInput(event.target.value)} />
          )}
          <button type="submit" className="btn-primary" disabled={busy || !input.trim()}>{busy ? '正在导入…' : '导入书源'}</button>
        </form>
        {notice && <p role="status">{notice}</p>}
        {error && <p role="alert">{error}</p>}
      </section>
    </>
  );
}
