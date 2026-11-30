import {
  VIEWPORTS,
  type ColorMode,
  type PrimaryTab,
  type ViewportId,
} from '../data/mockData';
import type { AgentSheetMode } from './AgentSheet';

interface WorkbenchPanelProps {
  collapsed: boolean;
  onToggleCollapsed: () => void;
  colorMode: ColorMode;
  onChangeColorMode: (mode: ColorMode) => void;
  viewport: ViewportId;
  onChangeViewport: (viewport: ViewportId) => void;
  activeTab: PrimaryTab;
  playerOpen: boolean;
  agentMode: AgentSheetMode;
  emptyMode: boolean;
  orbMenuOpen: boolean;
  readerOpen: boolean;
  onSelectMainTab: (tab: PrimaryTab) => void;
  onOpenReader: () => void;
  onOpenFullscreenPlayer: () => void;
  onToggleEmptyMode: () => void;
  onToggleAgentMode: (target: 'half' | 'full') => void;
  onToggleOrbMenu: () => void;
  onAndroidBack: () => void;
}

export function WorkbenchPanel({
  collapsed,
  onToggleCollapsed,
  colorMode,
  onChangeColorMode,
  viewport,
  onChangeViewport,
  activeTab,
  playerOpen,
  agentMode,
  emptyMode,
  orbMenuOpen,
  readerOpen,
  onSelectMainTab,
  onOpenReader,
  onOpenFullscreenPlayer,
  onToggleEmptyMode,
  onToggleAgentMode,
  onToggleOrbMenu,
  onAndroidBack,
}: WorkbenchPanelProps) {
  const inPlainStage = !playerOpen && agentMode === 'closed' && !orbMenuOpen && !readerOpen;
  const bookshelfActive = activeTab === 'bookshelf' && !emptyMode && inPlainStage;
  const discoverActive = activeTab === 'discover' && inPlainStage;
  const listenActive = activeTab === 'listen' && !emptyMode && inPlainStage;
  const playerActive = playerOpen && agentMode === 'closed' && !readerOpen;
  const emptyActive = emptyMode && !playerOpen && activeTab !== 'discover';

  return (
    <aside
      className={`workbench-panel ${collapsed ? 'is-collapsed' : ''}`}
      aria-label="设计评审控制台"
    >
      <div className="wb-header">
        <div className="wb-brand">
          <div className="wb-brand__badge">M1 · M2 原型评审台</div>
          <h1 className="wb-brand__title">AI 阅读与多角色听书</h1>
        </div>
        <button
          type="button"
          className="wb-collapse-toggle"
          aria-expanded={!collapsed}
          onClick={onToggleCollapsed}
        >
          {collapsed ? '展开控制台' : '收起'}
        </button>
      </div>

      <div className="wb-body">
        <div className="wb-group">
          <div className="wb-label">外观与视口</div>
          <div className="wb-seg" role="group" aria-label="色彩模式">
            <button
              type="button"
              aria-pressed={colorMode === 'light'}
              className={`wb-seg-btn ${colorMode === 'light' ? 'is-active' : ''}`}
              onClick={() => onChangeColorMode('light')}
            >
              浅色模式
            </button>
            <button
              type="button"
              aria-pressed={colorMode === 'dark'}
              className={`wb-seg-btn ${colorMode === 'dark' ? 'is-active' : ''}`}
              onClick={() => onChangeColorMode('dark')}
            >
              深色模式
            </button>
          </div>
          <div className="wb-seg wb-group--preview-size" role="group" aria-label="Android 视口">
            {VIEWPORTS.map((v) => (
              <button
                key={v.id}
                type="button"
                aria-pressed={viewport === v.id}
                className={`wb-seg-btn ${viewport === v.id ? 'is-active' : ''}`}
                onClick={() => onChangeViewport(v.id)}
              >
                {v.label}
              </button>
            ))}
          </div>
        </div>

        <div className="wb-group">
          <div className="wb-label">画面与弹层</div>
          <div className="wb-quick-section">
            <span className="wb-quick-sublabel">主画面</span>
            <div className="wb-quick-grid">
              <button
                type="button"
                aria-pressed={bookshelfActive}
                className={`wb-chip ${bookshelfActive ? 'is-active' : ''}`}
                onClick={() => onSelectMainTab('bookshelf')}
              >
                书架首页
              </button>
              <button
                type="button"
                aria-pressed={discoverActive}
                className={`wb-chip ${discoverActive ? 'is-active' : ''}`}
                onClick={() => onSelectMainTab('discover')}
              >
                发现直搜
              </button>
              <button
                type="button"
                aria-pressed={listenActive}
                className={`wb-chip ${listenActive ? 'is-active' : ''}`}
                onClick={() => onSelectMainTab('listen')}
              >
                听书列表
              </button>
              <button
                type="button"
                aria-pressed={playerActive}
                className={`wb-chip ${playerActive ? 'is-active' : ''}`}
                onClick={onOpenFullscreenPlayer}
              >
                全屏播放
              </button>
              <button
                type="button"
                aria-pressed={readerOpen && agentMode === 'closed'}
                className={`wb-chip ${readerOpen && agentMode === 'closed' ? 'is-active' : ''}`}
                onClick={onOpenReader}
              >
                阅读界面
              </button>
              <button
                type="button"
                aria-pressed={emptyActive}
                className={`wb-chip ${emptyActive && inPlainStage ? 'is-active' : ''}`}
                onClick={onToggleEmptyMode}
              >
                {emptyActive ? '退出空态' : '空书架'}
              </button>
            </div>
          </div>

          <div className="wb-quick-section">
            <span className="wb-quick-sublabel">弹层 / 气泡</span>
            <div className="wb-quick-grid">
              <button
                type="button"
                aria-pressed={agentMode === 'half'}
                className={`wb-chip ${agentMode === 'half' ? 'is-active' : ''}`}
                onClick={() => onToggleAgentMode('half')}
              >
                Agent 半屏
              </button>
              <button
                type="button"
                aria-pressed={agentMode === 'full'}
                className={`wb-chip ${agentMode === 'full' ? 'is-active' : ''}`}
                onClick={() => onToggleAgentMode('full')}
              >
                Agent 全屏
              </button>
              <button
                type="button"
                aria-pressed={orbMenuOpen}
                className={`wb-chip ${orbMenuOpen ? 'is-active' : ''}`}
                onClick={onToggleOrbMenu}
              >
                悬浮气泡
              </button>
            </div>
          </div>
        </div>

        <div className="wb-group wb-group--debug">
          <div className="wb-label">返回调试</div>
          <button
            type="button"
            className="wb-back-btn"
            onClick={onAndroidBack}
            title="按模态优先级栈逐级返回（同键盘 Escape）"
          >
            <span>模拟 Android 返回键</span>
            <kbd className="wb-kbd">Esc</kbd>
          </button>
          <p className="wb-note">
            晶球：轻点开 Agent，长按滑动选气泡。阅读页：轻点正文呼出菜单，划选或长按段落可划线、问 AI。
          </p>
        </div>
      </div>
    </aside>
  );
}
