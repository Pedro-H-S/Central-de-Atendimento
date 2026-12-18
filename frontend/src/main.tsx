import { StrictMode, lazy, Suspense } from 'react';
import { createRoot } from 'react-dom/client';
import { ConfigProvider, Spin, theme } from 'antd';
import ptBR from 'antd/locale/pt_BR';
import './styles/app.css';

const Demo = lazy(() => import('./pages/Demo'));
const Admin = lazy(() => import('./pages/Admin'));
const Widget = lazy(() => import('./pages/Widget'));
const rota = window.location.pathname.replace(/\/$/, '');
const Pagina = rota === '/widget' ? Widget : rota === '/admin' ? Admin : Demo;

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ConfigProvider locale={ptBR} theme={{
      algorithm: theme.darkAlgorithm,
      token: {
        colorPrimary: '#43d8e8', colorInfo: '#43d8e8', colorBgBase: '#101827', colorTextBase: '#eff4fb',
        colorBorder: '#29354a', borderRadius: 9, fontFamily: 'Inter, Segoe UI, sans-serif',
      },
    }}>
      <Suspense fallback={<div className="centralizado"><Spin /></div>}><Pagina /></Suspense>
    </ConfigProvider>
  </StrictMode>,
);
