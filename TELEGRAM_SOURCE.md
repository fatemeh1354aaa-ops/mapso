# Telegram Android upstream source

This folder is a Git submodule pinned to the official Telegram Android source repository.

- Upstream: https://github.com/TelegramMessenger/Telegram-Android
- Pinned commit: 4a0740dc2a41e53bbb563eee9dafdcf3999bb8d7
- License: GPL-2.0-or-later (see the upstream repository's LICENSE and notices).

## Important

This is the upstream Telegram Android project source, included as a separate submodule.
It is **not yet wired into vlachat**. The existing app and its Supabase integration remain
in the main project. Telegram's UI classes depend on Telegram's own Android view framework
and internal models, so the UI must be ported/adapted before replacing the current Compose
screens. Do not copy isolated UI classes and expect them to compile on their own.

To fetch the source after cloning this repository, initialize submodules:
`git submodule update --init --recursive`

Telegram's project is licensed under GPL-2.0-or-later. Any distributed modified derivative
must follow the applicable license terms and retain required notices.
