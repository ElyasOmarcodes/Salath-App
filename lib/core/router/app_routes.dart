/// Route paths and names, in one place so no screen hard-codes a string.
abstract final class AppRoutes {
  const AppRoutes._();

  static const String home = '/';
  static const String homeName = 'home';

  /// Nested under home so `pop()` from a lesson always lands on the path.
  static const String lesson = 'lesson/:lessonId';
  static const String lessonName = 'lesson';

  static const String settings = 'settings';
  static const String settingsName = 'settings';
}
