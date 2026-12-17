import { createContext, useContext, useEffect, useRef, useState, type FormEvent, type ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { api, date, media, statuses, type Profile, type RecipeItem } from './api';

export const Session = createContext<{user: Profile | null; pending: boolean; signIn: (token: string | null) => void; refresh: () => void}>({user:null, pending:false, signIn:()=>{}, refresh:()=>{}});
export function useSession() {
  const session = useContext(Session);
  const role = session.user?.role;
  return { ...session, staff: role === 'ADMIN' || role === 'MODERATOR', admin: role === 'ADMIN', canWrite: Boolean(session.user && role !== 'BANNED' && role !== 'REMOVED') };
}

export function useData<T>(path: string | null, revision = 0): {data?: T; error?: string} {
  const [state, setState] = useState<{key: string; data?: T; error?: string}>();
  const key = path + ':' + revision;
  useEffect(() => {
    if (!path) return;
    const controller = new AbortController();
    api<T>(path, 'GET', undefined, controller.signal).then(data => {
      if (!controller.signal.aborted) setState({key, data});
    }).catch(error => {
      if (!controller.signal.aborted) setState({key, error:error.message});
    });
    return () => controller.abort();
  }, [path, key]);
  return state?.key === key ? state : {};
}

export function Data<T>({path, children}: {path: string; children: (value: T) => ReactNode}) {
  const [revision, retry] = useState(0);
  const {data, error} = useData<T>(path, revision);
  if (error) return <p role="alert">{error} <button onClick={() => retry(revision + 1)}>Повторить</button></p>;
  if (data === undefined) return <p role="status">Загрузка…</p>;
  return <>{children(data)}</>;
}

export function useAction() {
  const [busy, setBusy] = useState(false);
  const [feedback, setFeedback] = useState('');
  const pending = useRef(false);
  async function run(task: () => Promise<unknown>, success = '') {
    if (pending.current) return;
    pending.current = true;
    setBusy(true);
    setFeedback('');
    try { await task(); setFeedback(success); }
    catch (error) { setFeedback(error instanceof Error ? error.message : 'Не удалось выполнить действие.'); }
    finally { pending.current = false; setBusy(false); }
  }
  return {busy, feedback, run};
}

export function Form({children, label, onSave, success}: {children: ReactNode; label: string; onSave: (form: FormData) => Promise<unknown>; success?: string}) {
  const action = useAction();
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    void action.run(() => onSave(form), success);
  }
  return <form className="editor" onSubmit={submit}><fieldset disabled={action.busy}>{children}<button className="primary">{action.busy ? 'Подождите…' : label}</button></fieldset><Feedback text={action.feedback}/></form>;
}
export function Feedback({text}: {text: string}) { return text ? <p className="feedback" role="status">{text}</p> : null; }
export function Field({name, label, ...props}: React.InputHTMLAttributes<HTMLInputElement> & {name: string; label: string}) {
  return <label>{label}<input name={name} {...props}/></label>;
}
export function Page({title, children}: {title: string; children: ReactNode}) {
  return <section className="page"><h1>{title}</h1>{children}</section>;
}
export function Photo({url}: {url?: string}) {
  const [failed, setFailed] = useState<string>();
  const src = media(url);
  return <span className="photo">{src && failed !== src
    ? <img src={src} alt="" loading="lazy" onError={() => setFailed(src)}/>
    : <span aria-hidden="true">♨</span>}</span>;
}
export function Cards({items}: {items: RecipeItem[]}) {
  if (!items.length) return <p className="empty">Рецепты не найдены.</p>;
  return <div className="recipe-grid">{items.map(item => <Link className="recipe-card" to={'/recipe/' + item.id} key={item.id}>
    <Photo url={item.previewUrl}/><span className="card-copy"><strong>{item.title}</strong>
    {(item.createdAt || item.status || item.banned) && <small>{item.banned ? statuses.BANNED : item.status ? statuses[item.status] : date(item.createdAt)}</small>}</span>
    <span className="card-arrow" aria-hidden="true">↗</span>
  </Link>)}</div>;
}

export const pageSize = 20;
export function Pages<T>({request, next, children}: {
  request: (cursor: string) => {path: string; body?: unknown};
  next: (last: T, cursor: string) => string;
  children: (rows: T[], reload: () => void) => ReactNode;
}) {
  const [rows, setRows] = useState<T[]>([]);
  const [cursor, setCursor] = useState('');
  const [revision, bump] = useState(0);
  const [state, setState] = useState<'loading'|'ready'|'error'|'end'>('loading');
  const [error, setError] = useState('');
  const callbacks = useRef({request,next});
  callbacks.current = {request,next};
  useEffect(() => {
    const controller = new AbortController();
    const {path, body} = callbacks.current.request(cursor);
    api<T[]>(path, body === undefined ? 'GET' : 'POST', body, controller.signal).then(result => {
      if (controller.signal.aborted) return;
      setRows(previous => cursor ? [...previous, ...result] : result);
      setState(result.length < pageSize ? 'end' : 'ready');
    }).catch(reason => {
      if (!controller.signal.aborted) { setError(reason.message); setState('error'); }
    });
    return () => controller.abort();
  }, [cursor, revision]);
  function reload() { setRows([]); setCursor(''); setState('loading'); bump(value => value + 1); }
  function more() {
    const last = rows.at(-1);
    if (!last) return;
    const value = callbacks.current.next(last, cursor);
    if (value === cursor) { setState('end'); return; }
    setState('loading');
    setCursor(value);
  }
  return <>{(rows.length > 0 || state === 'end') && children(rows, reload)}
    {state === 'loading' && <p role="status">Загрузка…</p>}
    {state === 'ready' && <button className="more" onClick={more}>Показать ещё</button>}
    {state === 'error' && <p role="alert">{error} <button onClick={() => {setState('loading'); bump(value => value + 1);}}>Повторить</button></p>}</>;
}
export function listPath(path: string, cursor: string) {
  return {path: path + (path.includes('?') ? '&' : '?') + 'size=' + pageSize + (cursor ? '&cursor=' + encodeURIComponent(cursor) : '')};
}
