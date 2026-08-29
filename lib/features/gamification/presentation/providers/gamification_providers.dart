import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/providers/app_providers.dart';
import '../../../../core/utils/app_constants.dart';
import '../../data/progress_repository.dart';
import '../../domain/user_progress.dart';

final progressRepositoryProvider = Provider<ProgressRepository>(
  (Ref ref) => ProgressRepository(ref.watch(localStorageProvider)),
);

/// The learner's live progress — XP, hearts, streak and finished lessons.
///
/// Every mutation writes through to storage immediately: a lesson finished on
/// a phone that is then killed by the OS must not be lost.
final userProgressProvider =
    NotifierProvider<UserProgressNotifier, UserProgress>(
      UserProgressNotifier.new,
    );

class UserProgressNotifier extends Notifier<UserProgress> {
  @override
  UserProgress build() => ref.watch(progressRepositoryProvider).load();

  ProgressRepository get _repository => ref.read(progressRepositoryProvider);

  Future<void> _update(UserProgress next) async {
    if (next == state) return;
    state = next;
    await _repository.save(next);
  }

  /// Brings hearts up to date with the wall clock. Call when the app returns
  /// to the foreground or a lesson is about to start.
  Future<void> refreshHearts({DateTime? now}) =>
      _update(state.withRegeneratedHearts(now ?? DateTime.now()));

  Future<void> loseHeart({DateTime? now}) =>
      _update(state.loseHeart(now ?? DateTime.now()));

  Future<void> addXp(int amount) => _update(state.addXp(amount));

  Future<void> refillHearts() => _update(state.refillHearts());

  /// Records a finished lesson: banks the XP, marks it complete and keeps the
  /// daily streak alive — in one write.
  Future<void> completeLesson({
    required String lessonId,
    required int xpEarned,
    DateTime? now,
  }) {
    final UserProgress next = state
        .addXp(xpEarned)
        .completeLesson(lessonId)
        .registerDailyActivity(now ?? DateTime.now());
    return _update(next);
  }

  Future<void> reset() async {
    state = const UserProgress();
    await _repository.reset();
  }
}

// ---------------------------------------------------------------------------
// Selectors — narrow slices so a widget rebuilds only for what it shows.
// ---------------------------------------------------------------------------

final heartsProvider = Provider<int>(
  (Ref ref) =>
      ref.watch(userProgressProvider.select((UserProgress p) => p.hearts)),
);

final streakProvider = Provider<int>(
  (Ref ref) =>
      ref.watch(userProgressProvider.select((UserProgress p) => p.streakDays)),
);

final xpProvider = Provider<int>(
  (Ref ref) => ref.watch(userProgressProvider.select((UserProgress p) => p.xp)),
);

final levelProvider = Provider<int>(
  (Ref ref) =>
      ref.watch(userProgressProvider.select((UserProgress p) => p.level)),
);

final hasHeartsProvider = Provider<bool>(
  (Ref ref) => ref.watch(heartsProvider) > 0,
);

/// Countdown to the next heart, or null when the learner is full.
final nextHeartInProvider = Provider<Duration?>(
  (Ref ref) =>
      ref.watch(userProgressProvider).timeUntilNextHeart(DateTime.now()),
);

/// Maximum hearts, exposed so widgets do not import the constants file.
final maxHeartsProvider = Provider<int>((Ref ref) => AppConstants.maxHearts);
