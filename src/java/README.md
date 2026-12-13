# Система выходного контроля качества шлемов VR — версия с PostgreSQL

Программа написана на Java 11 и работает с реляционной СУБД PostgreSQL.
Сборка и запуск проверены на JDK 11.0.17, PostgreSQL 18.4 и Maven 3.9.
Зависимости в `pom.xml`: JDBC-драйвер `org.postgresql:postgresql:42.7.5` и `org.junit.jupiter:junit-jupiter:5.11.4` (для тестов).

## Подготовка базы данных

Выполните из корня репозитория (или архива КТ4):

```powershell
chcp 65001
$env:PGCLIENTENCODING = "UTF8"
psql -U postgres -h localhost -p 5432 -c "CREATE DATABASE vr_quality_control ENCODING 'UTF8';"
psql -U postgres -h localhost -p 5432 -d vr_quality_control -v ON_ERROR_STOP=1 -f db/schema.sql
psql -U postgres -h localhost -p 5432 -d vr_quality_control -v ON_ERROR_STOP=1 -f db/seed.sql
```

Для восстановления исходного состояния базы перед повторным запуском или тестами выполните `db/seed.sql` заново.

## Настройка подключения

Параметры подключения передаются через переменные окружения (пароль в коде и репозитории не хранится):

- `DB_URL` — адрес БД (по умолчанию `jdbc:postgresql://localhost:5432/vr_quality_control`);
- `DB_USER` — пользователь БД (по умолчанию `postgres`);
- `DB_PASSWORD` — пароль пользователя (обязательная переменная).

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/vr_quality_control"
$env:DB_USER = "postgres"
$env:DB_PASSWORD = "ваш_пароль"
```

## Сборка и запуск

Выполняйте команды из папки `src/java` (где лежит `pom.xml`):

```powershell
mvn compile
```

Демонстрационный сквозной прогон (регистрирует шлем `VR1-0003`, создаёт акт 5, записывает 4 проверки, закрывает акт и печатает протокол со статистикой брака):

```powershell
mvn exec:java "-Dexec.mainClass=vrqualitycontrol.Main" "-Dexec.args=demo"
```

Отдельные команды (если запускать после `demo`, команда `create-act` создаст акт 6; используйте номер, который она вывела):

```powershell
mvn exec:java "-Dexec.mainClass=vrqualitycontrol.Main" "-Dexec.args=register VR1-0004 1 P-12"
mvn exec:java "-Dexec.mainClass=vrqualitycontrol.Main" "-Dexec.args=create-act VR1-0004 2026-10-26 'Петров И. С.'"
mvn exec:java "-Dexec.mainClass=vrqualitycontrol.Main" "-Dexec.args=add-result 6 1 true"
mvn exec:java "-Dexec.mainClass=vrqualitycontrol.Main" "-Dexec.args=add-result 6 2 true"
mvn exec:java "-Dexec.mainClass=vrqualitycontrol.Main" "-Dexec.args=add-result 6 3 true"
mvn exec:java "-Dexec.mainClass=vrqualitycontrol.Main" "-Dexec.args=add-result 6 4 true"
mvn exec:java "-Dexec.mainClass=vrqualitycontrol.Main" "-Dexec.args=close-act 6"
mvn exec:java "-Dexec.mainClass=vrqualitycontrol.Main" "-Dexec.args=protocol 6"
mvn exec:java "-Dexec.mainClass=vrqualitycontrol.Main" "-Dexec.args=defects 2026-10-20 2026-10-31"
```

## Пример вывода (`demo` после `db/seed.sql`)

```text
Протокол контроля, акт 5
Шлем: VR1-0003  дата:  2026-10-25  контролер: Петров И. С.
Внешний осмотр корпуса и линз - пройден
Комплектность - пройден
Дисплеи: битые пиксели - пройден
Оптика: межзрачковое расстояние - Не пройден: Нечёткость изображения по краям
Решение: брак

Брак по моделям за 2026-10-20 - 2026-10-31:
  VR-One - 2
  VR-One Pro - 1
```

Проверка сохранения данных после перезапуска программы:

```powershell
mvn exec:java "-Dexec.mainClass=vrqualitycontrol.Main" "-Dexec.args=protocol 5"
```

## Тестирование и проверка состояния БД

Автоматизированные тесты JUnit 5 находятся в `src/java/src/test/java`. Запуск (при заданной переменной `DB_PASSWORD`):

```powershell
mvn test
```

Проверка данных напрямую в таблицах PostgreSQL (из корня проекта):

```powershell
psql -U postgres -h localhost -p 5432 -d vr_quality_control -f db/queries.sql
```