# Команды проекта finesse-races-1-20-x

Все команды запускать из корня мода (там, где лежит gradlew).
В PowerShell: `.\gradlew`, в IDEA Terminal то же самое.

## Запуск игры
| Команда | Что делает |
|---|---|
| `.\gradlew runClient` | Запуск Minecraft-клиента с модом (основной способ тестирования) |
| `.\gradlew runServer` | Запуск выделенного сервера (No GUI) |
| `.\gradlew runGameTestServer` | Запуск GameTest-сервера для автотестов |
| `.\gradlew runData` | Генерация данных (например рецепты) в `src/generated/resources` |

## Сборка
| Команда | Что делает |
|---|---|
| `.\gradlew build` | Полная сборка, jar появится в `build/libs` |
| `.\gradlew clean` | Удалить папку `build` |
| `.\gradlew clean build` | Чистая пересборка с нуля |
| `.\gradlew :remedy-core-1-20-x:build` | Собрать только ядро |

## Диагностика
| Команда | Что делает |
|---|---|
| `.\gradlew --refresh-dependencies` | Перепроверить зависимости, игнорируя кэш |
| `.\gradlew :remedy-core-1-20-x:dependencies --configuration compileClasspath` | Показать, как разрешаются зависимости ядра |
| `.\gradlew dependencies` | Дерево зависимостей основного мода |
| `.\gradlew tasks` | Список всех доступных задач |
| `.\gradlew --stop` | Остановить фоновые Gradle-демоны (помогает при зависаниях) |

## Подготовка IDE
| Команда | Что делает |
|---|---|
| `.\gradlew genIntellijRuns` | Пересоздать конфигурации запуска для IDEA |
| `.\gradlew --stacktrace <задача>` | Любая задача с подробным текстом ошибки |