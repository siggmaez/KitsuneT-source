package cat.narezany.kitsunet;

import java.util.HashMap;
import java.util.Map;

/**
 * The words of the interface that were written in Russian where they are used.
 *
 * Most of what the mod says is in {@link Text}, in three languages. A good
 * deal of what arrived with 2.0 was not: it was Russian, typed straight into
 * the screen that shows it, so a phone set to English or Ukrainian got a
 * settings screen in two languages at once. Those words are looked up here by
 * the Russian they were written in, which is what the code still holds --
 * `Local.of("Назад")` -- and which is what comes back when the phone is
 * Russian, or when nobody has translated a line yet.
 */
final class Local {

    private Local() {}

    /** Russian -> Ukrainian, English. */
    private static final Map<String, String[]> BOOK = new HashMap<String, String[]>();

    static String of(String russian) {
        int language = Text.language3();
        if (language == 0 || russian == null) return russian;
        String[] said = BOOK.get(russian);
        return said == null ? russian : said[language - 1];
    }

    private static void add(String russian, String ukrainian, String english) {
        BOOK.put(russian, new String[] {ukrainian, english});
    }

    static {
        add("Коротко: 1.2K", "Коротко: 1.2K", "Short: 1.2K");
        add("Точнее: 1.23K", "Точніше: 1.23K", "Finer: 1.23K");
        add("Целиком: 1 234", "Повністю: 1 234", "In full: 1 234");
        add("Обычная", "Звичайна", "Usual");
        add("Вглубь", "Вглиб", "Into the depth");
        add("Приближение", "Наближення", "Zoom");
        add("Растворение", "Розчинення", "Fade");
        add("Ритм", "Ритм", "Rhythm");
        add("Слабая", "Слабка", "Light");
        add("Средняя", "Середня", "Medium");
        add("Сильная", "Сильна", "Strong");
        add("Как появляются буквы", "Як з'являються літери", "How letters arrive");
        add("Падают сверху", "Падають згори", "Drop from above");
        add("Вырастают", "Виростають", "Grow");
        add("Длительность, мс", "Тривалість, мс", "Duration, ms");
        add("Поворот", "Поворот", "Turn");
        add("Из размытия", "З розмиття", "Out of a blur");
        add("Насколько размыто", "Наскільки розмито", "How blurred");
        add("Характер движения", "Характер руху", "Kind of motion");
        add("Плавный", "Плавний", "Smooth");
        add("Ровный", "Рівний", "Even");
        add("С торможением", "З гальмуванням", "Slowing");
        add("Чуть дальше и назад", "Трохи далі й назад", "Overshoot");
        add("Пружинистый", "Пружний", "Springy");
        add("Прыгучий", "Стрибучий", "Bouncy");
        add("Цвет и свечение", "Колір і світіння", "Colour and glow");
        add("Свежие буквы светятся", "Свіжі літери світяться", "New letters glow");
        add("Цвет свечения", "Колір світіння", "Glow colour");
        add("Радуга", "Веселка", "Rainbow");
        add("Розовый", "Рожевий", "Pink");
        add("Бирюзовый", "Бірюзовий", "Teal");
        add("Как выделение", "Як виділення", "Like the selection");
        add("Золотой", "Золотий", "Gold");
        add("Белый", "Білий", "White");
        add("Зелёный", "Зелений", "Green");
        add("Фиолетовый", "Фіолетовий", "Violet");
        add("Текст градиентом", "Текст градієнтом", "Gradient text");
        add("Свой курсор", "Власний курсор", "Own cursor");
        add("Плавно переезжает", "Плавно переїжджає", "Glides");
        add("Тянется в движении", "Тягнеться в русі", "Stretches while moving");
        add("Быстрота курсора", "Швидкість курсора", "Cursor speed");
        add("Мигает мягко", "Блимає м'яко", "Soft blinking");
        add("Стирание", "Стирання", "Erasing");
        add("Буква тает", "Літера тане", "The letter fades");
        add("Разлетается на частицы", "Розлітається на частинки", "Breaks into particles");
        add("Вид частиц", "Вигляд частинок", "Kind of particles");
        add("Искры", "Іскри", "Sparks");
        add("Снег", "Сніг", "Snow");
        add("Лепестки", "Пелюстки", "Petals");
        add("Сама буква", "Сама літера", "The letter");
        add("Буква падает", "Літера падає", "Falling letter");
        add("Песок", "Пісок", "Sand");
        add("Дым", "Дим", "Smoke");
        add("Пузыри", "Бульбашки", "Bubbles");
        add("Чёрточки", "Рисочки", "Streaks");
        add("Цвет частиц", "Колір частинок", "Particle colour");
        add("Розовый с бирюзой", "Рожевий з бірюзою", "Pink and teal");
        add("Фиолетовый с синим", "Фіолетовий з синім", "Violet and blue");
        add("Пламя", "Полум'я", "Flame");
        add("Все цвета", "Усі кольори", "All colours");
        add("Как буквы", "Як літери", "Like the letters");
        add("Частиц на букву", "Частинок на літеру", "Particles a letter");
        add("Вибрация", "Вібрація", "Vibration");
        add("Отправка", "Надсилання", "Sending");
        add("Эффект при очистке поля", "Ефект при очищенні поля", "Effect when the field empties");
        add("Как разлетается", "Як розлітається", "How it flies");
        add("Фонтан", "Фонтан", "Fountain");
        add("Вверх", "Вгору", "Upwards");
        add("Взрыв", "Вибух", "Burst");
        add("Вихрь", "Вихор", "Whirl");
        add("Комета", "Комета", "Comet");
        add("Салют", "Салют", "Firework");
        add("Дождь", "Дощ", "Rain");
        add("Чем становятся буквы", "Чим стають літери", "What letters become");
        add("Точки", "Крапки", "Dots");
        add("Остаются буквами", "Лишаються літерами", "Stay letters");
        add("Сердца", "Серця", "Hearts");
        add("Конфетти", "Конфеті", "Confetti");
        add("Снежинки", "Сніжинки", "Snowflakes");
        add("Сколько частиц", "Скільки частинок", "How many particles");
        add("Быстрота", "Швидкість", "Speed");
        add("Закручивание", "Закручування", "Twist");
        add("В какую сторону", "В який бік", "Which way");
        add("По часовой стрелке", "За годинниковою", "Clockwise");
        add("Против стрелки", "Проти годинникової", "Anticlockwise");
        add("По-разному", "По-різному", "Either");
        add("Создатель MargyT. KitsuneT изменён и выпускается не им", "Творець MargyT. KitsuneT змінений і випускається не ним", "Creator of MargyT. KitsuneT is modified and not released by them");
        add("Создатель MargyT", "Творець MargyT", "Creator of MargyT");
        add("Программист", "Програміст", "Programmer");
        add("Отпечаток или пароль телефона", "Відбиток або пароль телефону", "Fingerprint or phone password");
        add("Свой код из 4 цифр", "Свій код із 4 цифр", "My own 4-digit code");
        add("Сначала поставьте на телефоне блокировку экрана или выберите свой код.", "Спочатку увімкніть блокування екрана або виберіть свій код.", "Set a screen lock on the phone first, or choose your own code.");
        add("Придумайте код", "Придумайте код", "Choose a code");
        add("Повторите код", "Повторіть код", "Repeat the code");
        add("Коды не совпали, попробуйте ещё раз.", "Коди не збіглися, спробуйте ще раз.", "The codes differ, try again.");
        add("Введите код", "Введіть код", "Enter the code");
        add("Заблокировано", "Заблоковано", "Locked");
        add("Подождите немного и попробуйте снова.", "Зачекайте трохи й спробуйте знову.", "Wait a little and try again.");
        add("Слишком много попыток. Подождите 30 секунд.", "Забагато спроб. Зачекайте 30 секунд.", "Too many tries. Wait 30 seconds.");
        add("Шрифты пока недоступны", "Шрифти поки недоступні", "Fonts are not available yet");
        add("Файл обновления повреждён. Скачайте его ещё раз.", "Файл оновлення пошкоджений. Завантажте його ще раз.", "The update file is damaged. Download it again.");
        add("Это обновление другого приложения.", "Це оновлення іншого застосунку.", "That update is for another app.");
        add("Обновление старее того, что установлено.", "Оновлення старіше за встановлене.", "The update is older than what is installed.");
        add("Этой версии нужен более новый Android.", "Цій версії потрібен новіший Android.", "This version needs a newer Android.");
        add("Обновление подписано другим ключом. Поверх текущей версии оно не встанет.", "Оновлення підписане іншим ключем. Поверх поточної версії воно не стане.", "The update is signed with another key and cannot go over this one.");
        add("Неподвижный", "Нерухомий", "Still");
        add("Перелив", "Перелив", "Flow");
        add("Пульс", "Пульс", "Pulse");
        add("Волна", "Хвиля", "Wave");
        add("Выбрано", "Обрано", "Chosen");
        add("ваш ник", "ваш нік", "your name");
        add("Все функции", "Усі функції", "All functions");
        add("Все функции мода", "Усі функції мода", "Everything the mod does");
        add("Градиент ника, редактор интерфейса, флаги", "Градієнт ніка, редактор інтерфейсу, прапорці", "Name gradient, interface editor, flags");
        add("Флаги TikTok", "Прапорці TikTok", "TikTok flags");
        add("Все разделы", "Усі розділи", "All sections");
        add("Твоя кастомизация TikTok", "Твоя кастомізація TikTok", "Your TikTok, your way");
        add("Версия мода", "Версія мода", "Mod version");
        add("Есть обновление", "Є оновлення", "Update available");
        add("Актуальная версия", "Актуальна версія", "Up to date");
        add("Сбросить настройки?", "Скинути налаштування?", "Reset settings?");
        add("Все ваши настройки будут сброшены на значения по умолчанию.", "Усі ваші налаштування буде скинуто до типових значень.", "All your settings will go back to their defaults.");
        add("Сбросить настройки", "Скинути налаштування", "Reset settings");
        add("Основные настройки", "Основні налаштування", "Main settings");
        add("Темы, дизайн и стиль", "Теми, дизайн і стиль", "Themes, design and style");
        add("Интерфейс", "Інтерфейс", "Interface");
        add("Изменение интерфейса", "Зміна інтерфейсу", "Change the interface");
        add("Производительность", "Продуктивність", "Performance");
        add("Больше FPS и плавности", "Більше FPS і плавності", "More FPS and smoothness");
        add("Настройка уведомлений", "Налаштування сповіщень", "Notification settings");
        add("Дополнительные функции", "Додаткові функції", "More features");
        add("Модули", "Модулі", "Modules");
        add("Включение и настройка модулей", "Увімкнення та налаштування модулів", "Enable and set up modules");
        add("Экспериментальные функции", "Експериментальні функції", "Experimental features");
        add("Попробуй новые возможности", "Спробуй нові можливості", "Try new things");
        add("Конфиденциальность", "Конфіденційність", "Privacy");
        add("Управление данными и разрешениями", "Керування даними та дозволами", "Data and permissions");
        add("О моде", "Про мод", "About the mod");
        add("Полезная информация и ссылки", "Корисна інформація та посилання", "Useful information and links");
        add("Ещё разделы", "Ще розділи", "More sections");
        add("Смотреть вместе", "Дивитися разом", "Watch together");
        add("Подписчики", "Підписники", "Followers");
        add("Активность", "Активність", "Activity");
        add("Система", "Система", "System");
        add("Монетизация", "Монетизація", "Monetization");
        add("Новый чат", "Новий чат", "New chat");
        add("Чаты", "Чати", "Chats");
        add("Откройте входящие ещё раз", "Відкрийте вхідні ще раз", "Reopen your inbox");
        add("Настройки комментариев", "Налаштування коментарів", "Comment settings");
        add("Формат чисел", "Формат чисел", "Number format");
        add("Как в TikTok (1,2 тыс.)", "Як у TikTok (1,2 тис.)", "TikTok default (1.2K)");
        add("Полностью (1 234)", "Повністю (1 234)", "Full (1,234)");
        add("Полностью до миллиона", "Повністю до мільйона", "Full under one million");
        add("Лайк комментария двойным тапом", "Подвійний дотик, щоб уподобати коментар", "Double-tap to like comments");
        add("Результаты опросов без голосования", "Результати опитувань без голосування", "Poll results without voting");
        add("Выключи, чтобы проголосовать в комментариях.", "Вимкни, щоб проголосувати в коментарях.", "Turn off to vote in comments.");
        add("Пункт «Прочитать всё» во входящих", "Пункт «Прочитати все» у вхідних", "Show Mark all as read in Inbox");
        add("Прочитать всё", "Прочитати все", "Mark all as read");
        add("Прочитать все сообщения и активность", "Позначити всі повідомлення й активність як прочитані", "Mark all messages and activity as read");
        add("Сначала войдите в аккаунт TikTok", "Спочатку увійдіть в акаунт TikTok", "Sign in to TikTok first");
        add("Отмечаю сообщения и активность прочитанными…", "Позначаю повідомлення й активність як прочитані…", "Marking messages and activity as read…");
        add("Сообщения и активность отмечены прочитанными", "Повідомлення й активність позначено як прочитані", "Messages and activity marked as read");
        add("Сообщения прочитаны. Активность прочитать не удалось — повторите.", "Повідомлення прочитано. Не вдалося прочитати активність. Спробуйте ще раз.", "Messages marked as read. Couldn't mark activity as read. Try again.");
        add("Активность прочитана. Часть сообщений пока остаётся непрочитанной.", "Активність прочитано. Деякі повідомлення залишилися непрочитаними.", "Activity marked as read. Some messages are still unread.");
        add("Не удалось прочитать сообщения и активность. Повторите; подробности в журнале мода.", "Не вдалося прочитати повідомлення й активність. Спробуйте ще раз. Подробиці в журналі мода.", "Couldn't mark messages and activity as read. Try again. See the mod log for details.");
        add("Защита входа", "Захист входу", "App lock");
        add("Защита входа в TikTok", "Захист входу в TikTok", "Lock TikTok");
        add("Защита переписок", "Захист листування", "Lock chats");
        add("Способ разблокировки", "Спосіб розблокування", "Unlock method");
        add("Отпечаток или блокировка телефона", "Відбиток або блокування телефона", "Fingerprint or phone lock");
        add("Код из 4 цифр", "Код із 4 цифр", "4-digit PIN");
        add("Сменить код", "Змінити код", "Change PIN");
        add("Нужен Android 9 или новее", "Потрібен Android 9 або новіший", "Requires Android 9 or later");
        add("Поставь блокировку экрана в телефоне или выбери вход по коду", "Увімкни блокування екрана або вибери вхід за кодом", "Set up a phone screen lock or choose PIN unlock");
        add("Для этого способа нужна блокировка экрана на Android 9 или новее", "Для цього способу потрібне блокування екрана на Android 9 або новішому", "This method requires a screen lock on Android 9 or later");
        add("Придумай код из 4 цифр", "Придумай код із 4 цифр", "Choose a 4-digit PIN");
        add("Повтори код", "Повтори код", "Re-enter the PIN");
        add("Код сохранён", "Код збережено", "PIN saved");
        add("Коды не совпали, ещё раз", "Коди не збігаються. Спробуй ще раз", "PINs didn't match. Try again");
        add("Код сброшен: вход снова по блокировке телефона", "Код скинуто. Вхід знову через блокування телефона", "PIN reset. Use your phone lock to unlock.");
        add("На телефоне нет блокировки: код можно сбросить только очисткой данных TikTok", "На телефоні немає блокування. Код можна скинути лише очищенням даних TikTok", "Your phone has no screen lock. Resetting the PIN requires clearing TikTok data.");
        add("TikTok заблокирован", "TikTok заблоковано", "TikTok is locked");
        add("Переписки", "Листування", "Chats");
        add("Переписки скрыты", "Листування приховано", "Chats are locked");
        add("Переписки открыты", "Листування відкрито", "Chats unlocked");
        add("Введи код", "Введи код", "Enter your PIN");
        add("Неверный код", "Неправильний код", "Incorrect PIN");
        add("Слишком много попыток. Подожди", "Забагато спроб. Зачекай", "Too many attempts. Wait");
        add("Забыл код", "Забув код", "Forgot PIN");
        add("Разблокировать", "Розблокувати", "Unlock");
        add("Стереть", "Стерти", "Delete");
        add("Выйти", "Вийти", "Exit");
        add("С возвращением", "З поверненням", "Welcome back");
        add("Изменить", "Редагувати", "Edit");
        add("Поделиться", "Поділитися", "Share");
        add("нажми на имя · зажми, чтобы открыть ссылку", "натисни на ім’я · утримуй, щоб відкрити посилання", "tap a name · hold to open the link");
        add("Мои значки", "Мої значки", "My badges");
        add("Получить", "Отримати", "Get");
        add("Уже у тебя", "Вже в тебе", "Already yours");
        add("Поддержать разработку KitsuneT. Вместе со значком даётся золотая рамка на аватарку и градиент ника.", "Підтримати розробку KitsuneT. Разом зі значком дається золота рамка на аватарку й градієнт ніка.", "Support the making of KitsuneT. The badge comes with a golden frame for your avatar and a gradient nick.");
        add("Поддержать", "Підтримати", "Support");
        add("Сейчас у тебя монет: ", "Зараз у тебе монет: ", "Your coins now: ");
        add("Накопить 75 000 монет в Деп калькуляторе и купить на них значок.", "Накопичити 75 000 монет у Деп калькуляторі й купити за них значок.", "Save up 75,000 coins in the Dep Calculator and buy the badge with them.");
        add("Открыть калькулятор", "Відкрити калькулятор", "Open the calculator");
        add("Зарегистрироваться в Kitsune Chat, худшей соцсети на свете, и заработать там 30 💎 за посты. Потом взять код в настройках аккаунта Kitsune Chat и ввести его здесь. Только для личных аккаунтов, не каналов и не ботов.", "Зареєструватися в Kitsune Chat, найгіршій соцмережі на світі, і заробити там 30 💎 за пости. Потім узяти код у налаштуваннях акаунта Kitsune Chat і ввести його тут. Лише для особистих акаунтів, не каналів і не ботів.", "Sign up to Kitsune Chat, the worst social network in the world, and earn 30 💎 there with your posts. Then take the code from your Kitsune Chat account settings and type it in here. Personal accounts only, not channels or bots.");
        add("Ввести код", "Ввести код", "Enter the code");
        add("Открыть Kitsune Chat", "Відкрити Kitsune Chat", "Open Kitsune Chat");
        add("Код из Kitsune Chat", "Код із Kitsune Chat", "The code from Kitsune Chat");
        add("Его показывает Kitsune Chat в настройках, в разделе «Аккаунт»: «Привязать KitsuneT». Код живёт 15 минут.", "Його показує Kitsune Chat у налаштуваннях, у розділі «Акаунт»: «Прив'язати KitsuneT». Код живе 15 хвилин.", "Kitsune Chat shows it in its settings, under Account: Link KitsuneT. A code lasts 15 minutes.");
        add("Получить значок", "Отримати значок", "Get the badge");
        add("В коде 6 букв и цифр", "У коді 6 літер і цифр", "The code is 6 letters and digits");
        add("Значок «Выжил в Kitsune Chat» твой", "Значок «Вижив у Kitsune Chat» твій", "The Survived Kitsune Chat badge is yours");
        add("Не получилось, попробуй ещё раз", "Не вийшло, спробуй ще раз", "That didn't work, try again");
        add("Ссылки в комментариях", "Посилання в коментарях", "Links in comments");
        add("Адреса в комментариях становятся голубыми, и по ним можно нажать.", "Адреси в коментарях стають блакитними, і на них можна натиснути.", "Addresses in comments turn blue, and you can tap them.");
        add("Нечем открыть ссылку", "Немає чим відкрити посилання", "Nothing can open this link");
        add("Подключить MargyCode?", "Підключити MargyCode?", "Connect MargyCode?");
        add("Агент MargyCode сможет ставить плагины в TikTok, смотреть экраны, нажимать и читать журнал, чтобы писать плагины за тебя.\n\nПлагин работает внутри TikTok со всеми его правами, в том числе с твоим аккаунтом, поэтому подключай, только если доверяешь модели, с которой работаешь. Отключить можно в настройках мода, в разделе «Плагины».", "Агент MargyCode зможе ставити плагіни в TikTok, дивитися екрани, натискати й читати журнал, щоб писати плагіни за тебе.\n\nПлагін працює всередині TikTok з усіма його правами, зокрема з твоїм акаунтом, тому підключай, лише якщо довіряєш моделі, з якою працюєш. Вимкнути можна в налаштуваннях мода, у розділі «Плагіни».", "MargyCode's agent will be able to install plugins in TikTok, look at screens, tap and read the log, to write plugins for you.\n\nA plugin runs inside TikTok with all its rights, your account included, so connect only if you trust the model you work with. You can disconnect in the mod's settings, under Plugins.");
        add("Подключить", "Підключити", "Connect");
        add("MargyCode подключён", "MargyCode підключено", "MargyCode is connected");
        add("Его агент пишет и ставит плагины. Нажми, чтобы отключить", "Його агент пише й ставить плагіни. Натисни, щоб вимкнути", "Its agent writes and installs plugins. Tap to disconnect");
        add("Писать плагины через ИИ", "Писати плагіни через ШІ", "Write plugins with AI");
        add("Установи MargyCode и подключи KitsuneT в его настройках. Агент сам напишет плагин и проверит его прямо на телефоне", "Встанови MargyCode і підключи KitsuneT у його налаштуваннях. Агент сам напише плагін і перевірить його прямо на телефоні", "Install MargyCode and connect KitsuneT in its settings. The agent writes the plugin and tests it right on the phone");
        add("MargyCode не установлен, он есть в KitsuStore", "MargyCode не встановлено, він є в KitsuStore", "MargyCode isn't installed. It's in KitsuStore");
        add("Рамки аватарки", "Рамки аватарки", "Avatar frames");
        add("Рамка вокруг аватарки, её видят все с модом", "Рамка навколо аватарки, її бачать усі з модом", "A frame round your avatar, for everyone with the mod");
        add("Точки на экране, чтобы не тошнило в дороге", "Крапки на екрані, щоб не нудило в дорозі", "Dots on the screen so you don't get sick on the road");
        add("Пока рамок нет. Рамка приходит вместе со значком: золотая за значок поддержавшего.", "Поки рамок немає. Рамка приходить разом зі значком: золота за значок того, хто підтримав.", "No frames yet. A frame comes with a badge: the golden one with the supporter badge.");
        add("Рамка одна: включишь другую, эта снимется. Её видят все, у кого KitsuneT 2.2.1 или новее.", "Рамка одна: увімкнеш іншу, ця зніметься. Її бачать усі, у кого KitsuneT 2.2.1 або новіший.", "One frame at a time: turn on another and this one comes off. Everyone with KitsuneT 2.2.1 or later sees it.");
        add("Сохранять удалённые сообщения", "Зберігати видалені повідомлення", "Keep deleted messages");
        add("Если собеседник удалит сообщение, у тебя оно останется, только станет полупрозрачным. Только те, что успели дойти до телефона.", "Якщо співрозмовник видалить повідомлення, у тебе воно залишиться, тільки стане напівпрозорим. Лише ті, що встигли дійти до телефона.", "If someone deletes a message, you keep it, just see-through. Only those that reached the phone first.");
        add("Защита от укачивания", "Захист від заколисування", "Motion sickness protection");
        add("Точки по краям экрана двигаются вместе с машиной, как на iPhone. Глазам становится понятно, что ты едешь, и меньше укачивает. Когда телефон не двигается, точки исчезают.", "Крапки по краях екрана рухаються разом з машиною, як на iPhone. Очам стає зрозуміло, що ти їдеш, і менше заколисує. Коли телефон не рухається, крапки зникають.", "Dots on the screen's edges move with the car, as on an iPhone. Your eyes can tell you're moving, and it makes you less sick. When the phone is still, they go.");
        add("Записывать подвисания", "Записувати підвисання", "Record stutters");
        add("Нужно, только если присылаешь отчёт о лагах. Пока включено, немного тратит батарею.", "Потрібно, лише якщо надсилаєш звіт про лаги. Поки ввімкнено, трохи витрачає батарею.", "Only needed when you send a lag report. While on, it costs a little battery.");
        add("Как буквы появляются", "Як літери з'являються", "How letters appear");
        add("мягко", "м'яко", "soft");
        add("резко", "різко", "sharp");
        add("Спонсор-блок", "Спонсор-блок", "Sponsor block");
        add("Куски, где автор что-то рекламирует, пропускаются сами, а вернуться можно кнопкой «Вернуть». Рекламу в роликах отмечает Нарезанный.", "Шматки, де автор щось рекламує, пропускаються самі, а повернутися можна кнопкою «Повернути». Рекламу в роликах позначає Нарізаний.", "Parts where the author advertises something are skipped, and “Back” takes you back. Adverts in videos are marked by Narezany.");
        add("Выключи, если хочешь только видеть рекламу на шкале.", "Вимкни, якщо хочеш лише бачити рекламу на шкалі.", "Turn it off to only see adverts on the bar.");
        add("Одну и ту же рекламу вставляют во много роликов. Мод узнаёт её по звуку, даже если в этом ролике её никто не отмечал. Для этого он ещё раз скачивает лёгкую версию ролика.", "Одну й ту саму рекламу вставляють у багато роликів. Мод упізнає її за звуком, навіть якщо в цьому ролику її ніхто не позначав. Для цього він ще раз завантажує легку версію ролика.", "The same advert is put into many videos. The mod knows it by its sound even where nobody marked it. For that it fetches a light copy of the video once more.");
        add("По звуку и на мобильном интернете", "За звуком і на мобільному інтернеті", "By sound on mobile data too");
        add("Без этого по звуку ищется только на Wi-Fi. Лёгкая версия ролика весит обычно от 1 до 3 МБ.", "Без цього за звуком шукається лише на Wi-Fi. Легка версія ролика важить зазвичай від 1 до 3 МБ.", "Without it, sound is listened to on Wi-Fi only. A light copy of a video is usually 1 to 3 MB.");
        add("Искать рекламу по звуку", "Шукати рекламу за звуком", "Find adverts by their sound");
        add("Одну и ту же рекламу вставляют во много роликов. Мод узнаёт её по звуку, даже если в этом ролике её никто не отмечал. Работает только по Wi-Fi: мод ещё раз скачивает лёгкую версию ролика.", "Одну й ту саму рекламу вставляють у багато роликів. Мод упізнає її за звуком, навіть якщо в цьому ролику її ніхто не позначав. Працює лише через Wi-Fi: мод ще раз завантажує легку версію ролика.", "The same advert is put into many videos. The mod knows it by its sound even where nobody marked it. Only on Wi-Fi: the mod fetches a light copy of the video once more.");
        add("Потяни красные края к началу и концу рекламы и нажми ▶, чтобы послушать кусок.", "Потягни червоні краї до початку й кінця реклами й натисни ▶, щоб послухати шматок.", "Drag the red edges to where the advert starts and ends, and press ▶ to hear that part.");
        add("Играет", "Грає", "Playing");
        add("Секунду, видео ещё загружается", "Секунду, відео ще завантажується", "One moment, the video is still loading");
        add("Потяни красные края к началу и концу рекламы.", "Потягни червоні краї до початку й кінця реклами.", "Drag the red edges to where the advert starts and ends.");
        add("Кадры не загрузились", "Кадри не завантажилися", "The frames did not load");
        add("Загружаю кадры…", "Завантажую кадри…", "Loading frames…");
        add("Начало", "Початок", "Start");
        add("Конец", "Кінець", "End");
        add("Реклама", "Реклама", "Advert");
        add("Отметить рекламу", "Позначити рекламу", "Mark an advert");
        add("Где автор рекламирует что-то в видео", "Де автор щось рекламує у відео", "Where the author advertises something");
        add("Реклама в видео", "Реклама у відео", "Adverts in videos");
        add("Пропуск рекламы, которую читают авторы", "Пропуск реклами, яку читають автори", "Skipping adverts authors read out");
        add("Пропускать рекламу", "Пропускати рекламу", "Skip adverts");
        add("Куски, где автор рекламирует что-то, пропускаются сами, а вернуться можно кнопкой «Вернуть». Отметить рекламу: зажми «Поделиться» и выбери «Отметить рекламу». Нужен подтверждённый аккаунт.", "Шматки, де автор щось рекламує, пропускаються самі, а повернутися можна кнопкою «Повернути». Позначити рекламу: затисни «Поділитися» й вибери «Позначити рекламу». Потрібен підтверджений акаунт.", "Parts where the author advertises something are skipped, and “Back” takes you back. To mark one, hold Share and choose “Mark an advert”. A confirmed account is needed.");
        add("Показывать рекламу красным на шкале", "Показувати рекламу червоним на шкалі", "Show adverts red on the bar");
        add("Реклама пропущена", "Рекламу пропущено", "Advert skipped");
        add("Вернуть", "Повернути", "Back");
        add("Включи это видео и попробуй ещё раз", "Увімкни це відео й спробуй ще раз", "Play this video and try again");
        add("Нужен подтверждённый аккаунт", "Потрібен підтверджений акаунт", "A confirmed account is needed");
        add("Отмечать рекламу могут только подтверждённые аккаунты. Подтвердить можно в настройках мода, в разделе «Значки».", "Позначати рекламу можуть лише підтверджені акаунти. Підтвердити можна в налаштуваннях мода, у розділі «Значки».", "Only confirmed accounts can mark adverts. Confirm yours in the mod’s settings, under Badges.");
        add("Где реклама", "Де реклама", "Where the advert is");
        add("Двигай ползунки к началу и концу рекламы. Видео перематывается за ними.", "Рухай повзунки до початку й кінця реклами. Відео перемотується за ними.", "Move the handles to where the advert starts and ends. The video follows them.");
        add("Это не реклама", "Це не реклама", "Not an advert");
        add("Отправить", "Надіслати", "Send");
        add("Спасибо, учтём", "Дякуємо, врахуємо", "Thanks, noted");
        add("Готово, реклама будет пропускаться", "Готово, реклама пропускатиметься", "Done, the advert will be skipped");
        add("Спасибо! Реклама начнёт пропускаться, когда её отметят ещё несколько человек", "Дякуємо! Реклама почне пропускатися, коли її позначать ще кілька людей", "Thanks! It will be skipped once a few more people mark it");
        add("Сначала подтверди аккаунт в разделе «Значки»", "Спершу підтверди акаунт у розділі «Значки»", "Confirm your account under Badges first");
        add("Слишком много отметок, попробуй позже", "Забагато позначок, спробуй пізніше", "Too many marks, try later");
        add("Не получилось отправить, попробуй позже", "Не вдалося надіслати, спробуй пізніше", "Could not send, try later");
        add("с", "з", "from");
        add("до", "до", "to");
        add("пропущено", "пропущено", "skipped");
        add("в сети", "в мережі", "online");
        add("был(а) давно", "був(-ла) давно", "seen a while ago");
        add("ты тут?", "ти тут?", "you there?");
        add("Прочитано", "Прочитано", "Seen");
        add("Отправлено", "Надіслано", "Sent");
        add("Основные", "Основні", "Primary");
        add("Друзья", "Друзі", "Friends");
        add("Учёба", "Навчання", "School");
        add("привет, это я", "привіт, це я", "hi, it’s me");
        add("Репосты", "Репости", "Reposts");
        add("Понятно", "Зрозуміло", "Got it");
        add("Прячь, двигай и перекрашивай что угодно", "Ховай, рухай і перефарбовуй що завгодно", "Hide, move and recolour anything");
        add("Буквы пружинят, пока печатаешь", "Літери пружинять, поки друкуєш", "Letters bounce as you type");
        add("Удалить все репосты разом", "Видалити всі репости разом", "Remove all reposts at once");
        add("Нажми на что угодно в TikTok, чтобы спрятать, сдвинуть или перекрасить", "Натисни на що завгодно в TikTok, щоб сховати, зсунути чи перефарбувати", "Tap anything in TikTok to hide, move or recolour it");
        add("Работает в комментариях и сообщениях.", "Працює в коментарях і повідомленнях.", "Works in comments and messages.");
        add("Все репосты пропадут из профиля", "Усі репости зникнуть із профілю", "Every repost leaves your profile");
        add("Чтобы добавить чат в папку, зажми его и выбери «Добавить в папку».", "Щоб додати чат до папки, затисни його й вибери «Додати до папки».", "To put a chat in a folder, hold it and choose “Add to folder”.");
        add("Никто не увидит, что ты в сети, читаешь или печатаешь, смотрел историю или профиль. «В сети» спрячется после перезапуска TikTok.", "Ніхто не побачить, що ти в мережі, читаєш чи друкуєш, дивився історію чи профіль. «В мережі» сховається після перезапуску TikTok.", "Nobody will see that you are online, reading or typing, or that you looked at their story or profile. Being online hides after TikTok restarts.");
        add("Все", "Усі", "All");
        add("ПОЗИЦИЯ", "ПОЗИЦІЯ", "POSITION");
        add("центр", "центр", "centre");
        add("сдвиг", "зсув", "offset");
        add("шаг", "крок", "step");
        add("Длинные комментарии", "Довгі коментарі", "Long comments");
        add("Призрак", "Привид", "Ghost");
        add("Режим призрака", "Режим привида", "Ghost mode");
        add("TikTok не узнает, что ты в сети, прочитал чат, печатаешь или смотрел историю и профиль. Чтобы скрыть «в сети», после включения перезапусти приложение.",
                "TikTok не дізнається, що ти в мережі, прочитав чат, друкуєш чи дивився історію та профіль. Щоб приховати «в мережі», після ввімкнення перезапусти застосунок.",
                "TikTok will not learn that you are online, have read a chat, are typing, or have seen a story or a profile. To hide being online, restart the app after switching it on.");
        add("Не показывать «в сети»", "Не показувати «в мережі»", "Do not show as online");
        add("Не отправлять «прочитано»", "Не надсилати «прочитано»", "Do not send read receipts");
        add("Не отправлять «печатает»", "Не надсилати «друкує»", "Do not send typing");
        add("Не отмечать просмотр историй", "Не позначати перегляд історій", "Do not mark stories as seen");
        add("Не отмечать посещение профилей", "Не позначати відвідування профілів", "Do not mark profile visits");
        add("Входящие: что скрыть", "Вхідні: що приховати", "Inbox: what to hide");
        add("Скрыть полосу историй целиком", "Приховати смугу історій повністю", "Hide the whole stories strip");
        add("Скрыть «Создать» (свою историю)", "Приховати «Створити» (свою історію)", "Hide “Create” (your own story)");
        add("Скрыть истории друзей", "Приховати історії друзів", "Hide friends' stories");
        add("Скрыть эфиры", "Приховати ефіри", "Hide LIVE");
        add("Скрыть виджет и суперподписку в полосе", "Приховати віджет і суперпідписку в смузі", "Hide the widget and super subscription in the strip");
        add("Скрыть заметки над аватарками", "Приховати нотатки над аватарками", "Hide notes over avatars");
        add("Скрыть «Ваши вероятные знакомые»", "Приховати «Ваші ймовірні знайомі»", "Hide “People you may know”");
        add("Изменённые", "Змінені", "Changed");
        add("Изменённых элементов нет", "Змінених елементів немає", "Nothing has been changed");
        add("Вернуть как было", "Повернути як було", "Put back as it was");
        add("скрыт", "приховано", "hidden");
        add("сдвинут", "зсунуто", "moved");
        add("размер", "розмір", "size");
        add("цвет", "колір", "colour");
        add("вложенный / родитель", "вкладений / батьківський", "inner / parent");
        add("Анимация набора", "Анімація набору", "Typing animation");
        add("Буквы появляются плавно, пока вы печатаете, в комментариях и сообщениях.", "Літери з'являються плавно, поки ви друкуєте, у коментарях і повідомленнях.", "Letters appear smoothly as you type, in comments and messages.");
        add("Анимация набора текста", "Анімація набору тексту", "Typing animation");
        add("Буквы появляются с размытием, курсор плывёт, стёртое рассыпается. Анимация от @mihailkotovski и @mishabotov.",
                "Літери з'являються з розмиттям, курсор пливе, стерте розсипається. Анімація від @mihailkotovski і @mishabotov.",
                "Letters fade in with a blur, the cursor glides, erased letters crumble. Animation by @mihailkotovski and @mishabotov.");
        add("Настроить анимацию", "Налаштувати анімацію", "Set up the animation");
        add("Цвет акцента", "Колір акценту", "Accent colour");
        add("Страна невыученных уроков", "Країна невивчених уроків", "Land of Unlearned Lessons");
        add("Атлантида", "Атлантида", "Atlantis");
        add("Чистые ссылки", "Чисті посилання", "Clean links");
        add("Ссылки на видео без меток", "Посилання на відео без міток", "Video links without tags");
        add("Ссылки без слежки", "Посилання без стеження", "Links without tracking");
        add("«Копировать ссылку» даёт голый адрес видео: без метки, кто поделился, и без «ответь другу» у того, кто откроет.", "«Копіювати посилання» дає голу адресу відео: без мітки, хто поділився, і без «відповідай другу» в того, хто відкриє.", "Copy link gives the bare address of the video: no tag saying who shared it, no \"reply to your friend\" for whoever opens it.");
        add("тыс.", "тис.", "K");
        add("млн", "млн", "M");
        add("млрд", "млрд", "B");
        add("Поделиться статистикой", "Поділитися статистикою", "Share the stats");
        add("Загружаю…", "Завантажую…", "Loading…");
        add("Истории пока мало: точки добавляются,", "Історії поки мало: точки додаються,", "Not much history yet: points are added");
        add("когда ролик смотрят люди с KitsuneT.", "коли ролик дивляться люди з KitsuneT.", "when people with KitsuneT watch it.");
        add("назад", "тому", "ago");
        add("в час", "на годину", "an hour");
        add("Динамика", "Динаміка", "Over time");
        add("Комменты", "Коменти", "Comments");
        add("Подробно", "Докладно", "Details");
        add("фото", "фото", "photos");
        add("Моушен блюр", "Моушн блюр", "Motion blur");
        add("Размытие всего, что движется", "Розмиття всього, що рухається", "Blur on everything that moves");
        add("Статистика видео", "Статистика відео", "Video stats");
        add("Подробные цифры любого ролика", "Докладні цифри будь-якого ролика", "Detailed numbers of any video");
        add("Всё, что листается, размывается по направлению движения: лента, профиль, чаты, комментарии. Видео после включения размывается со следующего запуска TikTok.", "Усе, що гортається, розмивається за напрямком руху: стрічка, профіль, чати, коментарі. Відео після ввімкнення розмивається з наступного запуску TikTok.", "Whatever scrolls is blurred along its motion: the feed, profiles, chats, comments. Videos blur from the next start of TikTok.");
        add("Нужен Android 12 или новее.", "Потрібен Android 12 або новіший.", "Needs Android 12 or later.");
        add("Сила", "Сила", "Strength");
        add("Кнопка статистики у видео", "Кнопка статистики біля відео", "Stats button on videos");
        add("Круглая кнопка слева от «Поделиться»: просмотры, вовлечённость, время, файл. У любых видео, не только своих.", "Кругла кнопка ліворуч від «Поділитися»: перегляди, залученість, час, файл. Біля будь-яких відео, не лише своїх.", "A round button left of Share: views, engagement, time, file. On any video, not only yours.");
        add("Видео ещё не загрузилось", "Відео ще не завантажилося", "The video has not loaded yet");
        add("подписчиков", "підписників", "followers");
        add("Просмотры", "Перегляди", "Views");
        add("в час с публикации", "на годину від публікації", "an hour since posting");
        add("Реакции", "Реакції", "Reactions");
        add("Лайки", "Вподобання", "Likes");
        add("Комментарии", "Коментарі", "Comments");
        add("Поделились", "Поділилися", "Shared");
        add("Сохранили", "Зберегли", "Saved");
        add("Скачали", "Завантажили", "Downloaded");
        add("Пересылки", "Пересилання", "Forwards");
        add("Вовлечённость", "Залученість", "Engagement");
        add("Лайкнули", "Вподобали", "Liked");
        add("Прокомментировали", "Прокоментували", "Commented");
        add("Комментов на 100 лайков", "Коментарів на 100 вподобань", "Comments per 100 likes");
        add("Просмотров на подписчика", "Переглядів на підписника", "Views per follower");
        add("Публикация", "Публікація", "Posting");
        add("Опубликовано", "Опубліковано", "Posted");
        add("мин", "хв", "min");
        add("ч", "год", "h");
        add("дн", "дн", "d");
        add("Прошло", "Минуло", "Ago");
        add("Лайков в час", "Вподобань на годину", "Likes an hour");
        add("Регион", "Регіон", "Region");
        add("Язык описания", "Мова опису", "Caption language");
        add("да", "так", "yes");
        add("Сделано с ИИ", "Зроблено з ШІ", "Made with AI");
        add("Хэштеги", "Хештеги", "Hashtags");
        add("Файл", "Файл", "File");
        add("Фото в карусели", "Фото в каруселі", "Photos in the carousel");
        add("Длительность", "Тривалість", "Length");
        add("Разрешение", "Роздільність", "Resolution");
        add("Качество", "Якість", "Quality");
        add("Битрейт", "Бітрейт", "Bitrate");
        add("Мбит/с", "Мбіт/с", "Mbit/s");
        add("Вариантов качества", "Варіантів якості", "Quality options");
        add("Формат", "Формат", "Format");
        add("Звук", "Звук", "Sound");
        add("Ссылка", "Посилання", "Link");
        add("Пиратская республика", "Піратська республіка", "Pirate Republic");
        add("Страна", "Країна", "Country");
        add("Поиск страны", "Пошук країни", "Find a country");
        add("Ничего не нашлось", "Нічого не знайшлося", "Nothing found");
        add("Эффекты, курсор, искры и превью", "Ефекти, курсор, іскри й превʼю", "Effects, cursor, sparks and preview");
        add("Размытие при появлении", "Розмиття при появі", "Blur on appearing");
        add("Подъём снизу", "Підйом знизу", "Rise from below");
        add("Увеличение (пружина)", "Збільшення (пружина)", "Grow (spring)");
        add("Лёгкий поворот", "Легкий поворот", "Slight tilt");
        add("Анимация удаления", "Анімація видалення", "Deleting animation");
        add("Плавный курсор", "Плавний курсор", "Gliding cursor");
        add("Кривая", "Крива", "Curve");
        add("мягкая", "м'яка", "soft");
        add("пружина", "пружина", "spring");
        add("резкая", "різка", "sharp");
        add("выскок", "виска", "pop-out");
        add("Буквы выезжают и пружинят, удалённые улетают, курсор плывёт. В комментариях и сообщениях.", "Літери виїжджають і пружинять, видалені відлітають, курсор пливе. У коментарях і повідомленнях.", "Letters spring in, deleted ones fly away, the cursor glides. In comments and messages.");
        add("Скорость", "Швидкість", "Speed");
        add("быстро", "швидко", "fast");
        add("плавно", "плавно", "smooth");
        add("медленно", "повільно", "slow");
        add("СЕТКА", "СІТКА", "GRID");
        add("Выкл", "Вимк", "Off");
        add("Центр и линии от углов", "Центр і лінії від кутів", "Centre and lines from corners");
        add("Сдвиг идёт по линиям сетки", "Зсув іде по лініях сітки", "Moves go along the grid lines");
        add("Скрыть, сдвинуть, увеличить или перекрасить любой элемент TikTok", "Приховати, зсунути, збільшити чи перефарбувати будь-який елемент TikTok", "Hide, move, enlarge or recolour any part of TikTok");
        add("Буквы выпрыгивают, удалённые улетают, курсор плывёт", "Літери вистрибують, видалені відлітають, курсор пливе", "Letters pop in, deleted ones fly away, the cursor glides");
        add("Мои репосты", "Мої репости", "My reposts");
        add("Удалить все свои репосты разом", "Видалити всі свої репости разом", "Remove all your reposts at once");
        add("Удалить все мои репосты", "Видалити всі мої репости", "Remove all my reposts");
        add("Отменит каждый ваш репост, по одному", "Скасує кожен ваш репост, по одному", "Takes back every repost of yours, one by one");
        add("Личные сообщения", "Особисті повідомлення", "Direct messages");
        add("Папки чатов и полоса историй", "Папки чатів і смуга історій", "Chat folders and the stories strip");
        add("Что скрыть во «Входящих»", "Що приховати у «Вхідних»", "What to hide in the inbox");
        add("Без «в сети», «прочитано» и «печатает»", "Без «в мережі», «прочитано» і «друкує»", "No online, read or typing");
        add("Чаты, серии, уведомления", "Чати, серії, сповіщення", "Chats, streaks, notifications");
        add("Без ограничения TikTok на длину комментария.", "Без обмеження TikTok на довжину коментаря.", "Without TikTok's limit on a comment's length.");
        add("Редактор интерфейса", "Редактор інтерфейсу", "Interface editor");
        add("Открыть редактор", "Відкрити редактор", "Open the editor");
        add("Нажимайте на любой элемент TikTok: скрыть, сдвинуть, изменить размер и цвет", "Натискайте на будь-який елемент TikTok: приховати, зсунути, змінити розмір і колір", "Tap anything in TikTok: hide it, move it, resize or recolour it");
        add("Откройте нужный экран TikTok", "Відкрийте потрібний екран TikTok", "Open the TikTok screen you want");
        add("Сбросить все правки", "Скинути всі правки", "Reset every change");
        add("Папки в личных сообщениях", "Папки в особистих повідомленнях", "Folders in direct messages");
        add("Добавить чат в папку: долгое нажатие на чат, «Добавить в папку».", "Додати чат до папки: довге натискання на чат, «Додати до папки».", "To put a chat in a folder: long-press it, then “Add to folder”.");
        add("Автор LotusTok: призрак, папки, редактор интерфейса, анимация набора и другое", "Автор LotusTok: привид, папки, редактор інтерфейсу, анімація набору та інше", "Made LotusTok: the ghost, folders, the interface editor, the typing animation and more");
        add("Плагин для KitsuneT: из него призрак и длинные комментарии", "Плагін для KitsuneT: з нього привид і довгі коментарі", "A KitsuneT plugin: the ghost and long comments come from it");
        add("Часть дизайна KitsuneT", "Частина дизайну KitsuneT", "Some of the KitsuneT design");
        add("Код плагина не удалось разобрать: ",
                "Код плагіна не вдалося розібрати: ",
                "The plugin's code could not be read: ");
        add("Задачи  ·  Свернуть",
                "Завдання  ·  Згорнути",
                "Tasks  ·  Collapse");
        add("Нет сетевых задач",
                "Немає мережевих завдань",
                "No network tasks");
        add("Загрузка",
                "Завантаження",
                "Downloading");
        add("Отменить",
                "Скасувати",
                "Cancel");
        add("Повторить",
                "Повторити",
                "Retry");
        add("Загрузка завершена",
                "Завантаження завершено",
                "Download finished");
        add("Лучшее",
                "Найкраще",
                "Best");
        add(" кбит/с",
                " кбіт/с",
                " kbit/s");
        add("Фото ",
                "Фото ",
                "Photo ");
        add("Отмена…",
                "Скасування…",
                "Cancelling…");
        add("Готово",
                "Готово",
                "Done");
        add("Без аккаунта",
                "Без акаунта",
                "No account");
        add("Аккаунт ",
                "Акаунт ",
                "Account ");
        add("Мод",
                "Мод",
                "Mod");
        add("Этот аккаунт",
                "Цей акаунт",
                "This account");
        add("Завершено",
                "Завершено",
                "Finished");
        add("Отменено",
                "Скасовано",
                "Cancelled");
        add("Ошибка",
                "Помилка",
                "Failed");
        add("Сохранять комментарии",
                "Зберігати коментарі",
                "Save comments");
        add("Сохранённые комментарии",
                "Збережені коментарі",
                "Saved comments");
        add("Своё значение",
                "Власне значення",
                "Custom value");
        add(" видео",
                " відео",
                " videos");
        add("Количество видео",
                "Кількість відео",
                "Number of videos");
        add("Отмена",
                "Скасувати",
                "Cancel");
        add("Выбрать",
                "Вибрати",
                "Choose");
        add("Введите число от 1 до 10000",
                "Введіть число від 1 до 10000",
                "Enter a number from 1 to 10000");
        add("Не удалось выбрать количество",
                "Не вдалося вибрати кількість",
                "Could not set the number");
        add("500 видео",
                "500 відео",
                "500 videos");
        add("1000 видео",
                "1000 відео",
                "1000 videos");
        add("Количество видео: 1–10000",
                "Кількість відео: 1–10000",
                "Number of videos: 1–10000");
        add("Не удалось сохранить комментарии. Повторите загрузку при подключении к интернету.",
                "Не вдалося зберегти коментарі. Повторіть завантаження, коли буде інтернет.",
                "Could not save the comments. Download again when you are online.");
        add("Количество комментариев: 1–1000",
                "Кількість коментарів: 1–1000",
                "Number of comments: 1–1000");
        add("Больше комментариев — дольше загрузка и больше места. Популярные в приоритете. Лайки сохраняются на момент загрузки. Применяется к следующим офлайн-загрузкам.",
                "Більше коментарів — довше завантаження і більше місця. Популярні мають пріоритет. Вподобання зберігаються на момент завантаження. Діє для наступних офлайн-завантажень.",
                "More comments take longer to download and more space. Popular ones come first. Likes are saved as they were when downloaded. Applies to the next offline downloads.");
        add("Комментарии офлайн",
                "Коментарі офлайн",
                "Offline comments");
        add("Сохранить",
                "Зберегти",
                "Save");
        add("Введите число от 1 до 1000",
                "Введіть число від 1 до 1000",
                "Enter a number from 1 to 1000");
        add("ОК",
                "ОК",
                "OK");
        add("Видео ",
                "Відео ",
                "Video ");
        add("Сохранённых комментариев пока нет. Включите сохранение перед загрузкой офлайн-видео.",
                "Збережених коментарів поки немає. Увімкніть збереження перед завантаженням офлайн-відео.",
                "No saved comments yet. Turn saving on before downloading videos for offline.");
        add("Закрыть",
                "Закрити",
                "Close");
        add("Очередь занята. Повторите чуть позже.",
                "Черга зайнята. Повторіть трохи пізніше.",
                "The queue is busy. Try again a little later.");
        add("Комментарии ещё загружаются.",
                "Коментарі ще завантажуються.",
                "The comments are still downloading.");
        add("Для этого видео комментарии не сохранены. Включите сохранение перед его офлайн-загрузкой.",
                "Для цього відео коментарі не збережено. Увімкніть збереження перед його офлайн-завантаженням.",
                "No comments were saved for this video. Turn saving on before downloading it for offline.");
        add("Сохранено: ",
                "Збережено: ",
                "Saved: ");
        add(" · лайки на момент загрузки",
                " · вподобання на момент завантаження",
                " · likes as of the download");
        add("У видео нет доступных комментариев.",
                "У відео немає доступних коментарів.",
                "This video has no comments available.");
        add("Поделиться ZIP",
                "Поділитися ZIP",
                "Share as ZIP");
        add("Не удалось прочитать архив комментариев.",
                "Не вдалося прочитати архів коментарів.",
                "Could not read the comment archive.");
        add("Архив комментариев",
                "Архів коментарів",
                "Comment archive");
        add("Не удалось открыть приложение для передачи ZIP.",
                "Не вдалося відкрити застосунок для передачі ZIP.",
                "Could not open an app to share the ZIP.");
        add("Превышен размер файла плагина",
                "Перевищено розмір файлу плагіна",
                "The plugin file is too large");
        add("Загрузка дополнительного исполняемого кода",
                "Завантаження додаткового виконуваного коду",
                "Loads more executable code");
        add("Рефлексия: часть действий нельзя установить статически",
                "Рефлексія: частину дій не можна встановити статично",
                "Reflection: some of what it does cannot be told from the code");
        add("Доступ к сети",
                "Доступ до мережі",
                "Network access");
        add("WebView и возможное выполнение JavaScript",
                "WebView і можливе виконання JavaScript",
                "A WebView, and possibly running JavaScript");
        add("Доступ к личным данным устройства",
                "Доступ до особистих даних пристрою",
                "Access to personal data on the device");
        add("Доступ к буферу обмена",
                "Доступ до буфера обміну",
                "Clipboard access");
        add("Прямой доступ к файлам приложения",
                "Прямий доступ до файлів застосунку",
                "Direct access to the app's files");
        add("Запуск системных команд",
                "Запуск системних команд",
                "Runs system commands");
        add("Загрузка нативных библиотек",
                "Завантаження нативних бібліотек",
                "Loads native libraries");
        add("Поиск классов по имени: возможна скрытая загрузка API",
                "Пошук класів за назвою: можливе приховане завантаження API",
                "Looks classes up by name: may reach APIs out of sight");
        add("Сеть через API мода",
                "Мережа через API мода",
                "Network through the mod's API");
        add("Доступ к контексту TikTok",
                "Доступ до контексту TikTok",
                "Access to TikTok's context");
        add("Загрузка классов по имени",
                "Завантаження класів за назвою",
                "Loads classes by name");
        add("Некорректная таблица DEX",
                "Некоректна таблиця DEX",
                "Malformed DEX table");
        add("Нативные методы вне проверки Java-кода",
                "Нативні методи поза перевіркою Java-коду",
                "Native methods, which this check cannot read");
        add("Некорректный DEX",
                "Некоректний DEX",
                "Malformed DEX");
        add("Неподдерживаемая версия DEX",
                "Непідтримувана версія DEX",
                "Unsupported DEX version");
        add("Некорректный заголовок DEX",
                "Некоректний заголовок DEX",
                "Malformed DEX header");
        add("Повреждён DEX: SHA-1",
                "Пошкоджено DEX: SHA-1",
                "Corrupt DEX: SHA-1");
        add("Повреждён DEX: checksum",
                "Пошкоджено DEX: checksum",
                "Corrupt DEX: checksum");
        add("Слишком большое значение DEX",
                "Завелике значення DEX",
                "DEX value too large");
        add("Таблица за границами DEX",
                "Таблиця за межами DEX",
                "Table outside the DEX");
        add("Слишком сложный DEX для проверки",
                "Занадто складний DEX для перевірки",
                "DEX too complex to check");
        add("Переполнение DEX",
                "Переповнення DEX",
                "DEX overflow");
        add("Некорректный ULEB128",
                "Некоректний ULEB128",
                "Malformed ULEB128");
        add("Индекс строки DEX",
                "Індекс рядка DEX",
                "DEX string index");
        add("Слишком большие строки DEX",
                "Завеликі рядки DEX",
                "DEX strings too large");
        add("Индекс типа DEX",
                "Індекс типу DEX",
                "DEX type index");
        add("Нет ссылки на файл плагина",
                "Немає посилання на файл плагіна",
                "No link to the plugin file");
        add("Слишком длинный адрес каталога",
                "Задовга адреса каталогу",
                "The catalog address is too long");
        add("Каталог и файлы должны использовать HTTPS без логина в адресе",
                "Каталог і файли мають використовувати HTTPS без логіна в адресі",
                "The catalog and its files must use HTTPS with no login in the address");
        add("Нужен аккаунт создателя",
                "Потрібен акаунт автора",
                "The author's account is needed");
        add("Плагин не установлен",
                "Плагін не встановлено",
                "The plugin is not installed");
        add("Пока пусто — нажмите +",
                "Поки порожньо — натисніть +",
                "Nothing yet — tap +");
        add("Добавить в магазин",
                "Додати в магазин",
                "Add to the store");
        add("Данные плагина",
                "Дані плагіна",
                "Plugin details");
        add("Новый плагин",
                "Новий плагін",
                "New plugin");
        add("Код сохраняется. После изменения плагин нужно включить заново.",
                "Код зберігається. Після зміни плагін треба увімкнути знову.",
                "The code is kept. After a change the plugin has to be switched on again.");
        add("Название",
                "Назва",
                "Name");
        add("Версия",
                "Версія",
                "Version");
        add("Автор",
                "Автор",
                "Author");
        add("ID: латиница, например my.plugin",
                "ID: латиниця, наприклад my.plugin",
                "ID: Latin letters, like my.plugin");
        add("Описание, до 240 символов",
                "Опис, до 240 символів",
                "Description, up to 240 characters");
        add("Версия TikTok (необязательно)",
                "Версія TikTok (необов'язково)",
                "TikTok version (optional)");
        add("Кнопки",
                "Кнопки",
                "Buttons");
        add("Сообщение, копирование текста или окно. До 16.",
                "Повідомлення, копіювання тексту або вікно. До 16.",
                "A message, copying text, or a window. Up to 16.");
        add("Не больше 16 кнопок",
                "Не більше 16 кнопок",
                "No more than 16 buttons");
        add("Имена",
                "Імена",
                "Names");
        add("Другое имя у аккаунта. UID — число из ссылки на профиль.",
                "Інше ім'я в акаунта. UID — число з посилання на профіль.",
                "Another name for an account. The UID is the number in the profile link.");
        add("Не больше 16 имён",
                "Не більше 16 імен",
                "No more than 16 names");
        add("Цвета",
                "Кольори",
                "Colours");
        add("Один цвет заменяется другим по всему приложению.",
                "Один колір замінюється іншим у всьому застосунку.",
                "One colour is replaced by another across the app.");
        add("Не больше 16 цветов",
                "Не більше 16 кольорів",
                "No more than 16 colours");
        add("Показать JSON",
                "Показати JSON",
                "Show JSON");
        add("Исходник",
                "Вихідний код",
                "Source");
        add("Применить",
                "Застосувати",
                "Apply");
        add("Публикация в магазине доступна только аккаунту создателя.",
                "Публікація в магазині доступна лише акаунту автора.",
                "Only the author's account can publish to the store.");
        add("Опубликовать в магазине",
                "Опублікувати в магазині",
                "Publish to the store");
        add("В магазин",
                "У магазин",
                "To the store");
        add("Иконка плагина",
                "Іконка плагіна",
                "Plugin icon");
        add("Иконка",
                "Іконка",
                "Icon");
        add("Выбрать другую",
                "Вибрати іншу",
                "Choose another");
        add("Убрать",
                "Прибрати",
                "Remove");
        add("На устройстве нет выбора файлов",
                "На пристрої немає вибору файлів",
                "This device has no file picker");
        add("Название кнопки",
                "Назва кнопки",
                "Button label");
        add("Сообщение",
                "Повідомлення",
                "Message");
        add("Копировать",
                "Копіювати",
                "Copy");
        add("Окно",
                "Вікно",
                "Window");
        add("Текст",
                "Текст",
                "Text");
        add("UID аккаунта",
                "UID акаунта",
                "Account UID");
        add("Показывать как",
                "Показувати як",
                "Show as");
        add("Заполните название, версию и автора",
                "Заповніть назву, версію й автора",
                "Fill in the name, version and author");
        add("Для магазина размер .mtp должен быть не больше 1 МБ",
                "Для магазину розмір .mtp має бути не більше 1 МБ",
                "For the store an .mtp must be 1 MB or less");
        add("Опубликовано в магазине",
                "Опубліковано в магазині",
                "Published to the store");
        add("Сохранено",
                "Збережено",
                "Saved");
        add("Не сохранено",
                "Не збережено",
                "Not saved");
        add("Проверьте поля",
                "Перевірте поля",
                "Check the fields");
        add("Не удалось прочитать иконку",
                "Не вдалося прочитати іконку",
                "Could not read the icon");
        add("Иконка слишком большая",
                "Іконка завелика",
                "The icon is too large");
        add("Файл больше ",
                "Файл більший за ",
                "The file is over ");
        add(" МБ",
                " МБ",
                " MB");
        add(" КБ",
                " КБ",
                " KB");
        add(" — магазин такой не примет",
                " — магазин такий не прийме",
                " — the store will not take it");
        add("В файле лишнее: ",
                "У файлі зайве: ",
                "The file has something extra: ");
        add(". Нужны только manifest.json, classes.dex и icon.png",
                ". Потрібні лише manifest.json, classes.dex та icon.png",
                ". Only manifest.json, classes.dex and icon.png belong in it");
        add("Файл повреждён",
                "Файл пошкоджено",
                "The file is damaged");
        add("Это не плагин: нет manifest.json или classes.dex",
                "Це не плагін: немає manifest.json або classes.dex",
                "Not a plugin: no manifest.json or classes.dex");
        add("В manifest.json неверный ID",
                "У manifest.json неправильний ID",
                "The ID in manifest.json is wrong");
        add("Ничего особенного не найдено.",
                "Нічого особливого не знайдено.",
                "Nothing out of the ordinary.");
        add("Не удалось подготовить плагин",
                "Не вдалося підготувати плагін",
                "Could not prepare the plugin");
        add("Плагин содержит лишние, вложенные или повторяющиеся файлы",
                "Плагін містить зайві, вкладені або повторювані файли",
                "The plugin has extra, nested or repeated files");
        add("Недопустимый путь плагина",
                "Неприпустимий шлях плагіна",
                "A path in the plugin is not allowed");
        add("Плагин превышает ограничение размера",
                "Плагін перевищує обмеження розміру",
                "The plugin is over the size limit");
        add("В плагине нет manifest.json или classes.dex",
                "У плагіні немає manifest.json або classes.dex",
                "The plugin has no manifest.json or classes.dex");
        add("Плагин не найден",
                "Плагін не знайдено",
                "Plugin not found");
        add("Некорректный manifest.json",
                "Некоректний manifest.json",
                "Malformed manifest.json");
        add("Плагин изменился после проверки",
                "Плагін змінився після перевірки",
                "The plugin changed after it was looked at");
        add("Не удалось сохранить предыдущий плагин",
                "Не вдалося зберегти попередній плагін",
                "Could not keep the previous plugin");
        add("Невозможно прочитать плагин",
                "Неможливо прочитати плагін",
                "Cannot read the plugin");
        add("Предпросмотр",
                "Попередній перегляд",
                "Preview");
        add("Неизвестное поле команды",
                "Невідоме поле команди",
                "Unknown field in a command");
        add("Некорректное поле: ",
                "Некоректне поле: ",
                "Malformed field: ");
        add("Управляющие символы запрещены",
                "Керівні символи заборонено",
                "Control characters are not allowed");
        add("Слишком вложенный код",
                "Занадто вкладений код",
                "The code is nested too deep");
        add("Плагин больше 64 КБ",
                "Плагін більший за 64 КБ",
                "The plugin is over 64 KB");
        add("Неизвестный формат",
                "Невідомий формат",
                "Unknown format");
        add("Иконка должна быть PNG до 32 КБ",
                "Іконка має бути PNG до 32 КБ",
                "The icon must be a PNG of 32 KB or less");
        add("Некорректный ID",
                "Некоректний ID",
                "Malformed ID");
        add("Ожидается список: ",
                "Очікується список: ",
                "A list is expected: ");
        add("Не больше 16 команд в списке",
                "Не більше 16 команд у списку",
                "No more than 16 commands in a list");
        add("Команда не разрешена: ",
                "Команду не дозволено: ",
                "Command not allowed: ");
        add("Нужен ID аккаунта",
                "Потрібен ID акаунта",
                "An account ID is needed");
        add("Цвет: #RRGGBB",
                "Колір: #RRGGBB",
                "Colour: #RRGGBB");
        add("Не больше 16 плагинов",
                "Не більше 16 плагінів",
                "No more than 16 plugins");
        add("Выключить",
                "Вимкнути",
                "Switch off");
        add("Включить",
                "Увімкнути",
                "Switch on");
        add("Редактировать",
                "Редагувати",
                "Edit");
        add("Ещё",
                "Ще",
                "More");
        add("Отправить на проверку",
                "Надіслати на перевірку",
                "Send for review");
        add("Копировать исходник",
                "Копіювати вихідний код",
                "Copy the source");
        add("Удалить",
                "Видалити",
                "Delete");
        add("Скопировано",
                "Скопійовано",
                "Copied");
        add("Задачи",
                "Завдання",
                "Tasks");
        add("Сохранено в ",
                "Збережено в ",
                "Saved to ");
        add("Подсказки",
                "Підказки",
                "Hints");
        add("Обучение",
                "Навчання",
                "Tutorial");
        add("Глаз в ленте включает и выключает приглушение. При каждом запуске TikTok оно выключено, пока не нажмёшь на глаз.",
                "Око в стрічці вмикає й вимикає приглушення. Під час кожного запуску TikTok воно вимкнене, доки не натиснеш на око.",
                "The eye in the feed turns dimming on and off. Each time TikTok starts it is off until you tap the eye.");
        add("Тормозит приложение: подвисаний за этот запуск",
                "Гальмує застосунок: підвисань за цей запуск",
                "Slows the app down: stalled this run for");
        add("с", "с", "s");
        add("Добавить плагин",
                "Додати плагін",
                "Add a plugin");
        add("Пока нет установленных плагинов",
                "Поки немає встановлених плагінів",
                "No plugins installed yet");
        add("Включён",
                "Увімкнено",
                "On");
        add("Выключен",
                "Вимкнено",
                "Off");
        add("Время отправки",
                "Час надсилання",
                "Time to send");
        add("Отчёты о сбоях",
                "Звіти про збої",
                "Crash reports");
        add("Технический стек сбоя, без сообщений и аккаунта.",
                "Технічний стек збою, без повідомлень і акаунта.",
                "A technical crash trace, without messages or account.");
        add("Выше",
                "Вище",
                "Up");
        add("Ниже",
                "Нижче",
                "Down");
        add("Укажите цвет в формате #RRGGBB",
                "Вкажіть колір у форматі #RRGGBB",
                "Give the colour as #RRGGBB");
        add("Создать из кнопок",
                "Створити з кнопок",
                "Build from buttons");
        add("Вставить JSON",
                "Вставити JSON",
                "Paste JSON");
        add("Установить файл .mtp",
                "Встановити файл .mtp",
                "Install an .mtp file");
        add("Магазин",
                "Магазин",
                "Store");
        add("Документация",
                "Документація",
                "Documentation");
        add("Удерживайте для действий",
                "Утримуйте для дій",
                "Hold for actions");
        add("Удалить с устройства",
                "Видалити з пристрою",
                "Delete from the device");
        add("Управление магазином",
                "Керування магазином",
                "Manage the store");
        add("Включите плагин, чтобы открыть его настройки.",
                "Увімкніть плагін, щоб відкрити його налаштування.",
                "Switch the plugin on to open its settings.");
        add("Плагин не предоставил настройки. Версия ",
                "Плагін не надав налаштувань. Версія ",
                "The plugin has no settings. Version ");
        add("Плагин включён, но не запущен: ",
                "Плагін увімкнено, але не запущено: ",
                "The plugin is on but not running: ");
        add("Плагин включён, но ещё не запущен в этом сеансе.",
                "Плагін увімкнено, але ще не запущено в цьому сеансі.",
                "The plugin is on but has not started in this session yet.");
        add("Запустить заново",
                "Запустити знову",
                "Start again");
        add("Назад",
                "Назад",
                "Back");
        add("Плагин не принят",
                "Плагін не прийнято",
                "The plugin was not accepted");
        add("Настройки",
                "Налаштування",
                "Settings");
        add("Включено",
                "Увімкнено",
                "On");
        add("Выключено",
                "Вимкнено",
                "Off");
        add("Включена",
                "Увімкнена",
                "On");
        add("Выключена",
                "Вимкнена",
                "Off");
        add("Реклама скрыта",
                "Рекламу приховано",
                "Ads hidden");
        add("Реклама разрешена",
                "Рекламу дозволено",
                "Ads allowed");
        add("Без водяного знака",
                "Без водяного знака",
                "No watermark");
        add("Обычное сохранение",
                "Звичайне збереження",
                "Ordinary saving");
        add("Откройте свой профиль",
                "Відкрийте свій профіль",
                "Open your profile");
        add("Открыть настройки",
                "Відкрити налаштування",
                "Open settings");
        add("Оформление",
                "Оформлення",
                "Appearance");
        add("Разделы",
                "Розділи",
                "Sections");
        add("Музыка", "Музика", "Music");
        add("Вкладка «Музыка»", "Вкладка «Музика»", "Music tab");
        add("Найти трек", "Знайти трек", "Find a track");
        add("Результаты", "Результати", "Results");
        add("Ищу...", "Шукаю...", "Searching...");
        add("Моя музыка", "Моя музика", "My music");
        add("Здесь будут треки, которые ты лайкнешь. Они скачиваются и играют без интернета", "Тут будуть треки, які ти вподобаєш. Вони завантажуються і грають без інтернету", "Tracks you like show up here. They download and play offline");
        add("Недавно играло", "Нещодавно грало", "Recently played");
        add("Сейчас играет", "Зараз грає", "Now playing");
        add("Без названия", "Без назви", "Untitled");
        add("Скачиваю", "Завантажую", "Downloading");
        add("Поиск не сработал. Проверь интернет или выбери другой источник", "Пошук не спрацював. Перевір інтернет або обери інше джерело", "Search failed. Check your connection or pick another source");
        add("Добавить в профиль", "Додати в профіль", "Add to profile");
        add("Загружаю звук...", "Завантажую звук...", "Loading the sound...");
        add("Не получилось загрузить трек", "Не вдалося завантажити трек", "Could not load the track");
        add("Не получилось включить трек", "Не вдалося увімкнути трек", "Could not play the track");
        add("Трек", "Трек", "Track");
        add("Трек в профиле", "Трек у профілі", "Track on profile");
        add("Убрать из профиля", "Прибрати з профілю", "Remove from profile");
        add("Трек теперь в твоём профиле", "Трек тепер у твоєму профілі", "The track is on your profile now");
        add("Трек в твоей музыке", "Трек у твоїй музиці", "Added to your music");
        add("Трек убран из твоей музыки", "Трек прибрано з твоєї музики", "Removed from your music");
        add("Подожди немного и попробуй ещё раз", "Зачекай трохи і спробуй ще раз", "Wait a moment and try again");
        add("Не получилось подтвердить аккаунт", "Не вдалося підтвердити акаунт", "Could not verify the account");
        add("Подтверди аккаунт в настройках KitsuneT, раздел «Профиль»", "Підтверди акаунт у налаштуваннях KitsuneT, розділ «Профіль»", "Verify your account in KitsuneT settings, Profile");
        add("Не получилось подтвердить аккаунт автоматически. Подтверди его в настройках KitsuneT, раздел «Профиль»", "Не вдалося підтвердити акаунт автоматично. Підтверди його в налаштуваннях KitsuneT, розділ «Профіль»", "Could not verify the account automatically. Verify it in KitsuneT settings, Profile");
        add("Пауза", "Пауза", "Pause");
        add("Дальше", "Далі", "Next");
        add("Очередь", "Черга", "Queue");
        add("Текст не нашёлся", "Текст не знайшовся", "No lyrics found");
        add("без синхронизации", "без синхронізації", "not synced");
        add("Не получилось перевести текст", "Не вдалося перекласти текст", "Could not translate the lyrics");
        add("Песни и исполнители", "Пісні та виконавці", "Songs and artists");
        add("Понравившиеся", "Вподобані", "Liked");
        add("Найди трек в TikTok, SoundCloud или YouTube Music", "Знайди трек у TikTok, SoundCloud або YouTube Music", "Find a track on TikTok, SoundCloud or YouTube Music");
        add("Лайкни трек, и он появится здесь. Понравившиеся скачиваются и играют без интернета", "Вподобай трек, і він з'явиться тут. Вподобані завантажуються і грають без інтернету", "Like a track and it shows up here. Liked tracks download and play offline");
        add("Для тебя", "Для тебе", "For you");
        add("Послушай или лайкни пару треков, и здесь появится подборка", "Послухай або вподобай кілька треків, і тут з'явиться добірка", "Play or like a few tracks and picks show up here");
        add("треков", "треків", "tracks");
        add("без сети", "без мережі", "offline");
        add("Лайкай треки, они скачаются и будут играть без сети", "Вподобай треки, вони завантажаться і гратимуть без мережі", "Like tracks, they download and play offline");
        add("В мою музыку", "У мою музику", "Save to my music");
        add("В моей музыке", "У моїй музиці", "In my music");
        add("В профиль", "У профіль", "To profile");
        add("Пока нечего посоветовать", "Поки нічого порадити", "Nothing to suggest yet");
        add("Не получилось собрать подборку", "Не вдалося зібрати добірку", "Could not build picks");
        add("Подарки", "Подарунки", "Gifts");
        add("Подарить", "Подарувати", "Give");
        add("У тебя пока нет подарков. Их дают промокоды, другие люди или магазин, где подарок меняется на значки и рамки", "У тебе поки немає подарунків. Їх дають промокоди, інші люди або магазин, де подарунок обмінюється на значки й рамки", "No gifts yet. They come from promo codes, other people or the shop, where badges and frames buy them");
        add("Подарков пока нет", "Подарунків поки немає", "No gifts yet");
        add("из", "з", "of");
        add("Получен", "Отримано", "Received");
        add("У тебя нет подарков, которые можно подарить", "У тебе немає подарунків, які можна подарувати", "You have no gifts to give");
        add("Что подарить?", "Що подарувати?", "Which gift?");
        add("Подарить?", "Подарувати?", "Give it?");
        add("Он перейдёт в этот профиль насовсем.", "Він перейде в цей профіль назавжди.", "It moves to this profile for good.");
        add("Подарок отправлен", "Подарунок надіслано", "Gift sent");
        add("Магазин подарков", "Магазин подарунків", "Gift shop");
        add("Подарков пока не выпускали", "Подарунків поки не випускали", "No gifts released yet");
        add("осталось", "залишилось", "left");
        add("закончились", "закінчилися", "sold out");
        add("без ограничения", "без обмеження", "unlimited");
        add("Цена", "Ціна", "Price");
        add("значка или рамки", "значка або рамки", "badges or frames");
        add("Только по промокоду", "Тільки за промокодом", "Promo codes only");
        add("Рамка", "Рамка", "Frame");
        add("Не хватает значков и рамок для обмена", "Не вистачає значків і рамок для обміну", "Not enough badges and frames to trade");
        add("Выбери, что отдать", "Обери, що віддати", "Pick what to give");
        add("Значок саппортера можно отдать: его возможности останутся у тебя.", "Значок саппортера можна віддати: його можливості залишаться в тебе.", "You can trade the supporter badge: its perks stay with you.");
        add("Обменять", "Обміняти", "Trade");
        add("Выбери ровно", "Обери рівно", "Pick exactly");
        add("теперь твой", "тепер твій", "is yours now");
        add("Подарки этого вида закончились", "Подарунки цього виду закінчилися", "This gift is sold out");
        add("Это не твоё", "Це не твоє", "That is not yours");
        add("Нет связи с сервером", "Немає зв'язку з сервером", "No connection to the server");
        add("Не получилось загрузить подарки", "Не вдалося завантажити подарунки", "Could not load gifts");
        add("подарок", "подарунок", "gift");
        add("Вкладка «Подарки» в профиле", "Вкладка «Подарунки» в профілі", "Gifts tab in profiles");
        add("Китсу-коины", "Китсу-коїни", "Kitsu Coins");
        add("китсу-коинов", "китсу-коїнів", "Kitsu Coins");
        add("Задание выполнено, китсу-коины начислены", "Завдання виконано, китсу-коїни нараховано", "Quest done, Kitsu Coins added");
        add("Не хватает китсу-коинов", "Не вистачає китсу-коїнів", "Not enough Kitsu Coins");
        add("Уже улучшен", "Вже покращено", "Already upgraded");
        add("Это нельзя", "Так не можна", "Not allowed");
        add("Коины дают за задания: смотри видео, ставь лайки, читай комментарии. Задания обновляются каждый день и каждую неделю, за коины покупаются и улучшаются подарки", "Коїни дають за завдання: дивись відео, став вподобання, читай коментарі. Завдання оновлюються щодня і щотижня, за коїни купуються й покращуються подарунки", "Coins come from quests: watch videos, like, read comments. Quests reset daily and weekly; coins buy and upgrade gifts");
        add("Сегодня", "Сьогодні", "Today");
        add("На этой неделе", "Цього тижня", "This week");
        add("Обменять на коины", "Обміняти на коїни", "Trade for coins");
        add("Обменять?", "Обміняти?", "Trade it?");
        add("Он исчезнет насовсем, вместо него придут коины.", "Він зникне назавжди, натомість прийдуть коїни.", "It goes away for good and you get coins instead.");
        add("История", "Історія", "History");
        add("Здесь появятся начисления и списания", "Тут з'являться нарахування та списання", "Earnings and spending show up here");
        add("Задание", "Завдання", "Quest");
        add("Обмен значка", "Обмін значка", "Badge traded");
        add("Обмен рамки", "Обмін рамки", "Frame traded");
        add("Покупка подарка", "Купівля подарунка", "Gift bought");
        add("Улучшение подарка", "Покращення подарунка", "Gift upgraded");
        add("подарков", "подарунків", "gifts");
        add("Подарков пока нет. Их покупают за китсу-коины, дарят друзья или дают промокоды", "Подарунків поки немає. Їх купують за китсу-коїни, дарують друзі або дають промокоди", "No gifts yet. Buy them with Kitsu Coins, get them from friends or promo codes");
        add("Подарков пока нет. Подари первый!", "Подарунків поки немає. Подаруй перший!", "No gifts yet. Give the first one!");
        add("Фон", "Фон", "Backdrop");
        add("Узор", "Візерунок", "Pattern");
        add("Примерная цена", "Орієнтовна ціна", "Estimated value");
        add("Улучшить за", "Покращити за", "Upgrade for");
        add("Сначала подтверди аккаунт: настройки KitsuneT, раздел «Профиль»", "Спершу підтверди акаунт: налаштування KitsuneT, розділ «Профіль»", "Prove your account first: KitsuneT settings, Profile section");
        add("Название сохранено", "Назву збережено", "Name saved");
        add("Трек убран из профиля", "Трек прибрано з профілю", "Track removed from your profile");
        add("комбо", "комбо", "combo");
        add("до коина", "до коїна", "to a coin");
        add("Тапать", "Тапати", "Tap");
        add("В лавке пока ничего нет", "У крамниці поки нічого немає", "Nothing in the shop yet");
        add("Значки, рамки и шрифты", "Значки, рамки й шрифти", "Badges, frames and fonts");
        add("Уже есть", "Вже є", "Owned");
        add("Купить?", "Купити?", "Buy it?");
        add("На сегодня всё, приходи завтра", "На сьогодні все, приходь завтра", "That's it for today, come back tomorrow");
        add("Похоже на автокликер, передохни", "Схоже на автоклікер, перепочинь", "Looks like an autoclicker, wait");
        add("Похоже на автокликер, эти тапы не засчитаны. Передохни", "Схоже на автоклікер, ці тапи не зараховано. Перепочинь", "Looks like an autoclicker, these taps did not count. Wait");
        add("Передохни", "Перепочинь", "Wait");
        add("сек", "с", "s");
        add("тапов до коина", "тапів до коїна", "taps to a coin");
        add("Тапов", "Тапів", "Taps");
        add("Тапалка", "Тапалка", "Tapping");
        add("Покупка в лавке", "Купівля в крамниці", "Bought in the shop");
        add("Уже есть или цена изменилась", "Вже є або ціна змінилася", "Already owned or the price changed");
        add("Без шторки сверху", "Без шторки зверху", "No status bar");
        add("Есть у всех поддержавших", "Є в усіх, хто підтримав", "Every supporter has it");
        add("Загружаю шрифты", "Завантажую шрифти", "Loading fonts");
        add("заданий", "завдань", "quests");
        add("Выполни заданий китсу-коинов:", "Виконай завдань китсу-коїнів:", "Finish Kitsu coin quests:");
        add("Плакатный есть у всех поддержавших, Моно даётся за 50 выполненных заданий китсу-коинов. Остальные выдаются промокодами и в розыгрышах", "Плакатний є в усіх, хто підтримав, Моно дається за 50 виконаних завдань китсу-коїнів. Інші видаються промокодами й у розіграшах", "Supporters all have Poster, Mono comes after 50 finished Kitsu coin quests. The rest come from promo codes and giveaways");
        add("Не прочитано", "Не прочитано", "Unread");
        add("Шрифт ника", "Шрифт ніка", "Name font");
        add("Шрифт видят все, у кого KitsuneT. Один на ник, работает вместе с градиентом и значками", "Шрифт бачать усі, у кого KitsuneT. Один на нік, працює разом із градієнтом і значками", "Everyone with KitsuneT sees the font. One per name, it works together with the gradient and badges");
        add("Так тебя видят другие", "Так тебе бачать інші", "This is how others see you");
        add("Обычный", "Звичайний", "Regular");
        add("Этот шрифт дают промокодом или в розыгрыше", "Цей шрифт дають промокодом або в розіграші", "This font comes from a promo code or a giveaway");
        add("Плакатный есть у всех поддержавших. Остальные выдаются промокодами и в розыгрышах", "Плакатний є в усіх, хто підтримав. Інші видаються промокодами й у розіграшах", "Supporters all have Poster. The rest come from promo codes and giveaways");
        add("шрифт ника", "шрифт ніка", "name font");
        add("Анонимно", "Анонімно", "Anonymous");
        add("Твоего имени не будет в отправителе", "Твого імені не буде у відправнику", "Your name won't show as the sender");
        add("Аноним", "Анонім", "Anonymous");
        add("Подарить с маркета", "Подарувати з маркету", "Gift from the market");
        add("Подарок сразу уйдёт в этот профиль", "Подарунок одразу піде в цей профіль", "The gift goes to this profile right away");
        add("Подарки и китсу-коины включаются в «Смешнявках». Хочешь такие же? Включи", "Подарунки й китсу-коїни вмикаються у «Смішнявках». Хочеш такі самі? Увімкни", "Gifts and Kitsu coins live in Silly things. Want some too? Turn them on");
        add("Подарки и китсу-коины включены", "Подарунки й китсу-коїни увімкнено", "Gifts and Kitsu coins are on");
        add("Обменять на", "Обміняти на", "Trade for");
        add("ещё", "ще", "left");
        add("дн.", "дн.", "d");
        add("нажми ещё раз", "натисни ще раз", "tap again");
        add("Прошло больше 3 дней, обменять уже нельзя", "Минуло понад 3 дні, обміняти вже не можна", "More than 3 days have passed, it can't be traded now");
        add("Обмен подарка", "Обмін подарунка", "Gift traded in");
        add("Только тебе", "Лише тобі", "Only you");
        add("Виден всем", "Видно всім", "Everyone sees it");
        add("Показать", "Показати", "Show");
        add("Скрыть", "Сховати", "Hide");
        add("Подарок снова виден всем", "Подарунок знову видно всім", "Everyone can see the gift again");
        add("Подарок скрыт из профиля", "Подарунок сховано з профілю", "Gift hidden from your profile");
        add("Видимость", "Видимість", "Visibility");
        add("Носить можно только улучшенный подарок", "Носити можна лише покращений подарунок", "Only upgraded gifts can be worn");
        add("Этот подарок не коллекционный", "Цей подарунок не колекційний", "This gift isn't collectible");
        add("Подарки и китсу-коины", "Подарунки й китсу-коїни", "Gifts and Kitsu coins");
        add("Вкладка подарков в профилях, магазин и маркет подарков, китсу-коины за задания и обмен значков на коины.", "Вкладка подарунків у профілях, крамниця й маркет подарунків, китсу-коїни за завдання й обмін значків на коїни.", "A gifts tab on profiles, the gift shop and market, Kitsu coins for quests and trading badges for coins.");
        add("≈ цена", "≈ ціна", "≈ value");
        add("Владельцы", "Власники", "Owners");
        add("Войди в аккаунт TikTok", "Увійди в акаунт TikTok", "Sign in to TikTok");
        add("Все подарки", "Усі подарунки", "All gifts");
        add("Выбери свой улучшенный подарок, он сразу уйдёт в этот профиль", "Обери свій покращений подарунок, він одразу піде в цей профіль", "Pick one of your upgraded gifts, it goes to this profile right away");
        add("Выставить на маркет", "Виставити на маркет", "Put on the market");
        add("Дешевле", "Дешевші", "Cheapest");
        add("Дешевле всего", "Найдешевше", "Lowest");
        add("Дороже", "Дорожчі", "Priciest");
        add("Его купит любой, у кого хватит коинов", "Його купить будь-хто, кому вистачить коїнів", "Anyone with enough coins can buy it");
        add("Закрепить", "Закріпити", "Pin");
        add("Закрепить можно не больше 6 подарков", "Закріпити можна не більше 6 подарунків", "You can pin up to 6 gifts");
        add("Ищу…", "Шукаю…", "Searching…");
        add("Комиссия", "Комісія", "Fee");
        add("Любой узор", "Будь-який візерунок", "Any pattern");
        add("Любой фон", "Будь-яке тло", "Any backdrop");
        add("Маркет", "Маркет", "Market");
        add("Мои", "Мої", "Mine");
        add("На маркете пока ничего нет. Улучши подарок и выставь его первым", "На маркеті поки нічого немає. Покращ подарунок і виставь його першим", "Nothing on the market yet. Upgrade a gift and be the first to list it");
        add("на продаже", "на продажі", "listed");
        add("Не получилось загрузить маркет", "Не вдалося завантажити маркет", "Couldn't load the market");
        add("Не получилось найти", "Не вдалося знайти", "Couldn't find");
        add("Не получилось, попробуй позже", "Не вийшло, спробуй пізніше", "Didn't work, try later");
        add("ник", "нік", "username");
        add("Ник в TikTok", "Нік у TikTok", "TikTok username");
        add("Новые", "Нові", "Newest");
        add("Новый", "Новий", "New");
        add("Носить", "Носити", "Wear");
        add("Открепить", "Відкріпити", "Unpin");
        add("Передать", "Передати", "Transfer");
        add("Передать можно только улучшенный подарок. Улучши любой из своих, и он появится тут", "Передати можна лише покращений подарунок. Покращ будь-який зі своїх, і він з'явиться тут", "Only upgraded gifts can be transferred. Upgrade one of yours and it shows up here");
        add("Передать подарок", "Передати подарунок", "Transfer gift");
        add("По номеру", "За номером", "By number");
        add("Подарок выставлен на маркет", "Подарунок виставлено на маркет", "Gift listed on the market");
        add("Подарок передан", "Подарунок передано", "Gift transferred");
        add("Подарок снят", "Подарунок знято", "Gift taken off");
        add("Подарок теперь рядом с ником", "Подарунок тепер поруч із ніком", "The gift now sits next to your name");
        add("Подарок уже купили", "Подарунок уже купили", "Someone already bought it");
        add("Подарок уйдёт сразу, вернуть его сможет только новый владелец", "Подарунок піде одразу, повернути його зможе лише новий власник", "The gift leaves right away, only the new owner can give it back");
        add("Покупка на маркете", "Купівля на маркеті", "Market purchase");
        add("Получишь", "Отримаєш", "You get");
        add("Продаёт", "Продає", "Seller");
        add("Продажа на маркете", "Продаж на маркеті", "Market sale");
        add("Продан за", "Продано за", "Sold for");
        add("Продать", "Продати", "Sell");
        add("Продать подарок", "Продати подарунок", "Sell gift");
        add("С продажи", "З продажу", "Unlist");
        add("Сначала улучши подарок", "Спершу покращ подарунок", "Upgrade the gift first");
        add("Снят с продажи", "Знято з продажу", "Unlisted");
        add("Снять", "Зняти", "Take off");
        add("Сортировка", "Сортування", "Sort");
        add("Такого аккаунта нет", "Такого акаунта немає", "No such account");
        add("Улучшенный подарок можно отдать кому угодно", "Покращений подарунок можна віддати будь-кому", "An upgraded gift can go to anyone");
        add("Цена изменилась, обнови маркет", "Ціна змінилася, онови маркет", "The price changed, refresh the market");
        add("Цена от 10 коинов", "Ціна від 10 коїнів", "Price from 10 coins");
        add("Это твой аккаунт", "Це твій акаунт", "That's your account");
        add("Этот профиль", "Цей профіль", "This profile");
        add("Подарок улучшен", "Подарунок покращено", "Gift upgraded");
        add("Подарить подарок", "Подарувати подарунок", "Give a gift");
        add("У тебя", "У тебе", "You have");
        add("Подарок сразу уйдёт в этот профиль.", "Подарунок одразу піде в цей профіль.", "The gift goes straight to this profile.");
        add("Подпись (необязательно)", "Підпис (необов'язково)", "Caption (optional)");
        add("Подпись нельзя будет поменять после покупки.", "Підпис не можна буде змінити після купівлі.", "The caption can't be changed after buying.");
        add("Купить", "Купити", "Buy");
        add("Коллекционный подарок", "Колекційний подарунок", "Collectible gift");
        add("Подарок", "Подарунок", "Gift");
        add("Купить за", "Купити за", "Buy for");
        add("Подарить за", "Подарувати за", "Give for");
        add("без лимита", "без ліміту", "unlimited");
        add("промокод", "промокод", "promo code");
        add("Подарок сразу уйдёт в этот профиль. Подпись поменять будет нельзя.", "Подарунок одразу піде в цей профіль. Підпис змінити не можна.", "The gift goes straight to this profile. The caption can't be changed.");
        add("От", "Від", "From");
        add("Задания", "Завдання", "Quests");
        add("Обмен", "Обмін", "Trade");
        add("Значки и рамки на коины", "Значки й рамки на коїни", "Badges and frames for coins");
        add("Обменивать пока нечего. Значок саппортера на коины не меняется", "Обмінювати поки нічого. Значок саппортера на коїни не міняється", "Nothing to trade yet. The supporter badge can't be traded");
        add("Последние", "Останні", "Recent");
        add("Не получилось загрузить", "Не вдалося завантажити", "Could not load");
        add("Продолжать с места остановки",
                "Продовжувати з місця зупинки",
                "Resume where you left off");
        add("Значок под камерой",
                "Значок під камерою",
                "Camera cutout badge");
        add("Круглая иконка KitsuneT под вырезом камеры: на экране её не видно, а на скриншотах остаётся",
                "Кругла іконка KitsuneT під вирізом камери: на екрані її не видно, а на скриншотах залишається",
                "Round KitsuneT icon hidden under the camera cutout: invisible on screen, visible on screenshots");
        add("Профиль",
                "Профіль",
                "Profile");
        add("Лента и видео",
                "Стрічка та відео",
                "Feed and video");
        add("Инструменты",
                "Інструменти",
                "Tools");
        add("О проекте",
                "Про проєкт",
                "About");
        add("Плагины",
                "Плагіни",
                "Plugins");
        add("Серии и уведомления",
                "Серії та сповіщення",
                "Streaks and notifications");
        add("Акцент меняет цвет кнопок и вкладок. Тема и шрифты отдельно.",
                "Акцент змінює колір кнопок і вкладок. Тема й шрифти окремо.",
                "The accent recolours buttons and tabs. Theme and fonts are separate.");
        add("Значки и градиент на ник. Сначала надо один раз подтвердить аккаунт.",
                "Значки й градієнт на нік. Спершу треба один раз підтвердити акаунт.",
                "Badges and a gradient name. Confirm the account once first.");
        add("Удержание «Отправить» открывает скачивание и перемотку, удержание края видео ускоряет его.",
                "Утримання «Надіслати» відкриває завантаження й перемотування, утримання краю відео пришвидшує його.",
                "Hold Share for downloading and seeking; hold the edge of a video to speed it up.");
        add("Скачивание, копии настроек, диагностика и журнал.",
                "Завантаження, копії налаштувань, діагностика й журнал.",
                "Downloads, settings backups, diagnostics and the diary.");
        add("Здесь находятся версия мода, обновления, журнал и участники.",
                "Тут версія мода, оновлення, журнал і учасники.",
                "The mod's version, updates, the diary and the people behind it.");
        add("Магазин и настройки плагинов. Ставь только те, которым доверяешь.",
                "Магазин і налаштування плагінів. Став лише ті, яким довіряєш.",
                "Plugin store and settings. Install only what you trust.");
        add("Автопродление серий и уведомления мода.",
                "Автопродовження серій і сповіщення мода.",
                "Streaks kept going on their own, and the mod's notifications.");
        add("Понятно",
                "Зрозуміло",
                "Got it");
        add("Акцент, тема и шрифты",
                "Акцент, тема та шрифти",
                "Accent, theme and fonts");
        add("Значки, градиент и аккаунт",
                "Значки, градієнт і акаунт",
                "Badges, gradient and account");
        add("Просмотр, кнопки, защита экрана и регион",
                "Перегляд, кнопки, захист екрана та регіон",
                "Viewing, buttons, screen protection and region");
        add("Скачивание, копии и диагностика",
                "Завантаження, копії та діагностика",
                "Downloads, backups and diagnostics");
        add("Версия, обновления и участники",
                "Версія, оновлення та учасники",
                "Version, updates and people");
        add("Магазин и установленные",
                "Магазин і встановлені",
                "The store and what is installed");
        add("Серии и уведомления",
                "Серії та сповіщення",
                "Streaks and notifications");
        add("Защита экрана",
                "Захист екрана",
                "Screen protection");
        add("Потяните вниз, чтобы закрыть",
                "Потягніть униз, щоб закрити",
                "Pull down to close");
        add("Каталог ещё не подключён",
                "Каталог ще не підключено",
                "No catalog connected yet");
        add("Подключить каталог",
                "Підключити каталог",
                "Connect a catalog");
        add("Каталог · изменить адрес",
                "Каталог · змінити адресу",
                "Catalog · change the address");
        add("Обновление…",
                "Оновлення…",
                "Refreshing…");
        add("Обновить",
                "Оновити",
                "Refresh");
        add("В каталоге пока пусто",
                "У каталозі поки порожньо",
                "The catalog is empty for now");
        add("Скачанные плагины остаются выключенными, пока вы их не включите.",
                "Завантажені плагіни лишаються вимкненими, доки ви їх не ввімкнете.",
                "Downloaded plugins stay off until you switch them on.");
        add("Магазин плагинов",
                "Магазин плагінів",
                "Plugin store");
        add("SHA-256 файла не совпадает с каталогом",
                "SHA-256 файлу не збігається з каталогом",
                "The file's SHA-256 does not match the catalog");
        add("ID плагина отличается от каталога",
                "ID плагіна відрізняється від каталогу",
                "The plugin's ID is not the one in the catalog");
        add("Каталог плагинов",
                "Каталог плагінів",
                "Plugin catalog");
        add("Каталог KitsuneT подключён по умолчанию. Можно указать другой HTTPS JSON-каталог; пустой адрес отключает магазин.",
                "Каталог KitsuneT підключено за замовчуванням. Можна вказати інший HTTPS JSON-каталог; порожня адреса вимикає магазин.",
                "KitsuneT's catalog is connected by default. You can give another HTTPS JSON catalog; an empty address switches the store off.");
        add("Серии",
                "Серії",
                "Streaks");
        add("Серия ждёт продления",
                "Серія чекає на продовження",
                "A streak is waiting");
        add("Откройте TikTok: автопродление сработает сразу",
                "Відкрийте TikTok: автопродовження спрацює одразу",
                "Open TikTok: it will be kept alive straight away");
        add("Автопродление выключено",
                "Автопродовження вимкнено",
                "Keeping streaks alive is off");
        add("точный будильник не разрешён (Android 12+: «Будильники и напоминания»)",
                "точний будильник не дозволено (Android 12+: «Будильники та нагадування»)",
                "exact alarms are not allowed (Android 12+: Alarms & reminders)");
        add("экономия батареи не отключена для приложения",
                "економію батареї не вимкнено для застосунку",
                "battery saving is still on for the app");
        add("уведомления приложения выключены",
                "сповіщення застосунку вимкнено",
                "the app's notifications are off");
        add("время не выбрано",
                "час не вибрано",
                "no time chosen");
        add("Готово: отправка в ",
                "Готово: надсилання о ",
                "Ready: sending at ");
        add("Проверьте: ",
                "Перевірте: ",
                "Check: ");
        add("Состояние неизвестно",
                "Стан невідомий",
                "State unknown");
        add("Когда серия ждёт продления",
                "Коли серія чекає на продовження",
                "When a streak is waiting");
        add("В %02d:%02d",
                "О %02d:%02d",
                "At %02d:%02d");
        add("Время автопродления",
                "Час автопродовження",
                "Time to keep streaks alive");
        add("В выбранное время устройства — одна отправка в день друзьям с действующим огоньком. Для точного запуска в фоне разрешите будильники и работу без ограничений батареи.",
                "У вибраний час пристрою — одне надсилання на день друзям із чинним вогником. Для точного запуску у фоні дозвольте будильники й роботу без обмежень батареї.",
                "At the chosen time on this device, one send a day to friends with a live flame. For it to run on time in the background, allow alarms and unrestricted battery use.");
        add("Без расписания",
                "Без розкладу",
                "No schedule");
        add("Обновление KitsuneT",
                "Оновлення KitsuneT",
                "KitsuneT update");
        add(" с",
                " с",
                " s");
        add("Графити",
                "Графіті",
                "Graffiti");
        add("Блестящий",
                "Блискучий",
                "Shiny");
        add("Косплей на ТикТок",
                "Косплей на ТікТок",
                "TikTok cosplay");
        add("Глитч",
                "Глітч",
                "Glitch");
        add("Точечная",
                "Крапкова",
                "Dotted");
        add("Терминал",
                "Термінал",
                "Terminal");
        add("Гламурная",
                "Гламурна",
                "Glamour");
        add("Толстый тилкайо",
                "Товстий тілкайо",
                "Fat tilcayo");
        // 2.3.1: the mailbox
        add("Автор SkyTok: анимации интерфейса и другое",
                "Автор SkyTok: анімації інтерфейсу та інше",
                "Made SkyTok: interface animations and more");
        // 2.4
        add("В папке пока пусто. Удерживайте диалог и выберите «Добавить в папку»",
                "У папці поки порожньо. Утримуйте діалог і виберіть «Додати в папку»",
                "The folder is empty for now. Hold a chat and choose \"Add to folder\"");
        add("Добавить в папку",
                "Додати в папку",
                "Add to folder");
        add("Новая папка",
                "Нова папка",
                "New folder");
        add("Название папки",
                "Назва папки",
                "Folder name");
        add("Создать",
                "Створити",
                "Create");
        add("Введите название",
                "Введіть назву",
                "Enter a name");
        add("Папок может быть не больше 12",
                "Папок може бути не більше 12",
                "There can be no more than 12 folders");
        add("Добавлено в папку «",
                "Додано в папку «",
                "Added to folder \"");
        add("Папка создана: ",
                "Папку створено: ",
                "Folder created: ");
        add("Убрано из папки «",
                "Прибрано з папки «",
                "Removed from folder \"");
        add("Чатов в папке: ",
                "Чатів у папці: ",
                "Chats in folder: ");
        add("Переименовать",
                "Перейменувати",
                "Rename");
        add("Состав папки",
                "Склад папки",
                "Folder contents");
        add("Удалить папку",
                "Видалити папку",
                "Delete folder");
        add("Чаты останутся на месте",
                "Чати залишаться на місці",
                "The chats stay where they are");
        add("В папке нет чатов. Удерживайте диалог в списке и выберите «Добавить в папку».",
                "У папці немає чатів. Утримуйте діалог у списку й виберіть «Додати в папку».",
                "No chats in the folder. Hold a chat in the list and choose \"Add to folder\".");
        add("Звонок",
                "Дзвінок",
                "Call");
        add("В избранное",
                "До обраного",
                "To favourites");
        add("Поздоровайтесь с ",
                "Привітайтеся з ",
                "Say hi to ");
        add("Слова рекламы",
                "Слова реклами",
                "Advert words");
        add("Видео, в описании которого есть такое слово, скрывается, а где его произносят в субтитрах — пропускается. По одному слову или фразе в строке.",
                "Відео, в описі якого є таке слово, приховується, а де його вимовляють у субтитрах — пропускається. По одному слову чи фразі в рядку.",
                "A video with such a word in its description is hidden, and where it is said in the subtitles that part is skipped. One word or phrase per line.");
        add("Например: ggdrop, промокод",
                "Наприклад: ggdrop, промокод",
                "For example: ggdrop, promo code");
        add("Встроенный список",
                "Вбудований список",
                "Built-in list");
        add("Встроенные",
                "Вбудовані",
                "Built-in");
        add("Сохранено. Сработает с новыми видео.",
                "Збережено. Спрацює з новими відео.",
                "Saved. It works from the next videos.");
        add("Android спросит про микрофон: так мод слышит музыку TikTok. Сам микрофон не включается",
                "Android запитає про мікрофон: так мод чує музику TikTok. Сам мікрофон не вмикається",
                "Android will ask about the microphone: that is how the mod hears TikTok's music. The microphone itself is not turned on");
        add("Без этого разрешения вибрация в ритм не работает",
                "Без цього дозволу вібрація в ритм не працює",
                "Beat vibration does not work without this permission");
        add("Свои слова и встроенный список",
                "Свої слова і вбудований список",
                "Your own words and the built-in list");
        add("Эффект прокрутки",
                "Ефект прокручування",
                "Scroll effect");
        add("Сила эффекта",
                "Сила ефекту",
                "Effect strength");
        add("Сбросить подтверждение?", "Скинути підтвердження?", "Reset the proof?");
        add("Аккаунт придётся подтвердить заново. Значки и градиент останутся.",
                "Акаунт доведеться підтвердити знову. Значки й градієнт залишаться.",
                "The account will have to be proved again. Badges and the gradient stay.");
        add("Сбросить", "Скинути", "Reset");
        add("значок", "значок", "badge");
        add("рамка", "рамка", "frame");
        add("Код активирован! Ты получил:", "Код активовано! Ти отримав:", "Code redeemed! You got:");
        add("Такого кода нет. Проверь, что ввёл его правильно.", "Такого коду немає. Перевір, чи правильно ввів.", "No such code. Check that you typed it right.");
        add("Ты уже активировал этот код.", "Ти вже активував цей код.", "You have already redeemed this code.");
        add("У этого кода закончились активации.", "У цього коду закінчилися активації.", "This code has no uses left.");
        add("Слишком много неверных кодов. Попробуй через час.", "Забагато неправильних кодів. Спробуй за годину.", "Too many wrong codes. Try again in an hour.");
        add("Не получилось связаться с сервером. Попробуй ещё раз.", "Не вдалося зв'язатися з сервером. Спробуй ще раз.", "Could not reach the server. Try again.");
        add("Сначала подтверди аккаунт: настройки KitsuneT, Профиль, Значки.", "Спершу підтверди акаунт: налаштування KitsuneT, Профіль, Значки.", "Prove your account first: KitsuneT settings, Profile, Badges.");
        add("Готовлю твою ссылку...", "Готую твоє посилання...", "Making your link...");
        add("Не получилось получить ссылку. Попробуй позже.", "Не вдалося отримати посилання. Спробуй пізніше.", "Could not get the link. Try later.");
        add("Чат только для тех, у кого есть значок саппортера.", "Чат лише для тих, у кого є значок саппортера.", "The chat is only for supporter badge holders.");
        add("Вступить в чат", "Вступити в чат", "Join the chat");
        add("Подарочный код", "Подарунковий код", "Gift code");
        add("Введи код и получи то, что к нему привязано", "Введи код і отримай те, що до нього прив'язано", "Enter a code to get what comes with it");
        add("Сначала подтверди аккаунт, код привяжется к нему.", "Спершу підтверди акаунт, код прив'яжеться до нього.", "Prove your account first, the code will be tied to it.");
        add("Введи код целиком, например ABCD-EFGH-JKLM. Один код можно активировать один раз.", "Введи код повністю, наприклад ABCD-EFGH-JKLM. Один код можна активувати один раз.", "Type the whole code, like ABCD-EFGH-JKLM. Each code works once per person.");
        add("Активировать", "Активувати", "Redeem");
        add("В коде не меньше 4 знаков.", "У коді щонайменше 4 знаки.", "A code has at least 4 characters.");
        add("Проверяю код...", "Перевіряю код...", "Checking the code...");
        add("Подарок получен", "Подарунок отримано", "Gift received");
        add("Быстрые настройки", "Швидкі налаштування", "Quick settings");
        add("Режим производительности", "Режим продуктивності", "Performance mode");
        add("Убирает живое размытие, вращение аватарок, градиенты и тяжёлую анимацию. Помогает, когда телефон греется или TikTok тормозит.",
                "Прибирає живе розмиття, обертання аватарок, градієнти й важку анімацію. Допомагає, коли телефон гріється або TikTok гальмує.",
                "Turns off live blur, spinning avatars, gradients and heavy animation. Helps when the phone heats up or TikTok stutters.");
        add("Куски, где автор что-то рекламирует, пропускаются сами, а вернуться можно кнопкой «Вернуть».",
                "Шматки, де автор щось рекламує, пропускаються самі, а повернутися можна кнопкою «Повернути».",
                "Parts where the author advertises something are skipped, and «Back» returns to them.");
        add("Все настройки KitsuneT", "Усі налаштування KitsuneT", "All KitsuneT settings");
        add("Глубина при прокрутке",
                "Глибина під час прокручування",
                "Depth while scrolling");
        add("Вибрация в ритм музыки",
                "Вібрація в ритм музики",
                "Vibrate to the music");
        add("Вибрировать на",
                "Вібрувати на",
                "Vibrate on");
        add("Сила вибрации",
                "Сила вібрації",
                "Vibration strength");
        add("Режим Ambient",
                "Режим Ambient",
                "Ambient mode");
        add("Полосы вокруг видео светятся его же цветами, как в YouTube.",
                "Смуги навколо відео світяться його ж кольорами, як у YouTube.",
                "The bars around a video glow in its own colours, like on YouTube.");
        add("Играть",
                "Грати",
                "Play");
        add("Пропадают лента «Для вас» и кнопка «Главная» внизу. TikTok открывается на соседней вкладке. Выключите, и всё вернётся.",
                "Зникають стрічка «Для вас» і кнопка «Головна» внизу. TikTok відкривається на сусідній вкладці. Вимкніть, і все повернеться.",
                "The For You feed and the Home button at the bottom are gone. TikTok opens on the next tab. Turn it off and everything is back.");
        add("Пружинящие кнопки",
                "Пружні кнопки",
                "Springy buttons");
        add("«Подписаться» подпрыгивает",
                "«Підписатися» підстрибує",
                "\"Follow\" bounces");
        add("Плавное появление комментариев и чатов",
                "Плавна поява коментарів і чатів",
                "Comments and chats ease in");
        add("Идея из SkyTok.",
                "Ідея з SkyTok.",
                "An idea from SkyTok.");
        add("Не отправлять просмотры видео",
                "Не надсилати перегляди відео",
                "Do not send video views");
        add("Приватность",
                "Приватність",
                "Privacy");
        add("Что TikTok узнаёт о вас: призрак, замок на вход и ссылки без меток слежки.",
                "Що TikTok дізнається про вас: привид, замок на вхід і посилання без міток стеження.",
                "What TikTok learns about you: ghost mode, the entry lock and links without tracking.");
        add("Призрак, замок и чистые ссылки",
                "Привид, замок і чисті посилання",
                "Ghost, lock and clean links");
        add("MD3 чат",
                "MD3 чат",
                "MD3 chat");
        add("Ambient",
                "Ambient",
                "Ambient");
        add("Без рекомендаций",
                "Без рекомендацій",
                "No recommendations");
        add("Ни ленты «Для вас», ни кнопки «Главная»",
                "Ні стрічки «Для вас», ні кнопки «Головна»",
                "No For You feed and no Home button");
        add("Анимации интерфейса",
                "Анімації інтерфейсу",
                "Interface animations");
        add("Кнопки пружинят, списки плавно появляются",
                "Кнопки пружинять, списки плавно з'являються",
                "Buttons spring, lists ease in");
        add("Переписка в формах Material 3",
                "Листування у формах Material 3",
                "Chats in Material 3 shapes");
        add("Файл обновления пуст.",
                "Файл оновлення порожній.",
                "The update file is empty.");
        add("Сервер вернул файл, который не является APK.",
                "Сервер повернув файл, який не є APK.",
                "The server returned a file that is not an APK.");
        add("В APK нет версии для процессора этого телефона.",
                "У APK немає версії для процесора цього телефону.",
                "The APK has no build for this phone's processor.");
        add("Файл обновления повреждён. Повторите загрузку.",
                "Файл оновлення пошкоджено. Повторіть завантаження.",
                "The update file is damaged. Download it again.");
        add("Этот файл не является обновлением установленного приложения.",
                "Цей файл не є оновленням встановленого застосунку.",
                "This file is not an update of the installed app.");
        add("Обновление требует более новой версии Android.",
                "Оновлення потребує новішої версії Android.",
                "The update needs a newer version of Android.");
        add("Сервер предложил более старую сборку приложения.",
                "Сервер запропонував старішу збірку застосунку.",
                "The server offered an older build of the app.");
        add("Подпись обновления отличается от установленной сборки. Нужен APK с той же подписью.",
                "Підпис оновлення відрізняється від встановленої збірки. Потрібен APK з тим самим підписом.",
                "The update's signature differs from the installed build. An APK with the same signature is needed.");
        add("Басы",
                "Баси",
                "Bass");
        add("Весь ритм",
                "Весь ритм",
                "The whole beat");
        add("Слабо",
                "Слабко",
                "Weak");
        add("Средне",
                "Середньо",
                "Medium");
        add("Сильно",
                "Сильно",
                "Strong");
        add("Мягко",
                "М'яко",
                "Soft");
        add("Обычно",
                "Звичайно",
                "Normal");
        add("Без эффекта",
                "Без ефекту",
                "No effect");
        add("Куб",
                "Куб",
                "Cube");
        add("Глубина",
                "Глибина",
                "Depth");
        add("Стопка",
                "Стос",
                "Stack");
        add("Отдаление",
                "Віддалення",
                "Zoom out");
        add("Наклон",
                "Нахил",
                "Tilt");
        add("Затухание",
                "Згасання",
                "Fade");
        add("Почтовый ящик",
                "Поштова скринька",
                "Mailbox");
        add("Новое письмо в почтовом ящике KitsuneT",
                "Новий лист у поштовій скриньці KitsuneT",
                "New letter in the KitsuneT mailbox");
        add("Писем пока нет. Когда Нарезанный что-нибудь напишет, оно придёт сюда.",
                "Листів поки немає. Коли Нарезаний щось напише, воно прийде сюди.",
                "No letters yet. When Narezany writes something, it will arrive here.");
        add("Новое",
                "Нове",
                "New");
        add("Админка",
                "Адмінка",
                "Admin");
        add("Написать письмо",
                "Написати лист",
                "Write a letter");
        add("Отправленные",
                "Надіслані",
                "Sent");
        add("Кому: id аккаунтов через пробел, пусто значит всем. Версия: например 2.3, пусто значит всем. Срок в днях, пусто значит навсегда.",
                "Кому: id акаунтів через пробіл, порожньо означає всім. Версія: наприклад 2.3, порожньо означає всім. Строк у днях, порожньо означає назавжди.",
                "To: account ids separated by spaces, empty means everyone. Version: for example 2.3, empty means everyone. Days to keep, empty means forever.");
        add("Кому (пусто = всем)",
                "Кому (порожньо = всім)",
                "To (empty = everyone)");
        add("Заголовок",
                "Заголовок",
                "Title");
        add("Текст письма",
                "Текст листа",
                "Letter text");
        add("Подпись",
                "Підпис",
                "Signature");
        add("Версия (пусто = все)",
                "Версія (порожньо = всі)",
                "Version (empty = all)");
        add("Срок в днях (пусто = навсегда)",
                "Строк у днях (порожньо = назавжди)",
                "Days (empty = forever)");
        add("Письмо пустое",
                "Лист порожній",
                "The letter is empty");
        add("Кому: только цифры id",
                "Кому: лише цифри id",
                "To: digits of ids only");
        add("Письмо отправлено",
                "Лист надіслано",
                "Letter sent");
        add("Пока ничего не отправлено.",
                "Поки нічого не надіслано.",
                "Nothing sent yet.");
        add("всем",
                "всім",
                "everyone");
        add("Удалить письмо?",
                "Видалити лист?",
                "Delete the letter?");
        add("Оно пропадёт из почтовых ящиков у всех.",
                "Він зникне з поштових скриньок у всіх.",
                "It will disappear from everyone's mailbox.");
        add("Нарезанный",
                "Нарезаний",
                "Narezany");
        add("H.264 для слабых телефонов", "H.264 для слабких телефонів", "H.264 for weak phones");
        add("Антивыгорание", "Антивигорання", "Anti burn-in");
        add("Быстрые параметры", "Швидкі параметри", "Quick settings");
        add("Быстрый режим", "Швидкий режим", "Fast mode");
        add("Внешний вид", "Зовнішній вигляд", "Appearance");
        add("Если в моде что-то сломалось, KitsuneT сам скачивает маленькое исправление и ставит его, без новой версии. Каждое исправление подписано ключом автора: подделанное мод не примет.\n\nЕсли выключить, исправления не скачиваются, а уже поставленные удаляются.",
                "Якщо в моді щось зламалося, KitsuneT сам завантажує маленьке виправлення й ставить його, без нової версії. Кожне виправлення підписане ключем автора: підроблене мод не прийме.\n\nЯкщо вимкнути, виправлення не завантажуються, а вже встановлені видаляються.",
                "If something in the mod breaks, KitsuneT downloads a small fix and applies it by itself, without a new version. Every fix is signed with the author's key: the mod rejects a forged one.\n\nTurn this off and no fixes are downloaded, and the ones already applied are removed.");
        add("Заплатки", "Латки", "Hotfixes");
        add("Значки, градиент ника и аккаунт", "Значки, градієнт ніка та акаунт", "Badges, name gradient and account");
        add("Значок", "Значок", "Icon");
        add("Значок приложения", "Значок застосунку", "App icon");
        add("Импорт", "Імпорт", "Import");
        add("Импорт настроек", "Імпорт налаштувань", "Import settings");
        add("Качество видео", "Якість відео", "Video quality");
        add("Кнопка «Не интересно»", "Кнопка «Не цікаво»", "\"Not interested\" button");
        add("Наверх", "Вгору", "To the top");
        add("Найти параметр", "Знайти параметр", "Find a setting");
        add("Настроить", "Налаштувати", "Set up");
        add("Не получилось открыть картинку", "Не вдалося відкрити картинку", "Couldn't open the picture");
        add("О версии", "Про версію", "About this version");
        add("Облегчает мод для слабых телефонов. Стекло и Fluent рисуются без живого размытия, градиент Вайс-Сити становится ровным цветом, выключаются вращение аватарок, размытие движения и анимации интерфейса, а Ambient и поиск рекламы по звуку по умолчанию выключены.\n\nНа телефонах, которые умеют только 32 бита, режим включён сам, но его можно выключить. Часть изменений применится после перезапуска.",
                "Полегшує мод для слабких телефонів. Скло й Fluent малюються без живого розмиття, градієнт Вайс-Сіті стає рівним кольором, вимикаються обертання аватарок, розмиття руху й анімації інтерфейсу, а Ambient і пошук реклами за звуком типово вимкнені.\n\nНа телефонах, які вміють лише 32 біти, режим увімкнений сам, але його можна вимкнути. Частина змін застосується після перезапуску.",
                "Makes the mod lighter for weak phones. Glass and Fluent are drawn without live blur, the Vice City gradient becomes a flat colour, avatar spinning, motion blur and interface animations are turned off, and Ambient and listening for ads are off by default.\n\nOn phones that can only run 32-bit, this mode is on by itself, but it can be turned off. Some changes apply after a restart.");
        add("Общение", "Спілкування", "Messaging");
        add("Подтверждаю аккаунт, это займёт до минуты", "Підтверджую акаунт, це займе до хвилини", "Verifying the account, this takes up to a minute");
        add("Поиск", "Пошук", "Search");
        add("Проверить", "Перевірити", "Check");
        add("Проверить обновления", "Перевірити оновлення", "Check for updates");
        add("Промокод", "Промокод", "Promo code");
        add("Своя", "Своя", "Custom");
        add("Точки по краям экрана двигаются вместе с машиной, как на iPhone. Глазам становится понятно, что ты едешь, и меньше укачивает.",
                "Точки по краях екрана рухаються разом з машиною, як на iPhone. Очам стає зрозуміло, що ти їдеш, і менше заколисує.",
                "Dots along the screen edges move with the car, like on iPhone. Your eyes can tell you're moving, so you get less carsick.");
        add("Укачивание", "Заколисування", "Motion sickness");
        add("Функции", "Функції", "Features");
        add("Экспорт настроек", "Експорт налаштувань", "Export settings");
        add("включено", "увімкнено", "on");
        add("выключено", "вимкнено", "off");
        add("Привязать к Margy ID", "Прив’язати до Margy ID", "Link to Margy ID");
        add("Единый аккаунт Margy и значок в профиль", "Єдиний акаунт Margy і значок у профіль", "Single Margy account and a profile badge");
        add("Управление Margy ID", "Керування Margy ID", "Manage Margy ID");
        add("Margy ID деактивирован · нажми для управления", "Margy ID деактивовано · натисни для керування", "Margy ID deactivated · tap to manage");
        add("Открываю Margy ID…", "Відкриваю Margy ID…", "Opening Margy ID…");
        add("Не получилось связаться с Margy ID. Попробуй позже.", "Не вдалося зв’язатися з Margy ID. Спробуй пізніше.", "Couldn't reach Margy ID. Try again later.");
        add("Выбрать фото", "Вибрати фото", "Choose photo");
        add("Не удалось открыть внешнюю ссылку", "Не вдалося відкрити зовнішнє посилання", "Couldn't open external link");
        add("Привязать аккаунт TikTok к Margy ID. Единый аккаунт для сервисов Margy, значок выдаётся сразу после привязки.",
                "Прив’язати акаунт TikTok до Margy ID. Єдиний акаунт для сервісів Margy, значок видається одразу після прив’язки.",
                "Link your TikTok account to Margy ID. A single account for Margy services, with the badge granted right away.");
    }
}
