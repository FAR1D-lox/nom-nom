import { useEffect, useState, type ReactNode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter, Link, NavLink, Navigate, Route, Routes, useLocation, useNavigate, useParams } from 'react-router-dom';
import { api, ApiError, hasToken, setToken, type Profile, type Role } from './api';
import { Catalog, IngredientPage } from './catalog';
import { RecipeEditor, RecipeMedia, RecipePage } from './recipes';
import { Collection, Login, Notifications, ProfilePage, Recovery, Settings } from './account';
import { AddModerator, IngredientEditor, ModerationDetail, ModerationQueue, Proposal } from './moderation';
import { Page, Session, useSession } from './shared';
import './style.css';

type Theme = 'light'|'dark';
function initialTheme(): Theme {
  const saved = localStorage.getItem('nom-nom-theme');
  return saved === 'light' || saved === 'dark' ? saved : matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
}

function Gate({children,role}: {children:ReactNode;role?:'write'|'staff'|'admin'}) {
  const session = useSession();
  if (session.pending) return <p role="status">Загрузка профиля…</p>;
  if (!session.user) return <Navigate to="/login" replace/>;
  if ((role === 'write' && !session.canWrite) || (role === 'staff' && !session.staff) || (role === 'admin' && !session.admin)) {
    return <Page title="Доступ ограничен"><Link to="/">К рецептам</Link></Page>;
  }
  return <>{children}</>;
}

function AuthorFavorites() {
  const {id} = useParams();
  return <Collection authorId={Number(id)}/>;
}

function HeaderSearch() {
  const {search} = useLocation();
  const navigate = useNavigate();
  const params = new URLSearchParams(search);
  const query = !params.has('mode') || params.get('mode') === 'recipes' ? params.get('q') || '' : '';
  return <form key={query} className="header-search" role="search" onSubmit={event => {
    event.preventDefault();
    const value = String(new FormData(event.currentTarget).get('title')).trim();
    navigate(value ? '/?q=' + encodeURIComponent(value) : '/');
  }}>
    <input name="title" type="search" aria-label="Поиск рецептов" placeholder="Поиск рецептов" defaultValue={query}/>
    <button aria-label="Найти рецепт"><span className="search-icon" aria-hidden="true"/></button>
  </form>;
}

function Navigation({mobileOpen, desktopCollapsed, close}: {mobileOpen:boolean; desktopCollapsed:boolean; close:()=>void}) {
  const {user,staff,admin,canWrite} = useSession();
  return <aside id="navigation" className={'sidebar' + (mobileOpen ? ' sidebar-open' : '') + (desktopCollapsed ? ' sidebar-collapsed' : '')}>
    <nav aria-label="Основное меню" onClick={close}>
      <NavLink to="/" end><span aria-hidden="true">⌂</span>Рецепты</NavLink>
      {user && <>
        <NavLink to="/favorites"><span aria-hidden="true">♡</span>Избранное</NavLink>
        <NavLink to="/history"><span aria-hidden="true">◷</span>История</NavLink>
      </>}
      {canWrite && <>
        <NavLink to="/recipe/new"><span aria-hidden="true">＋</span>Добавить рецепт</NavLink>
        <NavLink to="/propose"><span aria-hidden="true">↗</span>Предложить ингредиент</NavLink>
      </>}
      {staff && <div className="staff-nav">
        <NavLink className="staff-create" to="/moderation/ingredient" end><span aria-hidden="true">＋</span>Создать ингредиент</NavLink>
        <NavLink to="/moderation/complaints"><span aria-hidden="true">⚑</span>Жалобы</NavLink>
        <NavLink to="/moderation/proposals"><span aria-hidden="true">☷</span>Предложения ингредиентов</NavLink>
        {admin && <NavLink to="/moderation/moderator"><span aria-hidden="true">＋</span>Создать модератора</NavLink>}
      </div>}
    </nav>
  </aside>;
}

function App() {
  const [theme,setTheme] = useState(initialTheme);
  const [user,setUser] = useState<Profile | null>(null);
  const [pending,setPending] = useState(hasToken);
  const [revision,bump] = useState(0);
  const [sessionError,setSessionError] = useState('');
  const [mobileOpen,setMobileOpen] = useState(false);
  const [desktopCollapsed,setDesktopCollapsed] = useState(false);
  const location = useLocation();

  function refresh() { bump(value => value + 1); }
  function signIn(value:string|null) {
    setToken(value); setUser(null); setPending(Boolean(value)); setSessionError(''); refresh();
  }
  useEffect(() => {
    const expire = () => { setToken(null); setUser(null); setPending(false); refresh(); };
    window.addEventListener('nom-nom-expired',expire);
    return () => window.removeEventListener('nom-nom-expired',expire);
  }, []);
  useEffect(() => {
    if (!hasToken()) return;
    const controller = new AbortController();
    const get = <T,>(path:string) => api<T>(path,'GET',undefined,controller.signal);
    const profile = get<Profile>('/users/profile/show/me').catch(async error => {
      if (!(error instanceof ApiError) || error.status !== 404) throw error;
      const identity = await get<Pick<Profile,'id'|'username'|'mail'>>('/auth/me');
      return identity;
    });
    Promise.all([profile, get<Role>('/auth/session/role')]).then(([profile, role]) => {
      if (!controller.signal.aborted) { setUser({...profile,role}); setSessionError(''); }
    }).catch(error => {
      if (!controller.signal.aborted && hasToken()) setSessionError(error.message);
    }).finally(() => { if (!controller.signal.aborted) setPending(false); });
    return () => controller.abort();
  }, [revision]);
  useEffect(() => { document.documentElement.dataset.theme = theme; }, [theme]);
  useEffect(() => { window.scrollTo(0,0); }, [location.pathname]);

  return <Session.Provider value={{user,pending,signIn,refresh}}>
    <a className="skip" href="#content">Перейти к содержимому</a>
    <header className="top"><div className="top-inner">
      <div className="brand-group">
        <button className="icon-button menu-button" aria-label="Переключить основное меню" aria-controls="navigation" onClick={() => {
          if (matchMedia('(max-width: 700px)').matches) setMobileOpen(value => !value);
          else setDesktopCollapsed(value => !value);
        }}><span aria-hidden="true">☰</span></button>
        <Link to="/" className="wordmark" onClick={() => setMobileOpen(false)}>nom-nom</Link>
      </div>
      <HeaderSearch/>
      <div className="top-actions">
        {user && <NavLink className="icon-button notifications-button" to="/notifications" aria-label="Уведомления" title="Уведомления"><span className="bell-icon" aria-hidden="true"/></NavLink>}
        <button className="icon-button theme" aria-label={theme === 'dark' ? 'Включить светлую тему' : 'Включить тёмную тему'} onClick={() => {
          const value = theme === 'dark' ? 'light' : 'dark'; localStorage.setItem('nom-nom-theme',value); setTheme(value);
        }}>{theme === 'dark' ? '☀' : '☾'}</button>
        {user ? <><Link className="button" to="/profile">Профиль</Link><button onClick={() => signIn(null)}>Выйти</button></> : <Link className="button primary" to="/login">Войти</Link>}
      </div>
    </div></header>
    <div className="app-layout">
    <Navigation mobileOpen={mobileOpen} desktopCollapsed={desktopCollapsed} close={() => setMobileOpen(false)}/>
    <main id="content">
      {sessionError && <p role="alert">{sessionError} <button onClick={refresh}>Повторить загрузку профиля</button></p>}
      <Routes>
        <Route index element={<Catalog/>}/>
        <Route path="recipe/new" element={<Gate role="write"><RecipeEditor/></Gate>}/>
        <Route path="recipe/:id" element={<RecipePage/>}/>
        <Route path="recipe/:id/edit" element={<Gate role="write"><RecipeEditor/></Gate>}/>
        <Route path="recipe/:id/media" element={<Gate role="write"><RecipeMedia/></Gate>}/>
        <Route path="ingredient/:id" element={<IngredientPage/>}/>
        <Route path="login" element={<Login key="login"/>}/>
        <Route path="register" element={<Login key="register" register/>}/>
        <Route path="recover" element={<Recovery/>}/>
        <Route path="profile" element={<Gate><ProfilePage/></Gate>}/>
        <Route path="profile/:id" element={<ProfilePage/>}/>
        <Route path="profile/:id/favorites" element={<Gate><AuthorFavorites/></Gate>}/>
        <Route path="settings" element={<Gate><Settings/></Gate>}/>
        <Route path="favorites" element={<Gate><Collection/></Gate>}/>
        <Route path="history" element={<Gate><Collection history/></Gate>}/>
        <Route path="notifications" element={<Gate><Notifications/></Gate>}/>
        <Route path="propose" element={<Gate role="write"><Proposal/></Gate>}/>
        <Route path="moderation/complaints" element={<Gate role="staff"><ModerationQueue kind="complaints"/></Gate>}/>
        <Route path="moderation/complaints/:id" element={<Gate role="staff"><ModerationDetail kind="complaints"/></Gate>}/>
        <Route path="moderation/proposals" element={<Gate role="staff"><ModerationQueue kind="proposals"/></Gate>}/>
        <Route path="moderation/proposals/:id" element={<Gate role="staff"><ModerationDetail kind="proposals"/></Gate>}/>
        <Route path="moderation/ingredient/:id?" element={<Gate role="staff"><IngredientEditor/></Gate>}/>
        <Route path="moderation/moderator" element={<Gate role="admin"><AddModerator/></Gate>}/>
        <Route path="*" element={<Page title="Страница не найдена"><Link to="/">К рецептам</Link></Page>}/>
      </Routes>
    </main></div>
  </Session.Provider>;
}

createRoot(document.getElementById('root')!).render(<BrowserRouter><App/></BrowserRouter>);
