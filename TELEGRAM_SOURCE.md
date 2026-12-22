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
- The chat composer and reply strip use a Telegram-style fixed white input surface,
  attachment control, rounded message field, emoji control, circular send/voice action,
  and an accent-bar reply preview. The app's existing Supabase send, attachment, and
  voice-recording callbacks remain connected.
- Message bubbles are a Compose adaptation informed by
  `TMessagesProj/src/main/java/org/telegram/ui/Cells/ChatMessageCell.java`: incoming and
  outgoing bubble colors and asymmetric corners, inline media, reply preview, reactions,
  and read state. Long-pressing the complete bubble opens a context menu with quick
  reactions and copy, translate, reply, forward, edit, and delete actions where applicable.
  Those actions continue to call the app's existing handlers and Supabase-backed flows.
- Bubble details now include spring scale feedback when the context menu opens, animated
  wallpaper color changes, spring content-size transitions, animated reaction-summary
  appearance, and refined asymmetric corners. The chat list continues to animate item
  placement. Sent/read indicators use compact single/double checkmarks.
  The current `IopoMessage` model has no message-created timestamp, so a message time is
  intentionally not fabricated or displayed as if it came from the server.

These are source-informed Compose ports, not direct transplants of Telegram's coupled
Android View classes. Telegram's original message cell depends on its internal view
framework, message models, theme, and controller classes, so it cannot be copied as an
isolated Java file. Other UI areas still need adaptation component-by-component. No claim
is made that the full Telegram UI has already been transferred.

## Build source

Initialize the pinned upstream source when cloning:

`git submodule update --init --recursive`

Any distributed modified derivative must comply with the applicable GPL-2.0-or-later terms.
