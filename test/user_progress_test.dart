import 'package:flutter_test/flutter_test.dart';
import 'package:salah_learn/core/utils/app_constants.dart';
import 'package:salah_learn/features/gamification/domain/user_progress.dart';

void main() {
  group('XP and levels', () {
    test('a new learner starts at level 1 with full hearts', () {
      const UserProgress progress = UserProgress();
      expect(progress.level, 1);
      expect(progress.xp, 0);
      expect(progress.hearts, AppConstants.maxHearts);
      expect(progress.isFullOfHearts, isTrue);
    });

    test('levels advance every xpPerLevel points', () {
      const UserProgress start = UserProgress();
      expect(start.addXp(AppConstants.xpPerLevel - 1).level, 1);
      expect(start.addXp(AppConstants.xpPerLevel).level, 2);
      expect(start.addXp(AppConstants.xpPerLevel * 3).level, 4);
    });

    test('level progress reports the fraction into the current level', () {
      final UserProgress progress = const UserProgress().addXp(
        AppConstants.xpPerLevel + AppConstants.xpPerLevel ~/ 2,
      );
      expect(progress.level, 2);
      expect(progress.levelProgress, closeTo(0.5, 0.01));
    });

    test('negative or zero XP is ignored', () {
      const UserProgress progress = UserProgress(xp: 40);
      expect(progress.addXp(0).xp, 40);
      expect(progress.addXp(-10).xp, 40);
    });
  });

  group('Streaks', () {
    final DateTime monday = DateTime(2026, 3, 2, 9);

    test('the first lesson ever starts a one-day streak', () {
      final UserProgress progress = const UserProgress().registerDailyActivity(
        monday,
      );
      expect(progress.streakDays, 1);
      expect(progress.lastActiveDay, DateTime(2026, 3, 2));
    });

    test('a second lesson on the same day does not extend the streak', () {
      final UserProgress progress = const UserProgress()
          .registerDailyActivity(monday)
          .registerDailyActivity(monday.add(const Duration(hours: 6)));
      expect(progress.streakDays, 1);
    });

    test('practising the next day extends the streak', () {
      final UserProgress progress = const UserProgress()
          .registerDailyActivity(monday)
          .registerDailyActivity(monday.add(const Duration(days: 1)));
      expect(progress.streakDays, 2);
    });

    test('skipping a day resets the streak to one', () {
      final UserProgress progress = const UserProgress()
          .registerDailyActivity(monday)
          .registerDailyActivity(monday.add(const Duration(days: 1)))
          .registerDailyActivity(monday.add(const Duration(days: 3)));
      expect(progress.streakDays, 1);
    });

    test('a late-night and an early-morning session are different days', () {
      final UserProgress progress = const UserProgress()
          .registerDailyActivity(DateTime(2026, 3, 2, 23, 50))
          .registerDailyActivity(DateTime(2026, 3, 3, 0, 10));
      expect(progress.streakDays, 2);
    });
  });

  group('Hearts', () {
    final DateTime now = DateTime(2026, 3, 2, 12);

    test('a wrong answer costs one heart and starts the refill clock', () {
      final UserProgress progress = const UserProgress().loseHeart(now);
      expect(progress.hearts, AppConstants.maxHearts - 1);
      expect(progress.lastHeartLostAt, now);
    });

    test('hearts never go below zero', () {
      UserProgress progress = const UserProgress();
      for (int i = 0; i < AppConstants.maxHearts + 3; i++) {
        progress = progress.loseHeart(now);
      }
      expect(progress.hearts, 0);
      expect(progress.hasHearts, isFalse);
    });

    test('one heart grows back per regeneration interval', () {
      final UserProgress spent = const UserProgress(hearts: 5).loseHeart(now);
      final UserProgress later = spent.withRegeneratedHearts(
        now.add(AppConstants.heartRegenerationInterval),
      );
      expect(later.hearts, AppConstants.maxHearts);
    });

    test('regeneration is capped at the maximum', () {
      final UserProgress spent = const UserProgress(hearts: 1).loseHeart(now);
      final UserProgress later = spent.withRegeneratedHearts(
        now.add(AppConstants.heartRegenerationInterval * 50),
      );
      expect(later.hearts, AppConstants.maxHearts);
      // Once full, the timer is cleared so it does not keep ticking.
      expect(later.lastHeartLostAt, isNull);
    });

    test('partial progress towards the next heart is preserved', () {
      // Two intervals plus a bit: two hearts back, the remainder carried over.
      final UserProgress spent = const UserProgress(hearts: 0)
          .copyWith(lastHeartLostAt: now);
      final Duration elapsed =
          AppConstants.heartRegenerationInterval * 2 +
          const Duration(minutes: 10);
      final UserProgress later = spent.withRegeneratedHearts(now.add(elapsed));

      expect(later.hearts, 2);
      final Duration? remaining = later.timeUntilNextHeart(now.add(elapsed));
      expect(
        remaining,
        AppConstants.heartRegenerationInterval - const Duration(minutes: 10),
      );
    });

    test('a full learner has no countdown', () {
      expect(const UserProgress().timeUntilNextHeart(now), isNull);
    });
  });

  group('Lesson completion', () {
    test('completing a lesson is idempotent', () {
      final UserProgress once = const UserProgress().completeLesson('a');
      final UserProgress twice = once.completeLesson('a');
      expect(twice.completedLessonIds, <String>{'a'});
      expect(identical(once, twice), isTrue);
    });

    test('progress survives a JSON round trip', () {
      final UserProgress original = const UserProgress()
          .addXp(140)
          .loseHeart(DateTime(2026, 3, 2, 12))
          .completeLesson('lesson_wudu_intro')
          .registerDailyActivity(DateTime(2026, 3, 2, 12));

      final UserProgress restored = UserProgress.fromJson(original.toJson());
      expect(restored, original);
    });
  });
}
