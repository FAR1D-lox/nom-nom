# nom-nom frontend

Самостоятельный модуль React, TypeScript и Vite. Для текущей версии Vite нужен Node.js 20.19+ или 22.12+.

```powershell
cd frontend
npm ci
npm run dev
```

Откройте адрес из вывода Vite. Модуль ожидает, что backend уже запущен. Запросы к `/api/*` проксируются на шлюз `http://localhost:8094`. Другой адрес шлюза можно указать в локальном `.env.local` внутри frontend как `GATEWAY_URL=http://localhost:8094`.

Гостям доступен поиск. Главная показывает персональные рекомендации после входа.

Перед повторным `npm ci` остановите `npm run dev` или `npm run preview` через Ctrl+C. В Windows запущенный Vite может удерживать файлы esbuild и Rollup в `node_modules`, из-за чего установка завершается с ошибкой `EPERM`.

```powershell
npm run build
npm run preview
```

Для публикации обслуживайте файлы из `dist/`, направляйте `/api/*` на шлюз с удалением префикса `/api` и возвращайте `index.html` для клиентских маршрутов. JWT хранится в пределах вкладки через sessionStorage, выбранная тема сохраняется через localStorage.

