FROM mysql:8.4
COPY agriBazaar-backend/manual-migrations/000-fresh-schema.sql /docker-entrypoint-initdb.d/000-schema.sql
EXPOSE 3306
