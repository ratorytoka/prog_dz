# C4. Компоненты API Service

~~~mermaid
flowchart TD
    http["HTTP-контроллер"]
    timer["Планировщик"]
    accept["Приём отзыва"]
    send["Доставка"]
    queue["Очередь в памяти"]
    quality["Клиент службы качества"]
    log["Логгер"]

    http -->|"Отзыв"| accept
    timer -->|"Запуск"| send
    accept -->|"Добавляет"| queue
    send -->|"Берёт и меняет статус"| queue
    send -->|"Отправляет"| quality
    accept -->|"Пишет приём"| log
    send -->|"Пишет доставку"| log

    classDef default fill:#fff,stroke:#000,color:#000
    linkStyle default stroke:#000,color:#000
~~~

Контроллер принимает отзыв и возвращает его статус. Планировщик запускает доставку критических отзывов. Клиент получает подтверждение по ID. После подтверждения сценарий меняет статус на delivered. Логгер пишет время, событие и ID.
