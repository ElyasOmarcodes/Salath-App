import 'package:audioplayers/audioplayers.dart';
import 'package:flutter/foundation.dart';

import 'sound_player.dart';

/// `audioplayers`-backed [SoundPlayer] for lesson audio and UI sound effects.
///
/// Every call is best-effort: a missing or unplayable asset must never take
/// down a lesson, so failures are swallowed (and surfaced in debug only).
class AudioService implements SoundPlayer {
  AudioService();

  /// Separate players so a sound effect never cuts off a recitation.
  final AudioPlayer _speechPlayer = AudioPlayer(playerId: 'salah_speech');
  final AudioPlayer _effectPlayer = AudioPlayer(playerId: 'salah_effects');

  /// Plays a recitation / instruction clip bundled under `assets/audio/`.
  ///
  /// [assetPath] is relative to the project root, e.g.
  /// `assets/audio/wudu_bismillah.mp3`.
  @override
  Future<void> playAsset(String? assetPath) async {
    if (assetPath == null || assetPath.isEmpty) return;
    await _play(_speechPlayer, assetPath);
  }

  @override
  Future<void> playCorrect() =>
      _play(_effectPlayer, 'assets/audio/sfx_correct.mp3');

  @override
  Future<void> playWrong() =>
      _play(_effectPlayer, 'assets/audio/sfx_wrong.mp3');

  @override
  Future<void> playLessonComplete() =>
      _play(_effectPlayer, 'assets/audio/sfx_complete.mp3');

  Future<void> _play(AudioPlayer player, String assetPath) async {
    // `AssetSource` resolves relative to `assets/`, so strip the prefix the
    // rest of the app uses when it names an asset.
    final String source = assetPath.startsWith('assets/')
        ? assetPath.substring('assets/'.length)
        : assetPath;
    try {
      await player.stop();
      await player.play(AssetSource(source));
    } catch (error, stackTrace) {
      // A lesson with a missing clip is still a usable lesson.
      if (kDebugMode) {
        debugPrint('AudioService: could not play "$assetPath" — $error');
        debugPrintStack(stackTrace: stackTrace);
      }
    }
  }

  @override
  Future<void> stop() async {
    try {
      await _speechPlayer.stop();
      await _effectPlayer.stop();
    } catch (_) {
      // Nothing was playing.
    }
  }

  @override
  Future<void> dispose() async {
    await _speechPlayer.dispose();
    await _effectPlayer.dispose();
  }
}
