import { app, BrowserWindow } from 'electron';

// Esqueleto da T006. Ciclo de vida completo, backend e preload entram na US9 (T057–T061).
function createWindow(): void {
  const window = new BrowserWindow({
    width: 1200,
    height: 800,
    title: 'Controle de Gastos',
    webPreferences: {
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
    },
  });
  void window.loadURL(process.env.GASTOS_FRONTEND_URL ?? 'http://127.0.0.1:5173');
}

app.whenReady().then(createWindow).catch((error: unknown) => {
  console.error(error);
  app.quit();
});

app.on('window-all-closed', () => {
  app.quit();
});
