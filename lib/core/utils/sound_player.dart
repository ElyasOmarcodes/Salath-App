/// What the quiz engine needs from "sound", with no platform attached.
///
/// The engine depends on this rather than on `AudioService` so that turning
/// sound off, running on a platform without an audio backend, and running in a
/// test are all the same thing: a different implementation, not a special case
/// inside the engine.
abstract interface class SoundPlayer {
  /// Plays a clip bundled under `assets/`.
  Future<void> playAsset(String? assetPath);

  /// Feedback for a correct answer.
  Future<void> playCorrect();

  /// Feedback for a wrong answer.
  Future<void> playWrong();

  /// Fanfare at the end of a lesson.
  Future<void> playLessonComplete();

  Future<void> stop();

  Future<void> dispose();
}

/// Does nothing, successfully.
///
/// Used when the learner has turned sound off — which also means no audio
/// backend is ever created — and in tests.
class SilentSoundPlayer implements SoundPlayer {
  const SilentSoundPlayer();

  @override
  Future<void> playAsset(String? assetPath) async {}

  @override
  Future<void> playCorrect() async {}

  @override
  Future<void> playWrong() async {}

  @override
  Future<void> playLessonComplete() async {}

  @override
  Future<void> stop() async {}

  @override
  Future<void> dispose() async {}
}
