# Запити: PostgreSQL і сторінки каталогу

Перед запуском: `docker compose up -d`.

```bash
curl 'http://localhost:8080/api/books/page?page=0&size=5&sort=title,asc'
curl 'http://localhost:8080/api/books/page?page=1&size=5&sort=price,desc'
curl 'http://localhost:8080/api/books/page?genre=Фантастика&page=0&size=10'
curl 'http://localhost:8080/api/books/1'
```
