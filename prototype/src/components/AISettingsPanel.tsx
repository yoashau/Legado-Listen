import { useEffect, useRef, useState, type FormEvent } from 'react';
import { getAISettings, removeAIKey, saveAIKey, testAIService, type AISettings } from '../data/services';
import { useObjectUrl } from './useObjectUrl';

export function AISettingsPanel({ onStatus }: { onStatus: (settings: AISettings) => void }) {
  const [settings, setSettings] = useState<AISettings | null>(null);
  const [draft, setDraft] = useState('');
  const [show, setShow] = useState(false);
  const [saving, setSaving] = useState(false);
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');
  const [tests, setTests] = useState({ chat: '', speech: '' });
  const [sample, setSample] = useState<Blob | null>(null);
  const audioUrl = useObjectUrl(sample);
  const player = useRef<HTMLAudioElement>(null);
  const [playing, setPlaying] = useState(false);

  function playSample() {
    const audio = player.current;
    if (!audio) return;
    if (!audio.paused) {
      audio.pause();
      return;
    }
    window.dispatchEvent(new Event('legado:audition'));
    void audio.play().catch(() => setError('试听播放失败，请再点一次播放'));
  }
  const controllers = useRef(new Map<string, AbortController>());

  useEffect(() => {
    const controller = new AbortController();
    void getAISettings(controller.signal).then((value) => {
      setSettings(value);
      onStatus(value);
    }).catch(() => {
      if (!controller.signal.aborted) setError('读取 AI 设置失败，请重新打开');
    });
    return () => controller.abort();
  }, [onStatus]);

  useEffect(() => () => {
    controllers.current.forEach((controller) => controller.abort());
    controllers.current.clear();
  }, []);

  async function save(event: FormEvent) {
    event.preventDefault();
    setError('');
    setNotice('');
    setSaving(true);
    try {
      const value = await saveAIKey(draft.trim());
      setSettings(value);
      onStatus(value);
      setDraft('');
      setShow(false);
      setNotice('已保存，阅读助手和配音会立即使用新密钥。');
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : '保存失败');
    } finally {
      setSaving(false);
    }
  }

  async function remove() {
    setSaving(true);
    setError('');
    setNotice('');
    try {
      const value = await removeAIKey();
      setSettings(value);
      onStatus(value);
      setTests({ chat: '', speech: '' });
      setSample(null);
      setNotice('已移除在应用中保存的密钥。');
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : '移除失败');
    } finally {
      setSaving(false);
    }
  }

  async function test(service: 'chat' | 'speech') {
    if (controllers.current.has(service)) return;
    const controller = new AbortController();
    controllers.current.set(service, controller);
    setTests((current) => ({ ...current, [service]: '测试中…' }));
    if (service === 'speech') { setSample(null); setPlaying(false); }
    try {
      const audio = await testAIService(service, draft, controller.signal);
      if (controller.signal.aborted) return;
      setTests((current) => ({ ...current, [service]: '连接成功' }));
      if (audio) setSample(audio);
    } catch (failure) {
      if (!controller.signal.aborted) setTests((current) => ({
        ...current, [service]: failure instanceof Error ? failure.message : '测试失败',
      }));
    } finally {
      if (controllers.current.get(service) === controller) controllers.current.delete(service);
    }
  }

  const configured = settings && settings.source !== 'none';
  const testing = Object.values(tests).includes('测试中…');
  return (
    <>
      <section className="manage-card agent-glass lg-plaque">
        <div className="manage-row">
          <h3>OpenRouter</h3>
          <span className="manage-status">{configured ? settings.source === 'saved' ? '已保存' : '由本地服务配置' : '未配置'}</span>
        </div>
        <p>在 OpenRouter 的 API Keys 页面创建密钥，粘贴到这里。OpenAI 和 Google AI Studio 的 BYOK 仍在 OpenRouter 账户中配置。</p>
        <a href="https://openrouter.ai/settings/keys" target="_blank" rel="noreferrer" className="btn-well lg-well btn-well--sm manage-link">打开 OpenRouter API Keys ↗</a>
        <form className="manage-form" onSubmit={(event) => void save(event)}>
          <label htmlFor="openrouter-key">OpenRouter API 密钥</label>
          <div className="manage-row">
            <input id="openrouter-key" type={show ? 'text' : 'password'} autoComplete="off" autoCapitalize="none"
              spellCheck={false} className="manage-input lg-well" value={draft} placeholder={configured ? '粘贴新密钥以更换' : 'sk-or-v1-…'}
              onChange={(event) => {
                setDraft(event.target.value);
                setTests({ chat: '', speech: '' });
                setSample(null);
                setError('');
                setNotice('');
              }} disabled={saving || testing} />
            <button type="button" className="btn-well lg-well btn-well--sm" aria-controls="openrouter-key" onClick={() => setShow(!show)}>{show ? '隐藏' : '显示'}</button>
          </div>
          <div className="manage-actions">
            <button type="submit" className="btn-primary" disabled={!draft.trim() || saving || testing}>保存密钥</button>
            {settings?.source === 'saved' && <button type="button" className="btn-well lg-well" disabled={saving || testing} onClick={() => void remove()}>移除密钥</button>}
          </div>
        </form>
        {notice && <p role="status">{notice}</p>}
        {error && <p role="alert" className="manage-error">{error}</p>}
      </section>

      <section className="manage-card agent-glass lg-plaque">
        <h3>连接测试</h3>
        <div className="hairline-list">
          <div className="hairline-row">
            <div className="hairline-row__main"><strong>OpenAI 对话</strong><span className="hairline-row__desc">GPT-4.1 mini</span></div>
            <button type="button" className="btn-well lg-well btn-well--sm" disabled={(!configured && !draft.trim()) || saving || tests.chat === '测试中…'} onClick={() => void test('chat')}>测试 OpenAI</button>
          </div>
          {tests.chat && <p role="status">OpenAI · {tests.chat}</p>}
          <div className="hairline-row">
            <div className="hairline-row__main"><strong>Gemini 语音</strong><span className="hairline-row__desc">Google AI Studio · Gemini 3.8 Flash TTS</span></div>
            <button type="button" className="btn-well lg-well btn-well--sm" disabled={(!configured && !draft.trim()) || saving || tests.speech === '测试中…'} onClick={() => void test('speech')}>测试 Gemini</button>
          </div>
          {tests.speech && <p role="status">Gemini · {tests.speech}</p>}
          {audioUrl && (
            <div className="manage-sample">
              <audio ref={player} src={audioUrl} preload="metadata" aria-label="Gemini 试听音频"
                onPlay={() => setPlaying(true)} onPause={() => setPlaying(false)} onEnded={() => setPlaying(false)} />
              <button type="button" className={`btn-well lg-well btn-well--sm${playing ? ' lg-state' : ''}`}
                aria-pressed={playing} onClick={playSample}>{playing ? '暂停样音' : '播放样音'}</button>
            </div>
          )}
        </div>
      </section>
      <section className="manage-card agent-glass lg-plaque">
        <h3>隐私</h3>
        <p>密钥保存在这台设备的本地服务中。使用 AI 问答、识别角色或确认配音时，对应的文字会发给 OpenRouter 和所用的模型。导入、阅读和播放已缓存音频可以离线使用。</p>
      </section>
    </>
  );
}
