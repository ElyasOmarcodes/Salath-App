/// Tunable, app-wide constants.
///
/// Everything that a designer or a curriculum author might want to tweak
/// lives here rather than being scattered through the widget tree.
abstract final class AppConstants {
  const AppConstants._();

  // --- Gamification -----------------------------------------------------

  /// How many hearts (lives) a learner holds at full health.
  static const int maxHearts = 5;

  /// How long it takes for a single spent heart to grow back.
  static const Duration heartRegenerationInterval = Duration(minutes: 30);

  /// XP required to move from one level to the next.
  static const int xpPerLevel = 100;

  /// XP awarded for a single correct answer, on top of the lesson reward.
  static const int xpPerCorrectAnswer = 2;

  // --- Curriculum -------------------------------------------------------

  /// Index file listing every unit bundled with the app.
  static const String curriculumIndexAsset = 'assets/curriculum/index.json';

  /// Folder holding the unit definitions.
  static const String curriculumAssetFolder = 'assets/curriculum';

  // --- Storage keys -----------------------------------------------------

  static const String progressKey = 'user_progress';
  static const String localeKey = 'app_locale';
  static const String themeModeKey = 'theme_mode';
  static const String soundEnabledKey = 'sound_enabled';

  // --- Motion -----------------------------------------------------------

  static const Duration shortAnimation = Duration(milliseconds: 180);
  static const Duration mediumAnimation = Duration(milliseconds: 320);
}
