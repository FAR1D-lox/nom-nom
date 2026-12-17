# nom-nom

![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 4.1](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F)
![React 19](https://img.shields.io/badge/React-19-61DAFB)

**nom-nom** — микросервисная платформа для публикации и поиска кулинарных рецептов. Можно искать блюда по названию, ингредиентам или запасам продуктов с учётом их количества. После входа пользователи могут публиковать рецепты, сохранять их в избранное, подписываться на авторов, оставлять комментарии и реакции, получать уведомления и персональные рекомендации. Для модерации предусмотрены жалобы на рецепты и комментарии и рассмотрение предложений по ингредиентам.

## Архитектура

### HTTP и gRPC

Браузер обращается к REST API через шлюз. В режиме разработки Vite пересылает запросы `/api/*` на шлюз. Для запроса с действительным JWT шлюз уточняет текущую роль пользователя через `GET /auth/session/role`. Подписи на стрелках от шлюза показывают префиксы маршрутов.

```mermaid
flowchart LR
    Web["frontend"] -->|"REST /api/*"| Gateway["gateway-service :8094"]
    Gateway -->|"/auth + проверка роли"| Auth["authorization-service"]
    Gateway -->|"/users"| User["user-service"]
    Gateway -->|"/recipes"| Recipe["recipe-service"]
    Gateway -->|"/ingredients"| Ingredient["ingredient-service"]
    Gateway -->|"/search"| Search["search-service"]
    Gateway -->|"/favorites"| Favorite["favorite-service"]
    Gateway -->|"/view-history"| History["view-history-service"]
    Gateway -->|"/recommendations"| Recommendation["recommendation-service"]
    Gateway -->|"/complaints"| Complaint["complaint-service"]
    Gateway -->|"/comments"| Comment["comment-service"]
    Gateway -->|"/reactions"| Reaction["reaction-service"]
    Gateway -->|"/notifications"| Notification["notification-service"]
    Gateway -->|"/proposals"| Proposal["proposal-service"]

    Recipe -->|"gRPC: проверка и данные ингредиентов"| Ingredient
    Search -->|"gRPC: карточки рецептов и данные для индекса"| Recipe
    Search -->|"gRPC: поиск ингредиентов по названию"| Ingredient
    Favorite -->|"gRPC: превью рецепта"| Recipe
    History -->|"gRPC: сводки рецептов"| Recipe
    Recommendation -->|"gRPC: сводки рецептов"| Recipe
    Complaint -->|"HTTP HEAD: проверка рецепта"| Recipe
    Complaint -->|"HTTP HEAD: проверка комментария и ID рецепта"| Comment
    Search -->|"HTTP: поиск и обновление индексов"| Index[("Elasticsearch")]
    Auth -->|"SMTP: коды восстановления"| Mail["SMTP-сервер"]
```

### События Kafka

Узлы со списками топиков показывают, кто публикует события и какие сервисы их читают. Топики с одинаковыми отправителем и подписчиками объединены в одном узле. У каждого имени топика на схемах есть суффикс `-topic` в конфигурации по умолчанию. Сервисы-отправители записывают события в свою таблицу outbox вместе с изменениями данных и публикуют их в Kafka отдельной фоновой задачей.

#### Жизненный цикл и поисковый индекс

```mermaid
flowchart LR
    Auth["authorization-service"] --> Registered["user-registered<br/>user-moderation-changed"]
    Registered --> User["user-service"]
    Auth --> UserRestored["user-restored"]
    UserRestored --> User
    UserRestored --> Recipe["recipe-service"]
    UserRestored --> Comment["comment-service"]
    UserRestored --> Reaction["reaction-service"]
    UserRestored --> Favorite["favorite-service"]
    Auth --> RestoreRequested["recipe-restore-requested"]
    RestoreRequested --> Recipe

    User --> UserRemoved["user-removed"]
    UserRemoved --> Auth
    UserRemoved --> Recipe
    UserRemoved --> Comment
    UserRemoved --> Reaction
    UserRemoved --> Favorite
    User --> UserSearch["user-search-changed"]
    UserSearch --> Search["search-service"]

    Ingredient["ingredient-service"] --> IngredientRemoved["ingredient-removed"]
    IngredientRemoved --> Recipe
    Recipe --> RecipeState["recipe-added<br/>recipe-banned<br/>recipe-unbanned"]
    RecipeState --> Comment
    RecipeState --> Reaction
    Recipe --> RecipeLifecycle["recipe-removed<br/>recipe-restored"]
    RecipeLifecycle --> Comment
    RecipeLifecycle --> Reaction
    RecipeLifecycle --> Favorite
    Recipe --> RecipeSearch["recipe-search-changed"]
    RecipeSearch --> Search
    RecipeSearch --> Recommendation["recommendation-service"]

    Comment --> CommentLifecycle["comment-added<br/>comment-removed<br/>comment-restored"]
    CommentLifecycle --> Recipe
    CommentLifecycle --> Reaction
```

#### Просмотры, реакции и уведомления

```mermaid
flowchart LR
    Recipe["recipe-service"] --> Viewed["recipe-viewed"]
    Viewed --> History["view-history-service"]
    Viewed --> Recommendation["recommendation-service"]

    Reaction["reaction-service"] --> RecipeReaction["recipe-reaction-added<br/>recipe-reaction-removed"]
    RecipeReaction --> Recipe
    RecipeReaction --> Recommendation
    Reaction --> CommentReaction["comment-reaction-added<br/>comment-reaction-removed"]
    CommentReaction --> Comment["comment-service"]

    Recipe --> RecipeLiked["recipe-liked"]
    RecipeLiked --> Notification["notification-service"]
    Comment --> CommentActivity["comment-answered<br/>comment-liked"]
    CommentActivity --> Notification
    User["user-service"] --> Subscribed["user-subscribed"]
    Subscribed --> Notification
```

Например, при добавлении реакции на рецепт `reaction-service` публикует `recipe-reaction-added-topic`. Рекомендации учитывают её при ранжировании, а `recipe-service` обновляет счётчик. Для отметки «Нравится» сервис рецептов публикует `recipe-liked-topic`, из которого сервис уведомлений получает данные для уведомления автора.

### Хранилища

В [Docker Compose](docker-compose.yaml) у каждого сервиса с PostgreSQL своя база. Поиск хранит индексы в Elasticsearch. Медиа и данные инфраструктуры сохраняются в именованных томах.

| Компонент | База или том в Compose |
| --- | --- |
| `authorization-service` | PostgreSQL `auth_db` |
| `user-service` | PostgreSQL `user_db` |
| `recipe-service` | PostgreSQL `recipe_db`, том `recipe-media` |
| `ingredient-service` | PostgreSQL `ingredient_db`, том `ingredient-images` |
| `reaction-service` | PostgreSQL `reaction_db` |
| `comment-service` | PostgreSQL `comment_db` |
| `notification-service` | PostgreSQL `notification_db` |
| `favorite-service` | PostgreSQL `favorite_db` |
| `proposal-service` | PostgreSQL `proposal_db` |
| `view-history-service` | PostgreSQL `view_history_db` |
| `complaint-service` | PostgreSQL `complaint_db` |
| `recommendation-service` | PostgreSQL `recommendation_db` |
| Elasticsearch для `search-service` | Том `search-index-data` |
| Kafka | Том `kafka_data` |

## Технологический стек

| Компонент | Технологии |
| --- | --- |
| Backend | Java 21, Spring Boot 4.1, Gradle 8.14 |
| HTTP API | Spring Web, Spring Cloud Gateway, Spring Security, JWT |
| Внутренние контракты | gRPC, Protocol Buffers |
| События | Apache Kafka в режиме KRaft |
| Хранение и поиск | PostgreSQL 16, Elasticsearch 8.19 |
| Frontend | React 19, TypeScript, Vite 7 |
| Локальное окружение | Docker Compose |
| Тестирование backend | JUnit 5, Mockito, Spring Boot Test |

## Структура репозитория

| Модуль | Назначение |
| --- | --- |
| [gateway-service](gateway-service/) | Единая точка входа для REST API |
| [authorization-service](authorization-service/) | Регистрация, вход, выпуск JWT, восстановление доступа и роли |
| [user-service](user-service/) | Профили, подписки и подписчики |
| [recipe-service](recipe-service/) | Публикация, редактирование и просмотр рецептов, загрузка медиа |
| [ingredient-service](ingredient-service/) | Каталог ингредиентов и их изображения |
| [search-service](search-service/) | Поиск рецептов, ингредиентов и пользователей |
| [recommendation-service](recommendation-service/) | Персональная выдача рецептов с учётом действий пользователя |
| [view-history-service](view-history-service/) | История просмотров рецептов |
| [favorite-service](favorite-service/) | Избранные рецепты |
| [comment-service](comment-service/) | Комментарии и ответы |
| [reaction-service](reaction-service/) | Реакции на рецепты и комментарии |
| [notification-service](notification-service/) | Уведомления о подписках, ответах и отметках «Нравится» |
| [complaint-service](complaint-service/) | Жалобы на рецепты и комментарии |
| [proposal-service](proposal-service/) | Предложения по каталогу ингредиентов |
| [recipe-api](recipe-api/), [ingredient-api](ingredient-api/) | Protobuf-контракты и генерация Java-кода для gRPC |
| [common-libs](common-libs/) | Общие типы событий и классы для сервисов |
| [frontend](frontend/) | Веб-клиент |

## Быстрый старт

Понадобятся Docker с Compose v2 и Node.js версии 20.19+ в ветке 20 или 22.12 и новее. Для запуска Gradle на хосте нужен JDK 21. При сборке backend внутри Docker JDK берётся из образа.

### Backend

В корне репозитория создай файл `.env` по образцу [`.env.example`](.env.example). Для переменных используй формат `ИМЯ=значение`. Задай свой `JWT_SECRET` длиной от 32 байт и укажи `BOOTSTRAP_ADMIN_USERNAME`, `BOOTSTRAP_ADMIN_MAIL` и `BOOTSTRAP_ADMIN_PASSWORD` для создания администратора при запуске. Для отправки кодов восстановления по email нужен доступный из контейнера SMTP-сервер. Его параметры `SMTP_*` перечислены в [docker-compose.yaml](docker-compose.yaml).

```powershell
docker compose up --build -d
docker compose ps
```

Могут возникать проблемы с search-service. Если возникнут - запустите его после отдельно.

```powershell
docker compose up -d search-service
```

Когда сервисы запустятся, шлюз будет доступен на [localhost:8094](http://localhost:8094). Например, поиск рецептов по названию доступен без входа.

```powershell
curl.exe "http://localhost:8094/search/recipes/by-title?title=salad"
```

### Frontend

В отдельном терминале из корня репозитория запусти Vite.

```powershell
cd frontend
npm ci
npm run dev
```

Открой адрес из вывода Vite (обычно [localhost:5173](http://localhost:5173)). В режиме разработки Vite перенаправляет запросы с префиксом `/api` на шлюз, убирая этот префикс. Адрес шлюза можно задать через `GATEWAY_URL` в файле `frontend/.env.local`. Команды сборки и настройки публикации описаны в [README фронтенда](frontend/README.md).

### Остановка

Останови Vite через Ctrl+C и выполни в корне репозитория:

```powershell
docker compose down
```

## Тестирование

На Windows запускай тесты из корня проекта через Gradle Wrapper.

```powershell
.\gradlew.bat test
.\gradlew.bat :search-service:test --tests '*SearchServiceImplTest'
```

В Linux и macOS используй `./gradlew`. Тесты, которые загружают контекст Spring, могут ожидать запущенные базы соответствующих сервисов. Для отдельных интеграционных сценариев адреса PostgreSQL, Kafka и Elasticsearch задаются через переменные окружения.

| Сценарий | Переменные окружения |
| --- | --- |
| Индекс поиска | `SEARCH_TEST_ELASTICSEARCH_URL` |
| Доставка уведомлений через Kafka | `NOTIFICATION_TEST_KAFKA_BOOTSTRAP`, `NOTIFICATION_TEST_DATABASE_URL` |
| Outbox реакций и счётчики реакций | `REACTION_TEST_DATABASE_URL` |

## Кодогенерация gRPC

После изменения [контракта рецептов](recipe-api/src/main/proto/recipe_service.proto) или [контракта ингредиентов](ingredient-api/src/main/proto/ingredient_service.proto) сгенерируй Java-классы через Gradle. При обычной сборке генерация выполняется автоматически.

```powershell
.\gradlew.bat :recipe-api:generateProto :ingredient-api:generateProto
```
