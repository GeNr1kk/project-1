# LOTR+ 0.10.4 для команды

## Проверка изменений

В Codex выберите GitHub и репозиторий GeNr1kk/project-1. Работайте в отдельной ветке codex/ и создавайте черновик pull request. Перед слиянием проверьте результат LOTR+ build в разделе Checks. Сборка запускается для pull request и при обновлении main. После добавления workflow в основную ветку доступен и ручной запуск в Actions.

GitHub Actions использует Temurin 21 и Gradle 8.14.3. Команда gradle build запускает economyTest. Артефакт lotr-without-atlas хранится один день. Он предназначен для проверки кода и ресурсов. Для игры нужна карта.

## Полная сборка на компьютере

В новой копии проекта с Java 21, Gradle 8.14.3 и Python 3 укажите путь к оригинальному JAR версии 0.10.4 или ZIP профиля этой версии. Храните оригинал вне каталога build.

~~~powershell
python tools/atlas/import_0104.py "D:\Backups\Marches-CurseForge-0.10.4.zip"
python tools/atlas/import_0104.py
gradle --no-daemon --max-workers=2 build
~~~

Если build/atlas уже существует, пропустите первую команду. Продолжайте только после подтверждения 784 файлов и сида 817933. Задача clean удаляет build вместе с картой. Результат ищите в build/libs. Проверяйте игру в отдельном профиле на копии сохранения. Не отправляйте сохранения, карту и локальные настройки в Git.

## Universal Modder

[Исходники автора](https://github.com/rehan-remade/universal-modder). Для проекта проверена версия 0.2.0, коммит a34eae75732d7fd5e7810abde188063e72829525. Плагин не требуется для сборки.

В настольном Codex с поддержкой команды plugin проверьте список источников. Добавляйте источник и плагин только при их отсутствии.

~~~powershell
codex plugin marketplace list
codex plugin marketplace add rehan-remade/universal-modder --ref a34eae75732d7fd5e7810abde188063e72829525
codex plugin add universal-modder@universal-modder
codex plugin list
~~~

Сверьте установленную версию. Ссылка в каталоге автора ведёт на Git-репозиторий, поэтому версия самого плагина может измениться. Для импорта в Business требуется право загрузки плагинов рабочей области. Используйте архив исходников проверенного коммита без локальных конфигураций и ключей.
