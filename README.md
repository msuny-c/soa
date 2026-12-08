# Сервис-ориентированная архитектура · ЛР4

Два экземпляра Worker Collection Service публикуют SOAP 1.1 на Payara 7 и
регистрируются в Eureka под именем `worker-service`. Сайт и HR вызывают
прежний REST API через Zuul. Прослойка `worker-rest-adapter` преобразует
запросы в SOAP, Mule отправляет их через Zuul, а Ribbon выбирает экземпляр
Worker из Eureka. Zuul получает маршруты из Spring Cloud Config.
PostgreSQL хранит коллекцию работников. HR выполняется в двух экземплярах
Payara за HAProxy. Исходники фронтенда находятся в `site/`.

Для сборки сайта из IDE скопируйте `site/.env.example` в `site/.env.local`.

## Запуск ЛР4

```bash
docker compose up -d --build --remove-orphans --wait --wait-timeout 240
```

| Интерфейс | Адрес |
|---|---|
| Сайт | `https://localhost:24081/` |
| Worker REST | `https://localhost:24081/api/v1/workers` |
| HR REST | `https://localhost:24181/hr` |
| Worker WSDL | `https://localhost:24281/worker-soap/Workers?wsdl` |
| Eureka | `http://localhost:28761/` |
| Конфигурация Zuul | `http://localhost:28888/api-gateway/default` |
| Статистика HAProxy | `http://localhost:24183/stats` |

Сайт в Docker обращается к обоим REST API через nginx на порту 24081.
Для локального открытия сайта примите в браузере самоподписанный сертификат.
Сборка загружает дистрибутив Mule Kernel и зависимости.
На Apple Silicon Docker запускает контейнер Mule через эмуляцию amd64.

### Доступ с другого компьютера через Tuna

После запуска ЛР4 откройте туннель к nginx в отдельном терминале.
Worker REST доступен по `/api/v1`, а запросы на `/hr` идут через HAProxy.

```bash
tuna http https://localhost:24081 --https-redirect --basic-auth='demo:<ПАРОЛЬ>'
```

Замените `<ПАРОЛЬ>` своим паролем и передайте получателю HTTPS-адрес из
вывода Tuna и данные для входа. Пока ссылка нужна, держите Docker Compose
и Tuna запущенными. [Документация Tuna](https://tuna.am/docs/tunnels/http/)

## Проверка ЛР4

```bash
make docs/report/lab-4/report.pdf
```

Для демонстрации маршрута остановите Mule командой
`docker compose stop mule`. Прямой SOAP-интерфейс Worker продолжит
отвечать, а REST-прослойка вернёт ошибку вызова. Запустите Mule через
`docker compose start mule` и снова откройте адрес Worker REST.

На странице Eureka видны два экземпляра `WORKER-SERVICE`. Остановите второй
командой `docker compose stop worker2`, дождитесь обновления реестра и снова
вызовите Worker REST. Ribbon направит запрос в первый экземпляр. Верните
вторую реплику командой `docker compose start worker2`.

[Задание ЛР4](docs/tasks/lab-4.md) · [Отчёт ЛР4](docs/report/lab-4/report.pdf) ·
[WSDL](services/worker-soap-contract/src/main/resources/wsdl/workers.wsdl)

---

## Предыдущие работы · ЛР1 и ЛР2

Команды в этом разделе относятся к ветке `lab-2`.

Вариант 67208. ЛР1 — OpenAPI-спецификации и Swagger UI, ЛР2 — сервисы и клиент.

```
openapi/              спецификации; swagger-ui/ — документация
services/
  worker-service/     Spring MVC, Spring Data JPA, PostgreSQL
  hr-service/         JAX-RS, MicroProfile Rest Client
  site/               клиент: React, Ant Design; API-клиент генерируется из openapi/
docker/, compose.yaml запуск в Docker
.github/              CI и скрипты деплоя на helios
docs/                 задания и отчёты (make docs)
```

| Приложение | Адрес |
|---|---|
| worker-service | `https://localhost:24081/api/v1/workers` |
| site | `https://localhost:24081/` |
| hr-service | `https://localhost:24181/hr` |

Только HTTPS с самоподписанными сертификатами. В браузере их нужно принять один раз.

## Docker

```bash
docker compose up -d --build
```

Сборка проекта идёт внутри образа. `docker compose down -v` удаляет и данные БД.

## Сборка

JDK 17–21, Maven 3.9.

```bash
VITE_WORKER_API=https://localhost:24081/api/v1 VITE_HR_API=https://localhost:24181/hr \
mvn clean package -DskipTests
```

Тесты: `mvn -pl services/worker-service,services/hr-service test`.

## helios

1. `cp .github/scripts/env.example .github/scripts/.env` и заполнить.
2. `./.github/scripts/deploy.sh --setup` — первый раз: загружает на helios Payara и драйвер PostgreSQL, создаёт домены; дальше без `--setup`.
3. Туннель: `ssh -p 2222 -L 24081:localhost:24081 -L 24181:localhost:24181 s123456@se.ifmo.ru`.

На helios должна быть Java 17 или 21. Пароль БД берётся из `~/.pgpass` на helios и хранится в домене Payara как алиас.

### GitHub Actions

- `build` — сборка и тесты на каждый push и pull request.
- `deploy-docs` — Swagger UI на helios при push в `main`.
- `deploy-services` — сервисы и клиент на helios, только вручную (Actions → Run workflow). Галочка «Создать и настроить домены» — для первого деплоя.

Для `deploy-services` в настройках репозитория нужны:

- variables: `HELIOS_HOST`, `HELIOS_PORT`, `WORKER_PORTBASE`, `HR_PORTBASE`, `PUBLIC_HOST` (`localhost` для доступа через туннель или `helios.cs.ifmo.ru`);
- secrets: `HELIOS_USER`, `HELIOS_PASSWORD`, `PAYARA_ADMIN_PASSWORD`.

## Swagger UI

```bash
./openapi/swagger-ui/build.sh && cd openapi/swagger-ui/dist && npx serve
```

## Проверка

```bash
curl -k 'https://localhost:24081/api/v1/workers?sort=-salary,name&filter=salary%5Bgte%5D%3D1000'
curl -k -X POST https://localhost:24181/hr/index/1/1.1
```
