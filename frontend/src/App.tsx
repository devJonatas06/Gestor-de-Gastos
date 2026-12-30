import { HashRouter, Navigate, Route, Routes } from 'react-router-dom';
import { Layout } from './components/Layout';
import { MonthProvider } from './components/MonthContext';
import { EntriesPage } from './pages/EntriesPage';

/** Título provisório; cada história troca o seu pela página de src/pages/. */
function Blank({ title }: { title: string }) {
  return <h1>{title}</h1>;
}

export function App() {
  return (
    <MonthProvider>
      <HashRouter>
        <Routes>
          <Route element={<Layout />}>
            <Route path="/" element={<Blank title="Resumo" />} />
            <Route path="/lancamentos" element={<EntriesPage />} />
            <Route path="/orcamento" element={<Blank title="Orçamento" />} />
            <Route path="/categorias" element={<Blank title="Categorias" />} />
            <Route path="/recorrencias" element={<Blank title="Recorrências" />} />
          </Route>
          <Route path="/primeiro-uso" element={<Blank title="Controle de Gastos" />} />
          <Route path="/erro" element={<Blank title="Não foi possível abrir seus dados" />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </HashRouter>
    </MonthProvider>
  );
}
