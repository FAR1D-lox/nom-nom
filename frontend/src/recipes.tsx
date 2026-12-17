import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api, date, media, statuses, units, type Comment, type Portion, type Profile, type Recipe } from './api';
import { Data, Feedback, Field, Form, Page, Pages, Photo, listPath, useAction, useData, useSession } from './shared';
import { IngredientPicker } from './catalog';

type Reaction = 'LIKE' | 'DISLIKE';
function Reactions({path}: {path:string}) {
  const {user, canWrite} = useSession();
  const [revision, bump] = useState(0);
  const counts = useData<{likes:number; dislikes:number}>(path, revision);
  const current = useData<{reaction:Reaction | null}>(user ? path + '/user' : null, revision);
  const action = useAction();
  return <div className="actions">{(['LIKE','DISLIKE'] as const).map(reaction => {
    const active = reaction === current.data?.reaction;
    const label = (reaction === 'LIKE' ? 'Нравится' : 'Не нравится') + ' ' + ((reaction === 'LIKE' ? counts.data?.likes : counts.data?.dislikes) ?? '—');
    return canWrite ? <button key={reaction} disabled={action.busy || (!current.data && !current.error)} aria-pressed={active} onClick={() => action.run(async () => {
      await api(path, active ? 'DELETE' : 'POST', active ? undefined : {reaction});
      bump(value => value + 1);
    })}>{label}</button> : <span key={reaction}>{label}</span>;
  })}<Feedback text={action.feedback || counts.error || ''}/></div>;
}

function Complaint({id, comment = false}: {id:number; comment?:boolean}) {
  return <details><summary>Пожаловаться</summary><Form label="Отправить жалобу" success="Жалоба отправлена." onSave={form => api('/complaints/add','POST',{complainedId:id,type:form.get('type'),message:form.get('message')})}>
    <label>Причина<select name="type">{(comment ? ['BAD_COMMENT'] : ['BAD_RECIPE','RECIPE_STOLEN']).map(type => <option key={type} value={type}>{statuses[type]}</option>)}</select></label>
    <label>Описание<textarea name="message" required/></label>
  </Form></details>;
}

function CommentForm({recipeId, parentId, comment, done}: {recipeId:number; parentId?:number; comment?:Comment; done:()=>void}) {
  return <Form label={comment ? 'Сохранить' : 'Отправить'} onSave={async form => {
    const message = form.get('message');
    if (comment) await api('/comments/edit/' + recipeId + '/' + comment.id, 'PATCH', {message});
    else await api('/comments/add/' + recipeId, 'POST', {parentId,message});
    done();
  }}><label>{comment ? 'Изменить комментарий' : parentId ? 'Ваш ответ' : 'Ваш комментарий'}<textarea name="message" required defaultValue={comment?.message}/></label></Form>;
}
function Discussion({recipeId, parentId}: {recipeId:number; parentId?:number}) {
  const {canWrite} = useSession();
  const [revision, bump] = useState(0);
  return <div className="discussion">
    {canWrite && <CommentForm key={revision} recipeId={recipeId} parentId={parentId} done={() => bump(value => value + 1)}/>}
    <Pages<Comment> key={revision} request={cursor => listPath('/comments/show/' + recipeId + (parentId ? '/parent/' + parentId : ''), cursor)} next={row => String(row.id)}>{(rows,reload) =>
      rows.length ? rows.map(row => <CommentRow key={row.id} recipeId={recipeId} row={row} reload={reload}/>) : <p>{parentId ? 'Ответов пока нет.' : 'Комментариев пока нет.'}</p>
    }</Pages>
  </div>;
}
function CommentRow({recipeId,row,reload}: {recipeId:number;row:Comment;reload:()=>void}) {
  const {user,canWrite,staff} = useSession();
  const action = useAction();
  const author = useData<Profile>('/users/profile/show/' + row.authorId);
  return <article className="comment">
    <div className="actions"><Link to={'/profile/' + row.authorId}>{author.data?.username || 'Автор №' + row.authorId}</Link><small>{date(row.commentedAt)}</small></div>
    <p className="prose">{row.message}</p><Reactions path={'/reactions/comments/' + row.id}/>
    {canWrite && user?.id === row.authorId && <details><summary>Изменить</summary><CommentForm recipeId={recipeId} comment={row} done={reload}/></details>}
    {canWrite && (staff || user?.id === row.authorId) && <button disabled={action.busy} onClick={() => {
      if (confirm('Удалить комментарий?')) void action.run(async () => {await api('/comments/remove/' + recipeId + '/' + row.id, 'DELETE'); reload();});
    }}>Удалить</button>}
    {canWrite && <Complaint id={row.id} comment/>}<Feedback text={action.feedback}/>
    {(canWrite || row.commentsCount > 0) && <Replies recipeId={recipeId} row={row}/>}
  </article>;
}
function Replies({recipeId,row}: {recipeId:number;row:Comment}) {
  const [open, setOpen] = useState(false);
  return <details onToggle={event => setOpen(event.currentTarget.open)}><summary>Ответы · {row.commentsCount || 0}</summary>
    {open && <Discussion recipeId={recipeId} parentId={row.id}/>}</details>;
}

export function RecipePage() {
  const {id} = useParams();
  const [revision,bump] = useState(0);
  return <Data<Recipe> key={id + ':' + revision} path={'/recipes/show/' + id}>{recipe =>
    <RecipeDetails recipe={recipe} changed={() => bump(value => value + 1)}/>
  }</Data>;
}
function RecipeDetails({recipe,changed}: {recipe:Recipe;changed:()=>void}) {
  const {user,staff,canWrite} = useSession();
  const author = useData<Profile>('/users/profile/show/' + recipe.creatorId);
  const own = user?.id === recipe.creatorId;
  const action = useAction();
  const navigate = useNavigate();
  const video = media(recipe.videoUrl);
  const [favorite,setFavorite] = useState<boolean>();
  // Favorites are ordered by recipe ID. A cursor just above this recipe gives a membership check.
  const saved = useData<{recipeId:number}[]>(user ? '/favorites/all?size=1&cursor=' + (recipe.id + 1) : null);
  const isFavorite = favorite ?? (saved.data?.[0]?.recipeId === recipe.id);
  return <Page title={recipe.title}>
    <div className="actions"><Link to={'/profile/' + recipe.creatorId}>{author.data?.username || 'Автор №' + recipe.creatorId}</Link><small>{date(recipe.createdAt)} · Просмотры {recipe.viewsCount}</small>
      {(own || staff) && recipe.status && <small>{statuses[recipe.status]}</small>}</div>
    <div className="recipe-detail">
      <Photo url={recipe.previewUrl}/>
      <section><h2>Ингредиенты</h2><ul>{recipe.ingredients.map(item => <li key={item.ingredientId}><Link to={'/ingredient/' + item.ingredientId}>{item.name || 'Ингредиент №' + item.ingredientId}</Link> · {item.quantity} {units[item.unitOfAccount as keyof typeof units]}</li>)}</ul>
      <div className="chips">{[...recipe.dishTypes,...recipe.dishTastes,...(recipe.dietTypes || [])].map(tag => <span key={tag}>{labels[tag] || tag}</span>)}</div></section>
    </div>
    <h2>Приготовление</h2><p className="prose">{recipe.description}</p>
    {video && <video controls preload="metadata" src={video}/>}
    <Reactions path={'/reactions/recipes/' + recipe.id}/>
    <div className="actions">
      {user && <button disabled={action.busy || (!saved.data && !saved.error)} aria-pressed={isFavorite} onClick={() => action.run(async () => {
        await api(isFavorite ? '/favorites/' + recipe.id : '/favorites/add', isFavorite ? 'DELETE' : 'POST', isFavorite ? undefined : {recipeId:recipe.id}); setFavorite(!isFavorite);
      })}>{isFavorite ? 'Убрать из избранного' : 'В избранное'}</button>}
      {canWrite && own && <><Link className="button" to={'/recipe/' + recipe.id + '/edit'}>Редактировать</Link><button disabled={action.busy} onClick={() => {
        if (confirm('Удалить рецепт?')) void action.run(async () => {await api('/recipes/remove/' + recipe.id, 'DELETE'); navigate('/recover?recipeId=' + recipe.id);});
      }}>Удалить</button></>}
      {canWrite && (own || staff) && <Link className="button" to={'/recipe/' + recipe.id + '/media'}>Загрузить фото или видео</Link>}
      {staff && <button disabled={action.busy} onClick={() => action.run(async () => {
        await api('/recipes/' + (recipe.status === 'BANNED' ? 'unban/' : 'ban/') + recipe.id, 'PATCH'); changed();
      })}>{recipe.status === 'BANNED' ? 'Разблокировать рецепт' : 'Заблокировать рецепт'}</button>}
      {own && <Link to={'/recover?recipeId=' + recipe.id}>Восстановление по коду</Link>}
    </div>
    {canWrite && <Complaint id={recipe.id}/>}<Feedback text={action.feedback}/>
    <h2>Комментарии</h2><Discussion recipeId={recipe.id}/>
  </Page>;
}

const types = {MEAT:'Мясное',SEAFOOD:'Морепродукты',VEGETABLE:'Овощное',MUSHROOM:'Грибное',GRAIN_BASED:'Крупы',FLOUR_BASED:'Мучное',PASTA:'Паста',DAIRY:'Молочное',EGG_BASED:'Яичное'};
const tastes = {SALTY:'Солёное',SWEET:'Сладкое',SPICY:'Острое',BLAND:'Нейтральное',COLD:'Холодное',HOT:'Горячее',SOUR:'Кислое',BITTER:'Горькое',UMAMI:'Умами',ASTRINGENT:'Вяжущее'};
const diets = {LOW_CARB:'Низкоуглеводное',HIGH_PROTEIN:'Высокобелковое',LOW_FAT:'Низкожировое',BALANCED:'Сбалансированное',VEGETARIAN:'Вегетарианское',VEGAN:'Веганское',MONO_DIET:'Монодиета',GLUTEN_FREE:'Без глютена',LACTOSE_FREE:'Без лактозы',DASH_DIET:'DASH',MIND_DIET:'MIND',...Object.fromEntries(Array.from({length:15}, (_,i) => ['TABLE_' + (i + 1),'Стол №' + (i + 1)]))};
const labels: Record<string,string> = {...types,...tastes,...diets};

function Options({label,name,options,selected}: {label:string;name:string;options:Record<string,string>;selected?:string[]}) {
  return <fieldset className="option-group">
    <legend>{label}</legend>
    <div className="option-pills">{Object.entries(options).map(([key,value]) =>
      <label key={key}><input type="checkbox" name={name} value={key} defaultChecked={selected?.includes(key)}/><span>{value}</span></label>)}</div>
  </fieldset>;
}

const mediaFields = [
  {kind:'PREVIEW', name:'photo', label:'Фото блюда', accept:'.jpg,.jpeg,.png,image/jpeg,image/png', format:'JPG или PNG', maxMb:5},
  {kind:'VIDEO', name:'video', label:'Видео приготовления', accept:'.mp4,video/mp4', format:'MP4', maxMb:100},
] as const;
type MediaField = typeof mediaFields[number];

function mediaFile(form:FormData, name:string) {
  const file = form.get(name);
  return file instanceof File && file.name ? file : undefined;
}

function checkMediaFile(field:MediaField,file:File) {
  if (!file.size) throw new Error(field.label + ': файл пуст.');
  if (file.size > field.maxMb * 1024 * 1024) {
    throw new Error(field.label + ': максимальный размер ' + field.maxMb + ' МБ.');
  }
}

async function uploadMedia(id: number | string, field:MediaField, file:File) {
  const body = new FormData();
  body.set('file',file);
  await api('/recipes/media/' + id + '/' + field.kind,'PUT',body);
}

export function RecipeEditor() {
  const {id} = useParams();
  return id ? <Data<Recipe> path={'/recipes/show/' + id}>{recipe => <EditRecipe key={id} recipe={recipe}/>}</Data> : <EditRecipe/>;
}
function EditRecipe({recipe}: {recipe?:Recipe}) {
  const {user} = useSession();
  const navigate = useNavigate();
  const [ingredients,change] = useState<Portion[]>(recipe?.ingredients || []);
  const [savedId,setSavedId] = useState<number>();
  const [uploaded,setUploaded] = useState<MediaField['kind'][]>([]);
  if (recipe && recipe.creatorId !== user?.id) return <Page title="Редактирование"><p>Редактировать рецепт может автор.</p></Page>;
  return <Page title={recipe ? 'Редактировать рецепт' : 'Новый рецепт'}>
    {savedId !== undefined && <p><Link to={'/recipe/' + savedId}>Открыть сохранённый рецепт</Link></p>}
    <Form label={savedId !== undefined ? 'Дозагрузить файлы' : recipe ? 'Сохранить рецепт' : 'Опубликовать'} onSave={async form => {
      const files = mediaFields.flatMap(field => {
        const file = mediaFile(form,field.name);
        if (!file || uploaded.includes(field.kind)) return [];
        checkMediaFile(field,file);
        return [{field,file}];
      });
      let id = savedId;
      if (id === undefined) {
        const dishTypes = form.getAll('dishTypes'), dishTastes = form.getAll('dishTastes');
        if (!dishTypes.length || !dishTastes.length || !ingredients.length) throw new Error('Выберите тип блюда, вкус и хотя бы один ингредиент.');
        const payload = { title:form.get('title'), description:form.get('description'), dishTypes,dishTastes,dietTypes:form.getAll('dietTypes'),
          ingredients:ingredients.map(({ingredientId,quantity,unitOfAccount}) => ({ingredientId,quantity,unitOfAccount})) };
        const saved = await api<Recipe>(recipe ? '/recipes/edit/' + recipe.id : '/recipes/add', recipe ? 'PATCH' : 'POST', payload);
        id = saved.id;
        if (files.length) setSavedId(id);
      }
      for (const {field,file} of files) {
        try {
          await uploadMedia(id,field,file);
          setUploaded(previous => [...previous,field.kind]);
        } catch (error) {
          throw new Error('Рецепт сохранён. Не удалось загрузить файл «' + file.name + '». ' + (error instanceof Error ? error.message : 'Повторите загрузку.'));
        }
      }
      navigate('/recipe/' + id);
    }}>
      {savedId === undefined && <>
      <Field name="title" label="Название блюда" required defaultValue={recipe?.title}/>
      <label>Описание и приготовление<textarea name="description" rows={8} required defaultValue={recipe?.description}/></label>
      <Options name="dishTypes" label="Тип блюда (обязательно)" options={types} selected={recipe?.dishTypes}/>
      <Options name="dishTastes" label="Вкус (обязательно)" options={tastes} selected={recipe?.dishTastes}/>
      <Options name="dietTypes" label="Особенности питания" options={diets} selected={recipe?.dietTypes}/>
      <section className="recipe-ingredients" aria-labelledby="recipe-ingredients-heading">
        <h2 id="recipe-ingredients-heading">Ингредиенты <small>({ingredients.length})</small></h2>
        <IngredientPicker selected={ingredients} change={change} quantities/>
      </section>
      </>}
      {mediaFields.map(field => uploaded.includes(field.kind)
        ? <p key={field.kind}>{field.label} — файл загружен.</p>
        : <Field key={field.kind} name={field.name} label={field.label + ' (' + field.format + ', до ' + field.maxMb + ' МБ)'} type="file" accept={field.accept}/>)}
    </Form>
  </Page>;
}

export function RecipeMedia() {
  const {id} = useParams();
  return <Page title="Фото и видео рецепта">
    {mediaFields.map(field => <Form key={field.kind} label={field.kind === 'PREVIEW' ? 'Загрузить фото' : 'Загрузить видео'} success="Файл загружен." onSave={async form => {
      const file = mediaFile(form,field.name);
      if (!file || !id) throw new Error('Выберите файл.');
      checkMediaFile(field,file);
      await uploadMedia(id,field,file);
    }}>
      <Field name={field.name} label={field.label + ' (' + field.format + ', до ' + field.maxMb + ' МБ)'} type="file" accept={field.accept} required/>
    </Form>)}<Link to={'/recipe/' + id}>К рецепту</Link>
  </Page>;
}
