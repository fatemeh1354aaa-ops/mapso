# Telegram Android upstream source and UI port

The official Telegram Android source is pinned as a Git submodule:

- Upstream: https://github.com/TelegramMessenger/Telegram-Android
- Pinned commit: 4a0740dc2a41e53bbb563eee9dafdcf3999bb8d7
- License: GPL-2.0-or-later. Preserve upstream copyright and license notices in any redistributed derivative.

## UI components being ported

The app keeps its own Supabase authentication, chat data, message transport, storage, and calls.
Telegram's backend and account/session implementation are not used.

The first adapted UI component is the chat-list row in
`app/src/main/java/com/iopo/chat/MainActivity.kt`. Its layout proportions and hierarchy
are ported from Telegram's `TMessagesProj/src/main/java/org/telegram/ui/Cells/DialogCell.java`
(56 dp avatar, 70 dp minimum row, name and preview hierarchy, inset divider), then adapted
to the app's `IopoChat` model and Compose UI. The former RecyclerView/XML row is no longer
used by the chat-list screen.

Next UI areas to port are the chat header and message composer, message cells, menus,
and drawer. Telegram's original UI classes depend on its internal Android view framework
and models, so they must be adapted component-by-component rather than copied as isolated
Java files. No claim is made that the full Telegram UI has already been transferred.

## Build source

Initialize the pinned upstream source when cloning:

`git submodule update --init --recursive`

Any distributed modified derivative must comply with the applicable GPL-2.0-or-later terms.
