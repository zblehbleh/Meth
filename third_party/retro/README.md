# Retro (reference copy)

The Dart/Flutter source of [retromp3/retro](https://github.com/retromp3/retro), MIT License,
Copyright (c) 2020-2022 Sakun Acharige. Copied here word for word as the reference for the
METH iPod player.

It is **not built** by this project and cannot be. Retro is Flutter; METH is Kotlin and
Compose. The running implementation is
`sharedUi/src/jvmSharedMain/kotlin/com/meth/music/ui/player/IpodPlayerScreen.kt`, which follows
these files: `core.dart` (layout and the click wheel), `music_player_widget/music_player_screen.dart`
(Now Playing), `ipod_menu_widget/*` (the menu), and `appearance/skins.dart` (the body skins,
copied as `sharedUi/src/commonMain/composeResources/drawable/ipod_skin_*.png`).
