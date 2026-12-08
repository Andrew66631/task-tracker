# Task Tracker

Микросервисное приложение для управления задачами и проектами.

## Содержание

- [Архитектура](#архитектура)
- [Микросервисы](#микросервисы)
- [Технологический стек](#технологический-стек)
- [Структура проекта](#структура-проекта)
- [Требования](#требования)
- [Запуск](#запуск)
- [Конфигурация](#конфигурация)
- [База данных и миграции](#база-данных-и-миграции)
- [Аутентификация](#аутентификация)
- [Сборка](#сборка)
- [Типовые проблемы](#типовые-проблемы)

## Архитектура

Проект построен по принципу микросервисной архитектуры. Каждый сервис — отдельное
Spring Boot-приложение со своей зоной ответственности и (при необходимости) своей
схемой/таблицами в PostgreSQL. Общие классы (DTO, хелперы, события Kafka) вынесены
в модуль `common-service`.

```
┌─────────────────┐     ┌──────────────────┐     ┌─────────────────┐
│   user-service  │     │  project-service │     │   task-service  │
│  (auth, users)  │     │    (projects)    │     │     (tasks)     │
└────────┬────────┘     └────────┬─────────┘     └────────┬────────┘
         │                       │                        │
         └───────────────┬───────┴────────────────────────┘
                         │
                 ┌───────▼────────┐
                 │ common-service │
                 │ (shared code)  │
                 └───────┬────────┘
                         │
              ┌──────────▼───────────┐
              │  PostgreSQL / Kafka  │
              └──────────────────────┘
```

## Микросервисы

| Сервис            | Порт  | Назначение                                                              |
|-------------------|-------|-------------------------------------------------------------------------|
| `user-service`    | 8080  | Регистрация, логин, профиль пользователя, выдача JWT-cookie             |
| `project-service` | 8082  | Управление проектами                                                    |
| `task-service`    | 8081  | Управление задачами, список задач (Thymeleaf-вьюха `/tasks`)            |
| `common-service`  | —     | Общие DTO, хелперы (`HeaderHelper`), события Kafka; библиотека, не сервис |

> Порты указаны ориентировочно — сверьтесь с `server.port` в `application.yml`
> каждого модуля.

## Технологический стек

- **Java 21+** (в проекте используется OpenJDK 26)
- **Spring Boot 3.3.5**
    - Spring Web (MVC)
    - Spring Data JPA / Hibernate 6.5
    - Spring Kafka
    - Spring Validation
    - Spring Boot DevTools
- **Thymeleaf** — серверный рендеринг страниц (`/tasks`, `/login`, `/profile`)
- **PostgreSQL 16** — основная БД
- **Flyway** — миграции схемы
- **Lombok**, **MapStruct** — генерация кода и маппинг DTO
- **Maven** — сборка (многомодульный проект)

## Структура проекта

```
task-tracker/
├── pom.xml                 # родительский POM (агрегатор)
├── common-service/         # общие классы: DTO, HeaderHelper, события
│   └── src/main/java/com/tasktracker/common/...
├── user-service/           # аутентификация и пользователи
├── project-service/        # проекты
└── task-service/           # задачи + Thymeleaf-вьюхи
    └── src/main/resources/
        ├── application.yml
        └── templates/
            └── tasks/list.html
```

## Требования

- JDK 21 или новее
- Maven 3.9+
- PostgreSQL 16 (локально или в Docker)
- Apache Kafka (локально или в Docker) — для `task-service`
- (Опционально) Docker / Docker Compose

## Запуск

### 1. Поднять инфраструктуру

PostgreSQL (пример через Docker):

```bash
docker run -d --name tasktracker-db \
  -e POSTGRES_DB=tasktracker \
  -e POSTGRES_USER=tasktracker \
  -e POSTGRES_PASSWORD=tasktracker123 \
  -p 5432:5432 postgres:16
```

Kafka (пример через Docker Compose — добавьте при необходимости):

```bash
docker compose up -d kafka
```

### 2. Собрать проект

Из корня:

```bash
mvn clean package
```

Или только нужный модуль вместе с зависимостями:

```bash
mvn -pl task-service -am clean package
```

### 3. Запустить сервисы

Каждый сервис — отдельный процесс:

```bash
java -jar user-service/target/user-service-*.jar
java -jar project-service/target/project-service-*.jar
java -jar task-service/target/task-service-*.jar
```

Или из IDE (IntelliJ IDEA): запустить `*Application`-классы каждого модуля.

### 4. Открыть в браузере

- `http://localhost:8080/login` — вход
- `http://localhost:8080/profile` — профиль
- `http://localhost:8081/tasks` — список задач
- `http://localhost:8082/...` — проекты (эндпоинты project-service)

## Конфигурация

Конфигурация каждого сервиса — в `src/main/resources/application.yml`.

Пример для `task-service`:

```yaml
server:
  port: 8081

spring:
  application:
    name: task-service

  datasource:
    url: jdbc:postgresql://localhost:5432/tasktracker
    username: tasktracker
    password: tasktracker123
    driver-class-name: org.postgresql.Driver

  jpa:
    hibernate:
      ddl-auto: validate
    show-sql: true
    properties:
      hibernate:
        format_sql: true
        dialect: org.hibernate.dialect.PostgreSQLDialect

  flyway:
    enabled: true
    locations: classpath:db/migration
    baseline-on-migrate: true
    baseline-version: 0
    table: flyway_schema_history_tasks

  kafka:
    bootstrap-servers: localhost:9092
    consumer:
      group-id: task-service
      auto-offset-reset: earliest
      key-deserializer: org.apache.kafka.common.serialization.StringDeserializer
      value-deserializer: org.springframework.kafka.support.serializer.JsonDeserializer

logging:
  level:
    com.tasktracker: DEBUG
    org.hibernate.SQL: DEBUG

jwt:
  cookie-name: jwt-token
```

> ⚠️ **Важно:** значение `jwt.cookie-name` должно быть **одинаковым** во всех
> сервисах, которые читают или выставляют JWT-cookie (`user-service`,
> `task-service`, `project-service`). Иначе `HeaderHelper` не найдёт cookie и
> бросит `JWT cookie missing`.

## База данных и миграции

- Миграции лежат в `src/main/resources/db/migration` каждого сервиса.
- Flyway применяет их автоматически при старте (`spring.flyway.enabled: true`).
- У каждого сервиса своя таблица истории миграций (`flyway_schema_history_tasks`
  для `task-service` и т.д.), чтобы сервисы не конфликтовали в одной БД.
- `ddl-auto: validate` — Hibernate только проверяет соответствие схемы, не меняет её.

## Аутентификация

- `user-service` при логине/регистрации выставляет JWT в **HttpOnly cookie**
  с именем из `jwt.cookie-name` (по умолчанию `jwt-token`), `Path=/`,
  `Max-Age = jwt.expiration / 1000`.
- Остальные сервисы читают токен из cookie через `HeaderHelper.extractJwt(request)`
  из `common-service`.
- Если cookie нет — `HeaderHelper` бросает `IllegalStateException("JWT cookie missing")`.
  Для защищённых страниц это нужно обрабатывать (редирект на `/login`), иначе
  пользователь увидит Whitelabel 500.
- Cookie выставляется без `Secure`, поэтому работает по HTTP на `localhost`.
  Для продакшена включите `Secure` и HTTPS.

## Сборка

| Задача                                   | Команда                                       |
|------------------------------------------|-----------------------------------------------|
| Собрать всё                              | `mvn clean package`                           |
| Собрать модуль + его зависимости         | `mvn -pl task-service -am clean package`      |
| Собрать без тестов                       | `mvn clean package -DskipTests`               |
| Пересобрать в IDEA                       | `Ctrl+F9` (Build → Rebuild Project)           |

Артефакты: `<module>/target/<module>-*.jar`.

## Типовые проблемы

### `Could not resolve placeholder 'jwt.cookie-name'`

В `application.yml` сервиса отсутствует свойство `jwt.cookie-name`. Добавьте:

```yaml
jwt:
  cookie-name: jwt-token
```

### `JWT cookie missing` (500 на `/tasks`)

1. Проверьте, что `jwt.cookie-name` совпадает во всех сервисах.
2. DevTools → Application → Cookies: cookie `jwt-token` есть, `Domain=localhost`,
   `Path=/`, без `Secure`.
3. DevTools → Network → запрос `/tasks` → Request Headers: должна быть строка
   `Cookie: jwt-token=...`.
4. Если cookie нет в запросе — проверьте, что вы на `localhost`, а не `127.0.0.1`
   (для cookie это разные домены), и что логин реально прошёл.

### `Whitelabel Error Page` 404

- Проверьте порт: каждый сервис слушает свой (`server.port`).
- Убедитесь, что шаблон попал в `target/classes/templates/...` после сборки.
- Для Thymeleaf-страниц в `pom.xml` должен быть `spring-boot-starter-thymeleaf`.

### `mvn: command not found`

Установите Maven (`sudo apt install maven`) или используйте wrapper `./mvnw`,
либо встроенный Maven в IDEA (панель Maven → Lifecycle → clean/package).

### `Port already in use`

Порт занят другим процессом. Проверьте:

```bash
ss -ltnp | grep -E '8080|8081|8082'
```

и либо остановите процесс, либо поменяйте `server.port`.
