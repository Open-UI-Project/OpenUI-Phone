# Open UI Phone 📱 (v2.0.1)

<p align="center">
  <img src="openuiproject/openuiproject.png" width="128" height="128" alt="Open UI Project Logo" />
</p>

<p align="center">
  <b>Современное, эстетичное и приватное приложение для звонков в стиле Samsung One UI 8.5.</b><br />
  <b>Modern, stylish, and privacy-focused Android dialer application in Samsung One UI 8.5 style.</b><br /><br />
  Разработано в рамках экосистемы <b><a href="https://github.com/Open-UI-Project">Open UI Project</a></b>.
</p>

---

## 🇷🇺 Русский язык

### 🌟 О проекте

**Open UI Phone** (v2.0.1) — это открытое приложение для звонков (диалер) на Android, созданное с акцентом на плавность, минимализм и удобство в стиле **Samsung One UI 8.5**. 

Приложение спроектировано как полностью независимое, чистое и открытое решение без проприетарных сервисов Google, без скрытой аналитики и без встроенной рекламы.

### 🛡️ Полная приватность и защита данных

> **МЫ НЕ СОБИРАЕМ И НЕ ПЕРЕДАЕМ ВАШИ ЛИЧНЫЕ ДАННЫЕ.**

- **Локальное хранение:** Ваши контакты, журнал вызовов, истории звонков и все персональные записи находятся исключительно на вашем устройстве.
- **Без аналитики и телеметрии:** В приложении полностью отсутствуют трекеры, системы сбора логов (SDK типа Firebase Analytics, AppMetrica и т.д.) или внешние серверы.
- **Оператор сотовой связи:** При совершении звонка оператор сотовой связи видит только стандартное сопряжение по протоколу GSM/VoLTE (номер телефона и время). Оператор **не имеет никакого доступа** к названию приложения, интерфейсу Open UI Project или внутренним данным вашего телефона.

### ✨ Ключевые возможности

- 🏝️ **Floating Island Navigation**: Плавающая интерактивная навигационная панель One UI 8.5 с динамической тенью и тактильным откликом.
- 📇 **Сгруппированные карточки (Samsung Style)**: Полный список контактов и история вызовов оформлены в виде целостных единых блочных карточек с округлением `22.dp` и внутренними разделителями.
- ⚡ **Плавная работа интерфейса**: Оптимизированный рендеринг списков с индивидуальными ключами `LazyColumn` — больше никаких рывков при скролле и раскрытии контактных записей.
- 📞 **Telecom API & InCallService**: Полноценный встроенный экран входящего/активного вызова с поддержкой громкой связи, отключения микрофона, набора DTMF-кодов и фоновых уведомлений.
- 🎨 **Адаптивная тема**: Автоматическое переключение между светлой и темной темами One UI.
- ℹ️ **Диалог "О программе"**: Включает официальный логотип Open UI Project, актуальную версию v2.0.1 и ссылки на сообщество.

---

## 🇬🇧 English

### 🌟 About The Project

**Open UI Phone** (v2.0.1) is an open-source Android dialer application crafted with an emphasis on fluid animations, clean design, and ergonomics inspired by **Samsung One UI 8.5**.

Designed as a completely independent, clean, and open-source solution free of proprietary Google services, analytics, or ads.

### 🛡️ Complete Privacy & Security

> **WE DO NOT COLLECT OR TRANSMIT ANY OF YOUR PERSONAL DATA.**

- **Local Storage Only:** All contacts, call logs, and personal information remain strictly on your device.
- **No Analytics & Zero Telemetry:** Contains no SDKs for tracking, telemetry, or third-party log collection.
- **Carrier Communication:** When placing a phone call, your mobile carrier only sees the standard GSM/VoLTE cellular call headers (phone number and duration). The carrier has **no visibility** into the app's name, UI, or local data.

### ✨ Key Features

- 🏝️ **Floating Island Navigation**: A floating pill navigation bar with smooth shadows and haptic touch feedback.
- 📇 **Unified Grouped Cards**: Recents and Contacts organized into clean, rounded grouped containers (`22.dp` corners) matching Samsung's stock design.
- ⚡ **Butter-Smooth Performance**: LazyColumn item keying for jank-free scrolling and effortless card expansion.
- 📞 **InCallService & Telecom API**: Fully featured in-call UI supporting speakerphone, mute, DTMF keypad, and notification management.
- 🎨 **One UI Dark & Light Theme**: Seamless adaptation to system dark/light modes.
- ℹ️ **About Dialog**: Features the official Open UI Project branding, version v2.0.1 badge, and GitHub links.

---

## 🛠️ Сборка из исходников / Building from source

```bash
# Clone the repository
git clone https://github.com/Open-UI-Project/OpenUI-Phone.git
cd OpenUI-Phone

# Build Release APK
gradle assembleDebug

---
zipalign -v -p 4 app/build/outputs/apk/debug/app-debug.apk app-aligned.apk
```

---

## 📄 Лицензия / License - GPL3.0

Распространяется в рамках инициативы **Open UI Project**.
Присоединяйтесь к разработке на [GitHub Open UI Project](https://github.com/Open-UI-Project).
