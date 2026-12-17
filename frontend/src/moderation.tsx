import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api, statuses, type Ingredient, type ListItem } from './api';
import { Data, Feedback, Field, Form, Page, Pages, listPath, useAction } from './shared';

export function Proposal() {
  return <Page title="Предложить ингредиент"><Form label="Отправить" success="Предложение отправлено." onSave={form => api('/proposals/add','POST',Object.fromEntries(form))}>
    <Field name="title" label="Название ингредиента" required/><label>Описание<textarea name="description" required/></label>
  </Form></Page>;
}
export function ModerationQueue({kind}: {kind:'complaints'|'proposals'}) {
  const [filter,setFilter] = useState('');
  return <Page title={kind === 'complaints' ? 'Жалобы' : 'Предложения ингредиентов'}>
    <label>Статус<select value={filter} onChange={event => setFilter(event.target.value)}><option value="">Все</option>{['PENDING','RESOLVED','REJECTED'].map(value => <option key={value} value={value}>{statuses[value]}</option>)}</select></label>
    <Pages<ListItem> key={kind + filter} request={cursor => listPath('/' + kind + '/all' + (filter ? '?filter=' + filter : ''),cursor)} next={row => String(row.id)}>{rows =>
      <div className="rows">{rows.length ? rows.map(row => <Link key={row.id} to={'/moderation/' + kind + '/' + row.id}><strong>{row.title || statuses[row.type || ''] || 'Жалоба №' + row.id}</strong> <small>{row.status && statuses[row.status]}{row.countComplaints !== undefined && ' · ' + row.countComplaints}</small></Link>) : <p>Записей нет.</p>}</div>
    }</Pages>
  </Page>;
}
type ModerationRecord = ListItem & {recipeId?:number; complainedId?:number; userId?:number; messages?:string[]; complaints?:unknown[]};
export function ModerationDetail({kind}: {kind:'complaints'|'proposals'}) {
  const {id} = useParams();
  const [revision,bump] = useState(0);
  const title = kind === 'complaints' ? 'Жалоба' : 'Предложение';
  return <Data<ModerationRecord> key={kind + id + revision} path={'/' + kind + '/' + id}>{row => <Page title={row.title || title + ' №' + id}>
    <p>{row.type && statuses[row.type]} {row.status && statuses[row.status]}</p>
    <p className="prose">{row.description || row.message}</p>
    {row.messages?.map((message,index) => <p key={index}>{message}</p>)}
    {row.recipeId != null && <Link to={'/recipe/' + row.recipeId}>Открыть рецепт</Link>}
    {row.userId != null && <Link to={'/profile/' + row.userId}>Открыть профиль автора</Link>}
    {kind === 'proposals' && <p><Link to={'/moderation/ingredient?proposal=' + id}>Создать ингредиент из предложения</Link></p>}
    <Form label="Сохранить статус" onSave={async form => {
      await api('/' + kind + '/' + id,'PATCH',form.get('status')); bump(value => value + 1);
    }}><label>Статус<select name="status" defaultValue={row.status}>{['PENDING','RESOLVED','REJECTED'].map(value => <option key={value} value={value}>{statuses[value]}</option>)}</select></label></Form>
  </Page>}</Data>;
}
export function IngredientEditor() {
  const {id} = useParams();
  const proposal = new URLSearchParams(location.search).get('proposal');
  if (id) return <Data<Ingredient> path={'/ingredients/show/' + id}>{item => <IngredientForm item={item}/>}</Data>;
  if (proposal) return <Data<ListItem> path={'/proposals/' + encodeURIComponent(proposal)}>{item => <IngredientForm draft={item}/>}</Data>;
  return <IngredientForm/>;
}
function IngredientForm({item,draft}: {item?:Ingredient;draft?:ListItem}) {
  const navigate = useNavigate();
  const action = useAction();
  return <Page title={item ? 'Редактировать ингредиент' : 'Новый ингредиент'}>
    <Form label="Сохранить" onSave={async form => {
      const file = form.get('file');
      if (file instanceof File && !file.size) form.delete('file');
      const saved = await api<Ingredient>(item ? '/ingredients/edit/' + item.id : '/ingredients/add',item ? 'PATCH' : 'POST',form);
      navigate('/ingredient/' + saved.id);
    }}>
      <Field name="title" label="Название" defaultValue={item?.title || draft?.title} required/>
      <label>Описание<textarea name="description" defaultValue={item?.description || draft?.description} required/></label>
      <Field name="file" label="Фото" type="file" accept="image/*" required={!item}/>
    </Form>
    {item && <button disabled={action.busy} onClick={() => {
      if (confirm('Удалить ингредиент?')) void action.run(async () => {await api('/ingredients/remove/' + item.id,'DELETE'); navigate('/?mode=ingredients');});
    }}>Удалить ингредиент</button>}<Feedback text={action.feedback}/>
  </Page>;
}
export function AddModerator() {
  return <Page title="Создать модератора"><Form label="Создать" success="Модератор создан." onSave={form => api('/auth/moderation/moderators','POST',Object.fromEntries(form))}>
    <Field name="username" label="Имя пользователя" required/><Field name="mail" label="Почта" type="email" required/>
    <Field name="password" label="Пароль" type="password" autoComplete="new-password" required/>
  </Form></Page>;
}
