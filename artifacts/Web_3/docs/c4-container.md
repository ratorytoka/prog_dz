# C4. Контейнеры

~~~mermaid
flowchart TD
    shop["Интернет-магазин"]
    quality["Служба качества"]
    archive["Архив логов"]

    subgraph service ["Сервис отзывов"]
        api["API Service · Java"]
        logs["Технические логи · JSONL"]
    end

    shop -->|"Отзыв и статус"| api
    api -->|"Отзыв и подтверждение"| quality
    api -->|"Запись лога"| logs
    archive -->|"Чтение логов"| logs

    classDef default fill:#fff,stroke:#000,color:#000
    linkStyle default stroke:#000,color:#000
    style service fill:#fff,stroke:#000,color:#000
~~~

API Service хранит очередь и статусы в памяти. Магазин и служба качества обмениваются с ним JSON по HTTP(S). Служба качества подтверждает получение по ID отзыва.
