## Lab7 — Spring Boot + JWT + MongoDB

## Описание
Учебный backend-проект на Spring Boot с JWT-аутентификацией и refresh-токенами, хранением данных в MongoDB и защитой REST API через Spring Security.

---

## Стек и зависимости
Проект собирается Maven’ом (`pom.xml`), Java **21**, Spring Boot **4.0.3**.

- **Spring Web MVC** (`spring-boot-starter-webmvc`): REST API
- **Spring Security** (`spring-boot-starter-security`): безопасность, фильтры, `AuthenticationManager`
- **Spring Data MongoDB** (`spring-boot-starter-data-mongodb`): доступ к MongoDB
- **JWT** (`io.jsonwebtoken:jjwt-*`): генерация/парсинг/валидация JWT
- **Validation** (`spring-boot-starter-validation`): валидация (подключена зависимостью)
- **Lombok**: сокращение boilerplate (builder/data/constructors)

---

## Структура проекта

### Точка входа
- **`com.jwt.lab7.Lab7Application`** — старт приложения (`@SpringBootApplication`).

### Пакеты и ответственность (слои)
Базовый пакет: **`com.jwt.lab7`**

- **`controller/`** — HTTP слой (REST контроллеры).
- **`service/`** — бизнес-логика (регистрация, логин, refresh, JWT операции).
- **`repository/`** — слой доступа к данным (Spring Data репозитории MongoDB).
- **`model/`** — доменные модели (MongoDB документы + модель пользователя для Security).
- **`dto/`** — DTO запросов/ответов API.
- **`security/`** — конфигурация Spring Security + JWT фильтр.

---

## Конфигурация (application.properties)
Файл: **`src/main/resources/application.properties`**

- **MongoDB**
  - `spring.data.mongodb.uri=mongodb://127.0.0.1:27017/lab7_jwt`
- **JWT**
  - `application.security.jwt.secret-key=...` — ключ подписи токенов
  - `application.security.jwt.access-token.expiration=900000` — access token TTL (15 минут)
  - `application.security.jwt.refresh-token.expiration=604800000` — refresh token TTL (7 дней)
- **Логи**
  - `logging.level.org.springframework.security=DEBUG` — подробные логи Spring Security

---

## Модели (model)

### `User`
Пакет: `com.jwt.lab7.model`

- MongoDB коллекция: **`users`**
- Поля: `id`, `email` (unique), `password`, `role`
- Реализует **`UserDetails`**, поэтому Spring Security использует эту сущность как `UserDetails`.
- Роли/права:
  - `getAuthorities()` возвращает `ROLE_<ROLE>` (например, `ROLE_USER`)

### `RefreshToken`
Пакет: `com.jwt.lab7.model`

- MongoDB коллекция: **`refresh_tokens`**
- Поля: `id`, `token` (unique), `expiryDate`, `revoked`, `user`
- Связь с пользователем: `@DocumentReference` на `User`

### `Role`
Enum ролей (в проекте задана роль `USER`).

---

## DTO (dto)
Пакет: `com.jwt.lab7.dto`

- **`RegisterRequest`**: `email`, `password`
- **`LoginRequest`**: `email`, `password`
- **`RefreshRequest`**: `refreshToken`
- **`AuthResponse`**: `accessToken`, `refreshToken`

---

## Репозитории (repository)
Пакет: `com.jwt.lab7.repository`

### `UserRepository`
Расширяет `MongoRepository<User, String>`.

- `Optional<User> findByEmail(String email)` — поиск пользователя по email.

### `RefreshTokenRepository`
Расширяет `MongoRepository<RefreshToken, String>`.

- `Optional<RefreshToken> findByToken(String token)` — поиск refresh токена по строке токена.
- `void deleteAllByUser(User user)` — удаление всех refresh токенов пользователя.

Принцип хранения: в сервисе используется подход **«1 активный refresh-токен на пользователя»** (перед сохранением нового удаляются старые).

---

## Сервисы (service)
Пакет: `com.jwt.lab7.service`

### `AuthService` — основной сервис авторизации
Отвечает за:

- **Регистрацию**: создание `User`, хэширование пароля, выдача пары токенов.
- **Логин**: аутентификация через `AuthenticationManager`, выдача новой пары токенов.
- **Refresh**: проверка refresh токена в базе и выдача нового access токена.
- **Хранение refresh токена**: сохранение в MongoDB, отзыв/замена предыдущих токенов пользователя.

Ключевые методы:
- `AuthResponse register(RegisterRequest request)`
- `AuthResponse login(LoginRequest request)`
- `AuthResponse refresh(String refreshToken)`

Важные проверки в refresh:
- токен существует в базе
- `revoked != true`
- `expiryDate` не истёк

### `JwtService` — сервис для JWT
Отвечает за:

- генерацию access/refresh токенов (subject = email пользователя)
- извлечение `Claims` и отдельных claim’ов
- валидацию токена (subject совпадает и токен не истёк)

Настройки TTL и ключа берутся из `application.properties` (`@Value`).

### `UserDetailsServiceImpl` — интеграция с Spring Security
Реализует `UserDetailsService`:

- `loadUserByUsername(String username)` — в этом проекте `username` = email, грузит пользователя через `UserRepository`.

---

## Безопасность (security)
Пакет: `com.jwt.lab7.security`

### `SecurityConfig`
Настройка Spring Security:

- **CSRF отключён**
- **Сессий нет**: `SessionCreationPolicy.STATELESS` (т.к. JWT)
- Доступ без авторизации:
  - `"/api/auth/**"` — `permitAll()`
- Все остальные запросы:
  - `authenticated()`
- Подключение фильтра:
  - `JwtAuthenticationFilter` добавляется **до** `UsernamePasswordAuthenticationFilter`

Бины:
- `PasswordEncoder` → `BCryptPasswordEncoder`
- `AuthenticationManager` берётся из `AuthenticationConfiguration`

### `JwtAuthenticationFilter`
Фильтр `OncePerRequestFilter`, который:

1) читает заголовок `Authorization`
2) проверяет префикс `Bearer `
3) извлекает JWT (access token)
4) достаёт email из `sub` (subject) через `JwtService`
5) если пользователь ещё не аутентифицирован в `SecurityContext`:
   - грузит `UserDetails` через `UserDetailsService`
   - валидирует токен
   - устанавливает `Authentication` в `SecurityContextHolder`

---

## Контроллеры и API (controller)
Пакет: `com.jwt.lab7.controller`

### `AuthController` (`/api/auth`)
- **POST `/api/auth/register`**
  - Вход: `RegisterRequest`
  - Выход: `AuthResponse` (access + refresh)

- **POST `/api/auth/login`**
  - Вход: `LoginRequest`
  - Выход: `AuthResponse` (access + refresh)

- **POST `/api/auth/refresh`**
  - Вход: `RefreshRequest`
  - Выход: `AuthResponse` (новый access, refresh возвращается как был в запросе)

- **GET `/api/auth/access`**
  - Пример защищённого эндпоинта: требует валидный access token (JWT).

---

## Как работает авторизация (потоки)

### Регистрация
`AuthController.register` → `AuthService.register` →
`UserRepository.save` →
`JwtService.generateAccessToken` + `JwtService.generateRefreshToken` →
`RefreshTokenRepository.deleteAllByUser` + `RefreshTokenRepository.save` →
`AuthResponse`

### Логин
`AuthController.login` → `AuthenticationManager.authenticate` →
`UserRepository.findByEmail` →
генерация токенов →
сохранение refresh токена →
`AuthResponse`

### Доступ к защищённым ресурсам
Клиент отправляет `Authorization: Bearer <accessToken>` →
`JwtAuthenticationFilter` валидирует токен и выставляет пользователя в `SecurityContext` →
контроллер получает `Authentication`/`Principal`

### Обновление access token (refresh)
`AuthController.refresh` → `AuthService.refresh` →
`RefreshTokenRepository.findByToken` →
проверки `revoked/expiryDate` →
`JwtService.generateAccessToken` →
`AuthResponse`

---

## Быстрый чек-лист запуска
- Поднять MongoDB локально (доступна на `127.0.0.1:27017`)
- Убедиться, что в `application.properties` верный `spring.data.mongodb.uri`
- Запустить приложение через `Lab7Application`

