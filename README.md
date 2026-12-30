# Take Your Brain

**Русский** · [English](#english)

Приложение для Android, которое помогает меньше отвлекаться на телефон. Вы сами решаете, сколько времени давать каждому приложению.

- **Правила:** лимит на день (отдельно на будни и выходные), расписание или полная блокировка.
- **Ч/б режим (бета):** вместо блокировки по лимиту или расписанию экран становится чёрно-белым, а приложение остаётся открытым.
  Включается в Настройки → Дополнительно → Бета-функции. Нужно одно разрешение: его можно выдать без компьютера через
  приложение [Shizuku](https://shizuku.rikka.app/) или с компьютера командой
  `adb shell pm grant com.takeyourbrain.app android.permission.WRITE_SECURE_SETTINGS`.
- **Части приложений:** можно закрыть только Shorts в YouTube (и в YouTube Morphe) или Reels в Instagram, а остальное оставить.
- **Фокус:** выбранные приложения заблокированы на нужное время.
- **Банк времени:** неиспользованные минуты лимита копятся. Кончился лимит — приложение закрывается, а взять время
  из банка можно кнопкой. В какие дни это разрешено, вы выбираете сами (по умолчанию суббота и воскресенье).
- **Дерево:** подрастает за каждый день без превышения лимитов. За 7 дней вырастает и даёт 25 монет — их можно потратить
  на лишний час в банке. Сорвались — дерево погибает и растёт заново. Есть виджет.
- **Дела:** свои списки задач с любыми названиями (напоминания, перетаскивание), ежедневник на неделю, покупки и фокус.
  Плитки можно переставлять и прятать.
- **Статистика:** время за день и за 7 дней.
- **PIN-код:** правила нельзя поменять в момент слабости.

Все данные остаются на телефоне: у приложения нет доступа к интернету, нет рекламы и учётных записей.
[Политика конфиденциальности](docs/privacy-policy.html).

## Установка

Нужен Android 13 или новее.

1. Откройте [последний выпуск](../../releases/latest) и скачайте файл `TakeYourBrain-….apk`.
2. Откройте скачанный файл. Телефон спросит, можно ли ставить приложения из этого источника (браузера или «Файлов») — разрешите.
3. Запустите Take Your Brain, помощник проведёт по разрешениям.
4. **Служба специальных возможностей.** Android защищает её у приложений не из магазина, и сначала включить её не получится — появится окно «Ограниченная настройка». Тогда:
   - Настройки телефона → Приложения → Take Your Brain;
   - меню ⋮ в правом верхнем углу → «Разрешить ограниченные настройки» и подтвердите;
   - вернитесь в Take Your Brain и включите службу ещё раз.
5. На Samsung и других телефонах с жёсткой экономией заряда: Настройки → Приложения → Take Your Brain → Батарея → «Без ограничений». Иначе телефон может усыпить защиту.

Обновление: скачайте новый APK и установите поверх, данные сохранятся.

PIN-код сбросить нельзя — только удалив приложение вместе с правилами. Так задумано, чтобы защиту нельзя было легко обойти.

## Связь

takeyourbrain067@gmail.com

---

<a id="english"></a>

# Take Your Brain (English)

An Android app that helps you get less distracted by your phone. You decide how much time each app gets.

- **Rules:** a daily limit (separate for weekdays and weekends), a schedule or a full block.
- **Grayscale mode (beta):** instead of blocking by the limit or the schedule, the screen turns black and white and the app stays open.
  Turn it on in Settings → More → Beta features. It needs one permission: grant it without a computer through the
  [Shizuku](https://shizuku.rikka.app/) app, or from a computer with
  `adb shell pm grant com.takeyourbrain.app android.permission.WRITE_SECURE_SETTINGS`.
- **Parts of apps:** block only Shorts in YouTube (and YouTube Morphe) or Reels in Instagram and keep the rest.
- **Focus:** chosen apps stay blocked for the time you pick.
- **Time bank:** unused limit minutes are saved up. When the limit runs out the app closes, and you can take time
  from the bank with a button. You choose the days when this is allowed (Saturday and Sunday by default).
- **Tree:** grows a little every day you stay within your limits. In 7 days it is fully grown and gives 25 coins — spend them
  on an extra hour in the bank. Break a limit and the tree dies and starts again. There is a widget.
- **To-do:** your own task lists with any names (reminders, drag to reorder), a weekly planner, shopping and focus.
  Tiles can be rearranged and hidden.
- **Statistics:** time for the day and for 7 days.
- **PIN:** rules cannot be changed in a weak moment.

All data stays on your phone: the app has no internet access, no ads and no accounts.
[Privacy policy](docs/privacy-policy.html).

## Installing

Android 13 or newer is required.

1. Open the [latest release](../../releases/latest) and download `TakeYourBrain-….apk`.
2. Open the downloaded file. The phone asks whether apps from this source (the browser or Files) may be installed — allow it.
3. Start Take Your Brain, the setup guide walks you through the permissions.
4. **Accessibility service.** Android protects it for apps that do not come from a store, so at first it cannot be turned on — a "Restricted setting" window appears. Then:
   - phone Settings → Apps → Take Your Brain;
   - the ⋮ menu in the top right corner → "Allow restricted settings", and confirm;
   - go back to Take Your Brain and turn the service on again.
5. On Samsung and other phones with strict battery saving: Settings → Apps → Take Your Brain → Battery → "Unrestricted". Otherwise the phone may put the protection to sleep.

Updating: download the new APK and install it over the old one, your data is kept.

The PIN cannot be reset — only by deleting the app together with its rules. This is on purpose, so the protection cannot be bypassed easily.

## Contact

takeyourbrain067@gmail.com
