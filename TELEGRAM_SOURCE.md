# Telegram Android upstream source and UI port

The official Telegram Android source is pinned as a Git submodule:

- Upstream: https://github.com/TelegramMessenger/Telegram-Android
- Pinned commit: 4a0740dc2a41e53bbb563eee9dafdcf3999bb8d7
- License: GPL-2.0-or-later. Preserve upstream copyright and license notices in any redistributed derivative.

## UI components being ported

The app keeps its own Supabase authentication, chat data, message transport, storage, and calls.
Telegram's backend and account/session implementation are not used.

The adapted UI components are in `app/src/main/java/com/iopo/chat/MainActivity.kt`:

- The chat-list row follows the layout proportions and hierarchy of Telegram's
  `TMessagesProj/src/main/java/org/telegram/ui/Cells/DialogCell.java` (56 dp avatar,
  70 dp minimum row, name/preview hierarchy, inset divider), adapted to `IopoChat`.
- The chat composer and reply strip now use a Telegram-style fixed white input surface,
  attachment control, rounded message field, emoji control, circular send/voice action,
  and an accent-bar reply preview. The app's existing Supabase send, attachment, and
  voice-recording callbacks remain connected.

These are source-informed Compose ports, not a direct transplant of Telegram's coupled
Android View classes. Remaining UI areas include message cells/details, menus, and drawer. Telegram's original UI classes depend on its internal Android view framework
and models, so they must be adapted component-by-component rather than copied as isolated
Java files. No claim is made that the full Telegram UI has already been transferred.

## Build source

Initialize the pinned upstream source when cloning:

`git submodule update --init --recursive`

Any distributed modified derivative must comply with the applicable GPL-2.0-or-later terms.
