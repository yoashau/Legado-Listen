import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import './styles/tokens.css';
import './styles/base.css';
import './styles/bookshelf.css';
import './styles/navigation.css';
import './styles/agent.css';
import './styles/player.css';
import './styles/reader.css';
import './styles/management.css';
import App from './App';

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>
);
