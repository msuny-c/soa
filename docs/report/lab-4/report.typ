#import "../common/title.typ": titlepage

#set page(margin: 1.8cm)
#set text(size: 11pt, region: "RU", lang: "RU")
#set par(justify: true, leading: 0.65em)
#show link: set text(fill: blue)

#titlepage(
  lab_no: 4,
  subject: "сервис-ориентированная архитектура",
  variant: "67226",
  student: "Кортыш Константин\nБайрамгулов Мунир",
  teacher: "Цопа Евгений Алексеевич",
)

= Задание

Перевести вызываемый сервис из лабораторной работы № 3 на SOAP и развернуть
его на сервере приложений. Интегрировать SOAP-сервис с существующим
HR Service через Mule ESB. Обеспечить доступ сайта к SOAP через дополнительную
REST-прослойку с прежним API. Для выполнения и защиты используется локальный стенд.

= Диаграмма развёртывания

#figure(
  image("deployment.svg", height: 15cm, fit: "contain"),
  caption: [Маршруты запросов сайта и HR Service],
)

#pagebreak()

= Реализация

== Worker Collection Service

Два экземпляра Payara 7 разворачивают один WAR Worker. Оба экземпляра
регистрируются в Eureka под именем `worker-service`. Контракт WSDL 1.1 и
схема XSD определяют восемь операций SOAP 1.1 с привязкой document/literal.
Плагин Metro генерирует интерфейс и типы сообщений для Worker и REST-прослойки.

Worker выполняет проверку полей, разбирает фильтры и сортировку, применяет
пагинацию и хранит коллекцию в PostgreSQL. Отсутствие работника, конфликт
уникальности и ошибки валидации возвращаются как типизированный SOAP Fault.
Он содержит код, текст сообщения и детали по полям.

== REST-прослойка и Mule ESB

Отдельный WAR `worker-rest-adapter` разворачивается на Payara 7. Прослойка
принимает запросы сайта и HR на маршрутах `/api/v1/workers`, вызывает Worker
через SOAP-клиент, сгенерированный из WSDL, и формирует JSON по OpenAPI.
При создании работника она также формирует заголовок `Location`, а при
ошибке переводит типизированный SOAP Fault в соответствующий статус HTTP.

Mule Kernel 4.12 передаёт XML, заголовок `SOAPAction` и код ответа, в том
числе HTTP 500 с телом SOAP Fault. Zuul загружает маршруты из Spring Cloud
Config, направляет `/api/v1` в REST-прослойку и принимает от Mule SOAP на
маршруте `/worker-soap`. Ribbon выбирает экземпляр Worker по реестру Eureka.
Сайт обращается к Zuul через nginx, HR использует `http://gateway:8080/api/v1`.

HR Service выполняет индексацию в двух экземплярах Payara 7 за HAProxy.
Удалённый интерфейс EJB, REST API и адрес Worker в конфигурации HR взяты
из ЛР3. Сайт обращается к обоим REST API через nginx.

== Интерфейсы стенда

#table(
  columns: (auto, 1fr),
  inset: 6pt,
  [*Интерфейс*], [*Адрес*],
  [Сайт], [`https://localhost:24081/`],
  [Worker REST], [`https://localhost:24081/api/v1/workers`],
  [HR REST], [`https://localhost:24181/hr`],
  [Worker WSDL], [`https://localhost:24281/worker-soap/Workers?wsdl`],
  [Eureka], [`http://localhost:28761/`],
)

#pagebreak()

= Проверка

Для запуска из корня репозитория выполняется команда
`docker compose up -d --build --remove-orphans --wait --wait-timeout 240`.

Сквозной сценарий проверяет WSDL и XSD, типизированный SOAP Fault, все восемь
маршрутов REST, повторяющиеся фильтры с кириллицей, разбор JSON и индексацию
через HR. Реестр Eureka показывает два экземпляра `WORKER-SERVICE`.

Прямой SOAP-запрос к Worker получает среднюю зарплату и размер коллекции.

```xml
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/"
            xmlns:w="urn:itmo:soa:workers:v1">
  <s:Body>
    <w:averageSalaryRequest/>
  </s:Body>
</s:Envelope>
```

REST-вызов `GET /api/v1/workers/salary/average` возвращает для пустой
коллекции JSON `{"average":null,"count":0}`. Во время проверки индексации
через HR зарплата работника увеличивается с 90 000 до 99 000, затем до
108 900 после индексации организации.

При остановке Mule прямой SOAP-интерфейс остаётся доступен через Payara.
REST-прослойка возвращает ошибку вызова до восстановления соединения с Mule.

= Вывод

Два экземпляра Worker Collection Service развёрнуты как SOAP-сервис на Payara 7.
REST-прослойка и Mule связывают сайт и HR Service с Worker. Zuul маршрутизирует
запросы, Ribbon балансирует SOAP-вызовы, Eureka хранит реестр экземпляров,
Spring Cloud Config хранит конфигурацию маршрутов.

#link("https://github.com/msuny-c/soa")[Репозиторий проекта]
