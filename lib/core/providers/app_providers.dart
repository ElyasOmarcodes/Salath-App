import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../features/curriculum/domain/curriculum.dart';
import '../database/local_storage.dart';
import '../utils/app_constants.dart';
import '../utils/audio_service.dart';
import '../utils/sound_player.dart';

/// Dependencies resolved once during bootstrap and injected into the
/// `ProviderScope`.
///
/// Overriding them in `main` rather than exposing async providers keeps every
/// downstream provider synchronous: no screen has to render a loading state
/// for something that was already available before the first frame.
final localStorageProvider = Provider<LocalStorage>(
  (Ref ref) => throw UnimplementedError(
    'localStorageProvider must be overridden in main() — see bootstrap().',
  ),
);

final curriculumProvider = Provider<Curriculum>(
  (Ref ref) => throw UnimplementedError(
    'curriculumProvider must be overridden in main() — see bootstrap().',
  ),
);

/// The active [SoundPlayer].
///
/// Turning sound off swaps in the silent implementation rather than muting a
/// live one, so no audio backend is created at all — which is also what makes
/// the quiz engine testable without a platform.
final soundPlayerProvider = Provider<SoundPlayer>((Ref ref) {
  if (!ref.watch(soundEnabledProvider)) return const SilentSoundPlayer();

  final SoundPlayer player = AudioService();
  ref.onDispose(player.dispose);
  return player;
});

// ---------------------------------------------------------------------------
// Settings
// ---------------------------------------------------------------------------

/// Light / dark / follow the system, persisted across launches.
final themeModeProvider = NotifierProvider<ThemeModeNotifier, ThemeMode>(
  ThemeModeNotifier.new,
);

class ThemeModeNotifier extends Notifier<ThemeMode> {
  @override
  ThemeMode build() {
    final String? saved = ref
        .watch(localStorageProvider)
        .readString(AppConstants.themeModeKey);
    return switch (saved) {
      'light' => ThemeMode.light,
      'dark' => ThemeMode.dark,
      _ => ThemeMode.system,
    };
  }

  Future<void> set(ThemeMode mode) async {
    state = mode;
    await ref
        .read(localStorageProvider)
        .writeString(AppConstants.themeModeKey, mode.name);
  }
}

/// Whether sound effects and recitation playback are on.
final soundEnabledProvider = NotifierProvider<SoundEnabledNotifier, bool>(
  SoundEnabledNotifier.new,
);

class SoundEnabledNotifier extends Notifier<bool> {
  @override
  bool build() =>
      ref.watch(localStorageProvider).readBool(AppConstants.soundEnabledKey) ??
      true;

  Future<void> set({required bool enabled}) async {
    state = enabled;
    await ref
        .read(localStorageProvider)
        .writeBool(AppConstants.soundEnabledKey, value: enabled);
  }

  Future<void> toggle() => set(enabled: !state);
}
