import { useLayoutEffect, useRef, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { type Ingredient, type Portion, type RecipeItem, type SearchRecipe, units } from './api';
import { Cards, Data, Field, Form, Page, Pages, Photo, pageSize, useSession } from './shared';

const modes = {recipes:'Рецепты', ingredients:'Ингредиенты', authors:'Авторы', selection:'По ингредиентам', stock:'Из моих продуктов'};
type Mode = keyof typeof modes;
const offset = (_: unknown, cursor: string) => String(Number(cursor) + pageSize);
const page = (_: unknown, cursor: string) => String(Number(cursor) + 1);

export function IngredientPicker({selected, change, quantities = false}: {selected: Portion[]; change: (rows: Portion[]) => void; quantities?: boolean}) {
  const [query, setQuery] = useState('');
  const search = useRef<HTMLInputElement>(null);
  function update(id: number, patch: Partial<Portion>) {
    change(selected.map(item => item.ingredientId === id ? {...item, ...patch} : item));
  }
  return <div className="picker">
    <label>Найти ингредиент
      <input ref={search} type="search" value={query} placeholder={selected.length ? 'Найти ещё ингредиент' : 'Введите название'}
        onChange={event => setQuery(event.target.value)}
        onKeyDown={event => { if (event.key === 'Enter' && !event.nativeEvent.isComposing) event.preventDefault(); }}/>
    </label>
    {query.trim().length > 0 && <Data<Ingredient[]> path={'/search/ingredients/by-title?size=10&title=' + encodeURIComponent(query.trim())}>{items =>
      <div className="chips">{items.length ? items.map(item => <button key={item.id} type="button" disabled={selected.some(row => row.ingredientId === item.id)} onClick={() => {
        change([...selected, {ingredientId:item.id, name:item.title, quantity:1, unitOfAccount:'GRAM'}]);
        setQuery('');
        search.current?.focus();
      }} aria-label={'Добавить ' + item.title}>{item.title} ＋</button>) : 'Ингредиенты не найдены.'}</div>
    }</Data>}
    {selected.length > 0 && <div className="selected-ingredients" role="group" aria-label="Добавленные ингредиенты">
    {selected.map(item => <div className="portion" key={item.ingredientId}>
      <Link to={'/ingredient/' + item.ingredientId}>{item.name || 'Ингредиент №' + item.ingredientId}</Link>
      {quantities && <><input aria-label={'Количество: ' + (item.name || item.ingredientId)} required type="number" step="any" min="0.000001" value={item.quantity || ''} onChange={e => update(item.ingredientId, {quantity:Number(e.target.value)})}/>
        <select aria-label={'Единица измерения: ' + (item.name || item.ingredientId)} value={item.unitOfAccount} onChange={e => update(item.ingredientId, {unitOfAccount:e.target.value})}>{Object.entries(units).map(([id,label]) => <option key={id} value={id}>{label}</option>)}</select></>}
      <button type="button" aria-label={'Убрать ' + (item.name || item.ingredientId)} onClick={() => change(selected.filter(row => row.ingredientId !== item.ingredientId))}>×</button>
    </div>)}</div>}
  </div>;
}

export function Catalog() {
  const {user, pending} = useSession();
  const [params, setParams] = useSearchParams();
  const requestedMode = params.get('mode') || '';
  const mode = Object.hasOwn(modes, requestedMode) ? requestedMode as Mode : 'recipes';
  const query = params.get('q') || '';
  const [ingredients, setIngredients] = useState<Portion[]>([]);
  const [selection, select] = useState<Portion[]>([]);
  const multi = mode === 'selection' || mode === 'stock';
  const size = '&size=' + pageSize;
  const resultsKey = mode + ':' + query + ':' + JSON.stringify(selection);
  const header = useRef<HTMLDivElement>(null);
  const results = useRef<HTMLDivElement>(null);
  useLayoutEffect(() => {
    const panel = results.current!;
    const fit = () => {
      const height = Math.max(240, window.innerHeight - panel.getBoundingClientRect().top - 8);
      panel.style.setProperty('--results-height', height + 'px');
    };
    const observer = new ResizeObserver(fit);
    observer.observe(header.current!);
    const top = document.querySelector('.top');
    if (top) observer.observe(top);
    window.addEventListener('resize', fit);
    fit();
    return () => { observer.disconnect(); window.removeEventListener('resize', fit); };
  }, []);
  useLayoutEffect(() => { if (results.current) results.current.scrollTop = 0; }, [resultsKey]);
  return <section className="catalog">
    <div className="catalog-head" ref={header}>
      <h1 className="visually-hidden">Каталог рецептов</h1>
      <nav className="chips" aria-label="Виды поиска">{Object.entries(modes).map(([value,label]) =>
        <Link key={value} className={value === mode ? 'selected' : ''} to={value === 'recipes' ? '/' : '/?mode=' + value} onClick={() => select([])}>{label}</Link>)}</nav>
      {multi ? <Form label="Подобрать рецепты" onSave={async () => {
        if (!ingredients.length) throw new Error('Добавьте хотя бы один ингредиент.');
        select(ingredients);
      }}><IngredientPicker selected={ingredients} change={setIngredients} quantities={mode === 'stock'}/></Form>
      : mode !== 'recipes' && <form key={mode + ':' + query} className="search" role="search" onSubmit={event => {
        event.preventDefault();
        const q = String(new FormData(event.currentTarget).get('q')).trim();
        setParams({mode, ...(q ? {q} : {})});
      }}><input name="q" type="search" aria-label={modes[mode]} defaultValue={query} placeholder={mode === 'authors' ? 'Имя автора' : 'Название ингредиента'}/>
        <button className="primary">Найти</button></form>}
    </div>
    <div className="catalog-results" ref={results} tabIndex={0} aria-label="Результаты">
      {mode === 'recipes' && !query && (user
        ? <><h2>Рекомендации</h2><Pages<RecipeItem> key={user.id} request={cursor => ({path:'/recommendations/all?page=' + (cursor || 0) + size})} next={page}>{rows => <Cards items={rows}/>}</Pages></>
        : !pending && <p className="empty">Введите название блюда или <Link to="/login">войдите</Link>, чтобы увидеть персональные рекомендации.</p>)}
      {mode === 'ingredients' && query && <Pages<Ingredient> key={resultsKey} request={cursor => ({path:'/search/ingredients/by-title?title=' + encodeURIComponent(query) + '&page=' + (cursor || 0) + size})} next={page}>{rows => <div className="rows">{rows.length ? rows.map(item => <Link key={item.id} to={'/ingredient/' + item.id}><Photo url={item.previewUrl}/><strong>{item.title}</strong></Link>) : <p>Ингредиенты не найдены.</p>}</div>}</Pages>}
      {mode === 'authors' && query && <Pages<{userId:number; username:string; banned?:boolean}> key={resultsKey} request={cursor => ({path:'/search/users/by-name?name=' + encodeURIComponent(query) + '&offset=' + (cursor || 0) + size})} next={offset}>{rows => <div className="rows">{rows.length ? rows.map(item => <Link key={item.userId} to={'/profile/' + item.userId}>{item.username}{item.banned && ' · Заблокирован'}</Link>) : <p>Авторы не найдены.</p>}</div>}</Pages>}
      {((mode === 'recipes' && query) || (multi && selection.length > 0)) && <><h2>Найденные рецепты</h2><Pages<SearchRecipe> key={resultsKey} next={offset} request={cursor => {
        const pagination = '&offset=' + (cursor || 0) + size;
        if (mode === 'stock') return {path:'/search/recipes/by-stock?offset=' + (cursor || 0) + size, body:selection.map(({ingredientId,quantity,unitOfAccount}) => ({ingredientId,quantity,unitOfAccount}))};
        if (mode === 'selection') return {path:'/search/recipes/by-ingredients?ingredientIds=' + selection.map(row => row.ingredientId).join(',') + pagination};
        return {path:'/search/recipes/by-title?title=' + encodeURIComponent(query) + pagination};
      }}>{rows => <Cards items={rows.map(row => ({...row,id:row.recipeId}))}/>}</Pages></>}
    </div>
  </section>;
}

export function IngredientPage() {
  const {id} = useParams();
  return <Data<Ingredient> path={'/ingredients/show/' + id}>{item => <Page title={item.title}>
    <Photo url={item.previewUrl}/><p className="prose">{item.description}</p>
    <IngredientActions id={item.id}/>
    <h2>Рецепты с этим ингредиентом</h2>
    <Pages<SearchRecipe> key={id} request={cursor => ({path:'/search/recipes/by-ingredient/' + id + '?offset=' + (cursor || 0) + '&size=' + pageSize})} next={offset}>{rows => <Cards items={rows.map(row => ({...row,id:row.recipeId}))}/>}</Pages>
  </Page>}</Data>;
}
function IngredientActions({id}: {id:number}) {
  return useSession().staff ? <Link className="button" to={'/moderation/ingredient/' + id}>Управление ингредиентом</Link> : null;
}
