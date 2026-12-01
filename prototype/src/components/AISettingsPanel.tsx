import { useEffect, useRef, useState, type FormEvent } from 'react';
import defaults from '../data/modelDefaults.json';
import { getAISettings, removeAIKey, resetAIModels, saveAIKey, saveAIModels, testAIService, type AIModels, type AISettings } from '../data/services';
import { useObjectUrl } from './useObjectUrl';

export function AISettingsPanel({ onStatus }: { onStatus: (settings: AISettings) => void }) {
  const [settings, setSettings] = useState<AISettings | null>(null);
  const [draft, setDraft] = useState('');
  const [models, setModels] = useState<AIModels>(defaults);
  const [modelNotice, setModelNotice] = useState('');
  const [modelError, setModelError] = useState('');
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
      setModels({ chatModel: value.chatModel ?? defaults.chatModel, speechModel: value.speechModel ?? defaults.speechModel });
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

  const updateModel = (field: keyof AIModels, value: string) => {
    setModels((current) => ({ ...current, [field]: value }));
    setModelNotice('');
    setModelError('');
    if (field === 'speechModel') {
      player.current?.pause();
      setSample(null);
      setPlaying(false);
    }
    setTests((current) => ({ ...current, [field === 'chatModel' ? 'chat' : 'speech']: '' }));
  };

  async function saveModels(reset = false) {
    setModelNotice('');
    setModelError('');
    setSaving(true);
    try {
      const value = reset ? await resetAIModels() : await saveAIModels(models);
      setSettings(value);
      setModels({ chatModel: value.chatModel, speechModel: value.speechModel });
      onStatus(value);
      if (reset) {
        setTests({ chat: '', speech: '' });
        player.current?.pause();
        setSample(null);
        setPlaying(false);
      }
      setModelNotice(reset ? '已恢复默认模型。' : '模型已保存。');
    } catch (failure) {
      setModelError(failure instanceof Error ? failure.message : '保存模型失败');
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
      const model = service === 'chat' ? models.chatModel : models.speechModel;
      const result = await testAIService(service, draft, model, controller.signal);
      if (controller.signal.aborted) return;
      setTests((current) => ({ ...current, [service]: result.model ? `连接成功 · ${result.model}` : '连接成功' }));
      if (result.audio) setSample(result.audio);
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
  const modelBusy = saving || testing || !settings;
  const dirtyModels = Boolean(settings && (models.chatModel.trim() !== settings.chatModel || models.speechModel.trim() !== settings.speechModel));
  const canTest = !saving && Boolean(configured || draft.trim());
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
        <div className="manage-row">
          <h3>模型 ID</h3>
          <a href="https://openrouter.ai/models" target="_blank" rel="noreferrer" className="btn-well lg-well btn-well--sm manage-link">查找模型 ↗</a>
        </div>
        <p>填入 OpenRouter 的完整 ID。Gemini 仅走 Google AI Studio。测试使用当前输入，保存后应用到阅读助手和配音。</p>
        <form className="manage-form" onSubmit={(event) => {
          event.preventDefault();
          if (!modelBusy) void saveModels();
        }}>
          <label htmlFor="openrouter-chat-model">对话模型 ID</label>
          <input id="openrouter-chat-model" className="manage-input lg-well" autoComplete="off" autoCapitalize="none"
            spellCheck={false} maxLength={150} value={models.chatModel} disabled={modelBusy}
            placeholder={defaults.chatModel} onChange={(event) => updateModel('chatModel', event.target.value)} />
          <div className="manage-actions">
            <button type="button" className="btn-well lg-well btn-well--sm"
              disabled={!canTest || !models.chatModel.trim() || tests.chat === '测试中…'} onClick={() => void test('chat')}>测试对话模型</button>
          </div>
          {tests.chat && <p role="status">对话 · {tests.chat}</p>}
          <label htmlFor="openrouter-speech-model">语音模型 ID</label>
          <input id="openrouter-speech-model" className="manage-input lg-well" autoComplete="off" autoCapitalize="none"
            spellCheck={false} maxLength={150} value={models.speechModel} disabled={modelBusy}
            placeholder={defaults.speechModel} onChange={(event) => updateModel('speechModel', event.target.value)} />
          <div className="manage-actions">
            <button type="button" className="btn-well lg-well btn-well--sm"
              disabled={!canTest || !models.speechModel.trim() || tests.speech === '测试中…'} onClick={() => void test('speech')}>测试语音模型</button>
          </div>
          {tests.speech && <p role="status">语音 · {tests.speech}</p>}
          {audioUrl && (
            <div className="manage-sample">
              <audio ref={player} src={audioUrl} preload="metadata" aria-label="模型试听音频"
                onPlay={() => setPlaying(true)} onPause={() => setPlaying(false)} onEnded={() => setPlaying(false)} />
              <button type="button" className={`btn-well lg-well btn-well--sm${playing ? ' lg-state' : ''}`}
                aria-pressed={playing} onClick={playSample}>{playing ? '暂停样音' : '播放样音'}</button>
            </div>
          )}
          <div className="manage-actions">
            <button type="submit" className="btn-primary" disabled={modelBusy || !dirtyModels || !models.chatModel.trim() || !models.speechModel.trim()}>保存模型</button>
            <button type="button" className="btn-well lg-well" disabled={modelBusy}
              onClick={() => void saveModels(true)}>恢复默认模型</button>
          </div>
        </form>
        {modelNotice && <p role="status">{modelNotice}</p>}
        {modelError && <p role="alert" className="manage-error">{modelError}</p>}
      </section>
      <section className="manage-card agent-glass lg-plaque">
        <h3>隐私</h3>
        <p>密钥保存在这台设备的本地服务中。使用 AI 问答、识别角色或确认配音时，对应的文字会发给 OpenRouter 和所用的模型。导入、阅读和播放已缓存音频可以离线使用。</p>
      </section>
    </>
  );
}
