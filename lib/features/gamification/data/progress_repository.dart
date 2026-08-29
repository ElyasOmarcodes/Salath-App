import '../../../core/database/local_storage.dart';
import '../../../core/utils/app_constants.dart';
import '../domain/user_progress.dart';

/// Reads and writes [UserProgress] through [LocalStorage].
class ProgressRepository {
  const ProgressRepository(this._storage);

  final LocalStorage _storage;

  /// Loads saved progress, applying heart regeneration for the time the app
  /// was closed. A first run returns a fresh learner.
  UserProgress load({DateTime? now}) {
    final Map<String, dynamic>? json = _storage.readJson(
      AppConstants.progressKey,
    );
    if (json == null) return const UserProgress();
    return UserProgress.fromJson(json)
        .withRegeneratedHearts(now ?? DateTime.now());
  }

  Future<void> save(UserProgress progress) =>
      _storage.writeJson(AppConstants.progressKey, progress.toJson());

  Future<void> reset() => _storage.delete(AppConstants.progressKey);
}
