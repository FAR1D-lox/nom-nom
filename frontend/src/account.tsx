import { useState } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { api, date, type Profile, type RecipeItem } from './api';
import { Cards, Data, Feedback, Field, Form, Page, Pages, listPath, pageSize, useAction, useSession } from './shared';

export function Login({register = false}: {register?:boolean}) {
  const {signIn} = useSession();
  const navigate = useNavigate();
  return <Page title={register ? 'Регистрация' : 'Вход'}>
    <Form label={register ? 'Создать аккаунт' : 'Войти'} onSave={async form => {
      const result = await api<{token:string}>('/auth/' + (register ? 'register' : 'login'),'POST',Object.fromEntries(form));
      signIn(result.token); navigate('/profile');
    }}><Field name="username" label="Имя пользователя" required autoComplete="username"/>
      {register && <Field name="mail" label="Почта" type="email" required autoComplete="email"/>}
      <Field name="password" label="Пароль" type="password" required autoComplete={register ? 'new-password' : 'current-password'}/>
    </Form><div className="actions"><Link to={register ? '/login' : '/register'}>{register ? 'Уже есть аккаунт' : 'Регистрация'}</Link>
    {!register && <><Link to="/recover">Забыли пароль?</Link><Link to="/recover?account=1">Восстановить удалённый аккаунт</Link></>}</div>
  </Page>;
}

function PasswordFields() {
  return <><Field name="newPassword" label="Новый пароль" type="password" required autoComplete="new-password"/>
    <Field name="repeatedPassword" label="Повторите пароль" type="password" required autoComplete="new-password"/></>;
}
function passwordBody(form:FormData) {
  if (form.get('newPassword') !== form.get('repeatedPassword')) throw new Error('Пароли должны совпадать.');
  return Object.fromEntries(form);
}

export function Recovery() {
  const [params] = useSearchParams();
  const recipeId = Number(params.get('recipeId')) || undefined;
  const account = params.get('account') === '1';
  const [mail, setMail] = useState('');
  const [finished,finish] = useState(false);
  const title = recipeId ? 'Восстановление рецепта' : account ? 'Восстановление аккаунта' : 'Восстановление пароля';
  const resetPassword = !recipeId && !account;
  const base = '/auth/recovery/' + (resetPassword ? 'password/' : '');
  return <Page title={title}>{finished ? <p>{resetPassword ? 'Пароль изменён.' : 'Запрос подтверждён.'} <Link to={recipeId ? '/recipe/' + recipeId : '/login'}>{recipeId ? 'К рецепту' : 'Войти'}</Link></p> : <>
    <Form label={mail ? 'Отправить код повторно' : 'Отправить код'} success="Если адрес подходит, на него придёт код." onSave={async form => {
      const address = String(form.get('mail')); await api(base + 'code','POST',{mail:address,recipeId}); setMail(address);
    }}><Field name="mail" type="email" label="Почта" required/></Form>
    {mail && <Form label="Подтвердить" onSave={async form => {
      const fields = resetPassword ? passwordBody(form) : Object.fromEntries(form);
      await api(base + 'confirm','POST',{...fields,mail,recipeId}); finish(true);
    }}><Field name="code" label="Код из письма" required autoComplete="one-time-code"/>{resetPassword && <PasswordFields/>}</Form>}
  </>}</Page>;
}

type Saved = {recipeId:number;recipeTitle?:string;title?:string;previewUrl?:string;viewedAt?:string;id?:number};
export function Collection({history = false, authorId}: {history?:boolean;authorId?:number}) {
  const action = useAction();
  const path = history ? '/view-history/all' : authorId ? '/favorites/users/' + authorId : '/favorites/all';
  return <Page title={history ? 'История просмотров' : 'Избранное'}>
    <Pages<Saved> key={path} request={cursor => listPath(path,cursor)} next={row => String(history ? row.id : row.recipeId)}>{(rows,reload) => <>
      <Cards items={rows.map(row => ({id:row.recipeId,title:row.recipeTitle || row.title || 'Рецепт №' + row.recipeId,previewUrl:row.previewUrl,createdAt:row.viewedAt}))}/>
      {!authorId && rows.length > 0 && <details><summary>Управление списком</summary><ul className="manage-list">{rows.map(row => <li key={row.recipeId}>
        <span>{row.title || row.recipeTitle}</span><button disabled={action.busy} onClick={() => action.run(async () => {await api((history ? '/view-history/' : '/favorites/') + row.recipeId,'DELETE'); reload();})}>Убрать</button>
      </li>)}</ul></details>}
    </>}</Pages><Feedback text={action.feedback}/>
  </Page>;
}

export function Notifications() {
  return <Page title="Уведомления"><Pages<{id:number; message:string; notifiedAt:string; isRead?:boolean; type:string; notifiedId:number}> request={cursor => listPath('/notifications/all',cursor)} next={row => String(row.id)}>{rows =>
    rows.length ? <ul className="plain-list">{rows.map(row => <li key={row.id}><strong>{row.message}</strong> <small>{date(row.notifiedAt)}</small>{row.notifiedId && row.type === 'FOLLOW' ? <Link to={'/profile/' + row.notifiedId}>Профиль</Link> : row.notifiedId && row.type === 'RECIPE_LIKE' ? <Link to={'/recipe/' + row.notifiedId}>Рецепт</Link> : null}</li>)}</ul> : <p>Уведомлений пока нет.</p>
  }</Pages></Page>;
}

function People({path}: {path:string}) {
  return <Pages<Profile> key={path} request={cursor => ({path:path + '?pageSize=' + pageSize + (cursor ? '&pageNumber=' + cursor : '')})} next={(_,cursor) => String(Number(cursor) + 1)}>{rows =>
    <div className="rows">{rows.length ? rows.map(row => <Link key={row.id} to={'/profile/' + row.id}>{row.username}</Link>) : <p>Список пуст.</p>}</div>
  }</Pages>;
}

export function ProfilePage() {
  const {id} = useParams();
  const {user} = useSession();
  const own = !id || Number(id) === user?.id;
  const [revision,bump] = useState(0);
  return <Data<Profile> key={String(id) + revision} path={'/users/profile/show/' + (own ? 'me' : id)}>{profile =>
    <ProfileDetails profile={profile} own={own} reload={() => bump(value => value + 1)}/>
  }</Data>;
}
function ProfileDetails({profile,own,reload}: {profile:Profile;own:boolean;reload:()=>void}) {
  const {user,staff,canWrite} = useSession();
  const action = useAction();
  const [people,setPeople] = useState('');
  return <Page title={profile.username}>
    <p>{profile.subscribersCount} подписчиков · {profile.subscriptionsCount} подписок</p>
    {profile.role === 'BANNED' && (own || staff) && <p className="feedback">Аккаунт заблокирован</p>}
    {own && <p>{profile.mail}</p>}
    <div className="actions">
      {own && <Link className="button" to="/settings">Настройки</Link>}
      {own && canWrite && <Link className="button primary" to="/recipe/new">Добавить рецепт</Link>}
      {user && !own && <>
        <button disabled={action.busy} onClick={() => action.run(async () => {await api('/users/subscriptions/add/' + profile.id,'POST'); reload();},'Подписка оформлена.')}>Подписаться</button>
        <button disabled={action.busy} onClick={() => action.run(async () => {await api('/users/subscriptions/remove/' + profile.id,'DELETE'); reload();},'Подписка отменена.')}>Отписаться</button>
        <Link className="button" to={'/profile/' + profile.id + '/favorites'}>Избранное автора</Link>
      </>}
      {user && (own || profile.subscribeVision === 'VISIBLE') && <button aria-pressed={people === 'subscriptions'} onClick={() => setPeople(people === 'subscriptions' ? '' : 'subscriptions')}>Подписки</button>}
      {own && <button aria-pressed={people === 'subscribers'} onClick={() => setPeople(people === 'subscribers' ? '' : 'subscribers')}>Подписчики</button>}
      {staff && !own && <button disabled={action.busy} onClick={() => action.run(async () => {
        await api('/auth/moderation/' + profile.id + (profile.role === 'BANNED' ? '/unban' : '/ban'),'PATCH'); reload();
      })}>{profile.role === 'BANNED' ? 'Разблокировать' : 'Заблокировать'}</button>}
    </div><Feedback text={action.feedback}/>
    {people && <People path={'/users/' + people + '/show/' + (own ? 'me' : profile.id)}/>}
    <h2>Рецепты автора</h2><Pages<RecipeItem> key={profile.id} request={cursor => listPath('/recipes/by-author/' + profile.id,cursor)} next={row => String(row.id)}>{rows => <Cards items={rows}/>}</Pages>
  </Page>;
}

export function Settings() {
  const {user, refresh, signIn} = useSession();
  const action = useAction();
  const navigate = useNavigate();
  return <Page title="Настройки аккаунта">
    <h2>Имя и почта</h2>
    <Data<{username:string;mail:string}> path="/auth/me">{identity =>
      <Form label="Сохранить" success="Профиль обновлён." onSave={async form => {
        await api('/auth/profile','PATCH',Object.fromEntries(form)); refresh();
      }}><Field name="username" label="Имя пользователя" defaultValue={identity.username} required/>
        <Field name="mail" label="Почта" type="email" defaultValue={identity.mail} required/></Form>}
    </Data>
    <h2>Приватность</h2><Form label="Сохранить" success="Настройки сохранены." onSave={async form => {
      await api('/users/profile/edit/me','POST',{subscribeVision:form.get('subscribeVision')}); refresh();
    }}><label>Видимость подписок<select name="subscribeVision" defaultValue={user?.subscribeVision}><option value="VISIBLE">Открыты</option><option value="INVISIBLE">Скрыты</option></select></label></Form>
    <h2>Пароль</h2><Form label="Изменить пароль" success="Пароль изменён." onSave={form => api('/auth/password','PATCH',passwordBody(form))}>
      <Field name="currentPassword" label="Текущий пароль" type="password" required autoComplete="current-password"/><PasswordFields/>
    </Form>
    <h2>Удаление профиля</h2><button disabled={action.busy} onClick={() => {
      if (confirm('Удалить ваш профиль?')) void action.run(async () => {await api('/users/profile/remove/me','DELETE'); signIn(null); navigate('/recover?account=1');});
    }}>Удалить профиль</button><Feedback text={action.feedback}/>
  </Page>;
}
