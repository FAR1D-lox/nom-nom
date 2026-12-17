export type Role = 'DEFAULT' | 'MODERATOR' | 'ADMIN' | 'BANNED' | 'REMOVED';
export type Profile = {id: number; username: string; mail?: string; role?: Role; subscribersCount?: number; subscriptionsCount?: number; subscribeVision?: string};
export type RecipeItem = {id: number; title: string; previewUrl?: string; createdAt?: string; status?: string; banned?: boolean};
export type SearchRecipe = Omit<RecipeItem, 'id'> & {recipeId: number};
export type Ingredient = {id: number; title: string; description: string; previewUrl?: string};
export type Portion = {ingredientId: number; name?: string; quantity: number; unitOfAccount: string};
export type Recipe = RecipeItem & {description: string; creatorId: number; videoUrl?: string; ingredients: Portion[]; dishTastes: string[]; dishTypes: string[]; dietTypes?: string[]; viewsCount: number; commentsCount: number};
export type Comment = {id: number; authorId: number; message: string; commentedAt: string; commentsCount: number};
export type ListItem = {id: number; title?: string; message?: string; description?: string; status?: string; username?: string; countComplaints?: number; type?: string};

export class ApiError extends Error {
  constructor(public status: number, message: string) { super(message); }
}

let token = sessionStorage.getItem('nom-nom-token');
export function setToken(value: string | null) {
  token = value;
  if (value) sessionStorage.setItem('nom-nom-token', value);
  else sessionStorage.removeItem('nom-nom-token');
}
export function hasToken() { return Boolean(token); }

export async function api<T = void>(path: string, method = 'GET', body?: unknown, signal?: AbortSignal): Promise<T> {
  const headers = new Headers();
  if (token) headers.set('Authorization', 'Bearer ' + token);
  const multipart = body instanceof FormData;
  if (body !== undefined && !multipart) headers.set('Content-Type', 'application/json');
  const timeout = AbortSignal.timeout(multipart ? 120_000 : 25_000);
  const requestSignal = signal ? AbortSignal.any([signal, timeout]) : timeout;
  let response: Response;
  let content: string;
  try {
    response = await fetch('/api' + path, { method, headers, signal: requestSignal, body: multipart ? body : JSON.stringify(body) });
    content = await response.text();
  } catch (error) {
    if (signal?.aborted) throw error;
    if (timeout.aborted) {
      throw new Error(method === 'GET'
        ? 'Сервер слишком долго отвечает. Попробуйте ещё раз.'
        : 'Сервер слишком долго отвечает. Проверьте, сохранилось ли изменение, прежде чем повторить действие.');
    }
    throw new Error('Не удалось связаться с сервером.');
  }
  if (response.status === 401 && method === 'GET' && token) {
    window.dispatchEvent(new Event('nom-nom-expired'));
  }
  const json = response.headers.get('content-type')?.includes('json');
  if (!response.ok) {
    const messages: Record<number, string> = {400:'Проверьте введённые данные.',401:'Проверьте данные для входа или войдите снова.',403:'У вас нет доступа к этому действию.',404:'Запись не найдена.',409:'Действие конфликтует с текущим состоянием.',413:'Файл слишком большой.',415:'Формат файла не поддерживается.'};
    throw new ApiError(response.status, messages[response.status] || 'Сервис временно недоступен. Попробуйте ещё раз.');
  }
  return (json && content ? JSON.parse(content) : content || undefined) as T;
}

export function media(url?: string) {
  if (!url) return;
  if (/^\/(recipes\/media|ingredients\/images)\//.test(url)) return '/api' + url;
  if (/^https?:\/\//i.test(url)) return url;
}
export function date(value?: string) {
  return value ? new Date(value).toLocaleDateString('ru-RU') : '';
}
export const statuses: Record<string, string> = { ALLOWED:'Опубликован', CHECKING:'На проверке', BANNED:'Заблокирован', REMOVED:'Удалён', PENDING:'На рассмотрении', RESOLVED:'Рассмотрено', REJECTED:'Отклонено', RECIPE_STOLEN:'Заимствование рецепта', BAD_RECIPE:'Недопустимый рецепт', BAD_COMMENT:'Недопустимый комментарий' };
export const units = { GRAM:'г', LITER:'л', GLASSES:'стак.', TEASPOONS:'ч. л.' };
