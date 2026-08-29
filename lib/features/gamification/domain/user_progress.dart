import 'package:flutter/foundation.dart';

import '../../../core/utils/app_constants.dart';

/// Everything the app remembers about a learner between sessions.
///
/// Immutable: every change goes through [copyWith] or one of the named
/// transitions below, so the rules (a streak can only grow by one a day,
/// hearts never exceed the cap) live in one place and are testable without a
/// widget tree.
@immutable
class UserProgress {
  const UserProgress({
    this.xp = 0,
    this.hearts = AppConstants.maxHearts,
    this.streakDays = 0,
    this.lastActiveDay,
    this.lastHeartLostAt,
    this.completedLessonIds = const <String>{},
  });

  factory UserProgress.fromJson(Map<String, dynamic> json) {
    return UserProgress(
      xp: json['xp'] as int? ?? 0,
      hearts: json['hearts'] as int? ?? AppConstants.maxHearts,
      streakDays: json['streakDays'] as int? ?? 0,
      lastActiveDay: _parseDate(json['lastActiveDay']),
      lastHeartLostAt: _parseDate(json['lastHeartLostAt']),
      completedLessonIds: <String>{
        ...?(json['completedLessonIds'] as List<dynamic>?)?.map(
          (dynamic id) => id as String,
        ),
      },
    );
  }

  final int xp;

  /// Hearts remaining *as last written*. Read through
  /// [withRegeneratedHearts] to account for time passed.
  final int hearts;

  final int streakDays;

  /// Midnight of the last day the learner finished a lesson.
  final DateTime? lastActiveDay;

  /// When the most recent heart was spent, used to time regeneration.
  final DateTime? lastHeartLostAt;

  final Set<String> completedLessonIds;

  // --- Derived ----------------------------------------------------------

  int get level => xp ~/ AppConstants.xpPerLevel + 1;

  int get xpIntoCurrentLevel => xp % AppConstants.xpPerLevel;

  int get xpToNextLevel => AppConstants.xpPerLevel - xpIntoCurrentLevel;

  /// 0..1 progress through the current level.
  double get levelProgress => xpIntoCurrentLevel / AppConstants.xpPerLevel;

  bool get hasHearts => hearts > 0;

  bool get isFullOfHearts => hearts >= AppConstants.maxHearts;

  bool isLessonCompleted(String lessonId) =>
      completedLessonIds.contains(lessonId);

  // --- Transitions ------------------------------------------------------

  /// Applies elapsed-time heart regeneration.
  ///
  /// Hearts grow back one per [AppConstants.heartRegenerationInterval]. The
  /// clock only runs from the moment a heart was lost, so a learner who never
  /// makes a mistake is never penalised by it.
  UserProgress withRegeneratedHearts(DateTime now) {
    if (isFullOfHearts || lastHeartLostAt == null) return this;

    final Duration elapsed = now.difference(lastHeartLostAt!);
    if (elapsed.isNegative) return this;

    final int regenerated =
        elapsed.inSeconds ~/ AppConstants.heartRegenerationInterval.inSeconds;
    if (regenerated <= 0) return this;

    final int updated = (hearts + regenerated).clamp(0, AppConstants.maxHearts);
    return copyWith(
      hearts: updated,
      // Full again? The timer stops. Otherwise it restarts from the moment the
      // last heart was granted, not from `now`, so partial progress is kept.
      lastHeartLostAt: updated >= AppConstants.maxHearts
          ? null
          : lastHeartLostAt!.add(
              AppConstants.heartRegenerationInterval * regenerated,
            ),
      clearLastHeartLostAt: updated >= AppConstants.maxHearts,
    );
  }

  /// How long until one more heart appears, or null when full / idle.
  Duration? timeUntilNextHeart(DateTime now) {
    if (isFullOfHearts || lastHeartLostAt == null) return null;
    final DateTime next = lastHeartLostAt!.add(
      AppConstants.heartRegenerationInterval,
    );
    final Duration remaining = next.difference(now);
    return remaining.isNegative ? Duration.zero : remaining;
  }

  /// Spends one heart for a wrong answer.
  UserProgress loseHeart(DateTime now) {
    if (hearts <= 0) return this;
    return copyWith(hearts: hearts - 1, lastHeartLostAt: now);
  }

  UserProgress addXp(int amount) =>
      amount <= 0 ? this : copyWith(xp: xp + amount);

  /// Records that the learner practised today and updates the streak.
  ///
  /// Same day: nothing changes. Yesterday: the streak grows. Any longer gap:
  /// the streak restarts at one.
  UserProgress registerDailyActivity(DateTime now) {
    final DateTime today = _atMidnight(now);
    final DateTime? last = lastActiveDay;

    if (last != null && last.isAtSameMomentAs(today)) return this;

    final int updatedStreak;
    if (last == null) {
      updatedStreak = 1;
    } else {
      final int dayGap = today.difference(last).inDays;
      updatedStreak = dayGap == 1 ? streakDays + 1 : 1;
    }

    return copyWith(streakDays: updatedStreak, lastActiveDay: today);
  }

  UserProgress completeLesson(String lessonId) =>
      completedLessonIds.contains(lessonId)
      ? this
      : copyWith(completedLessonIds: <String>{...completedLessonIds, lessonId});

  /// Restores hearts to full — used by a "practice to refill" flow or by the
  /// reset action in settings.
  UserProgress refillHearts() =>
      copyWith(hearts: AppConstants.maxHearts, clearLastHeartLostAt: true);

  UserProgress copyWith({
    int? xp,
    int? hearts,
    int? streakDays,
    DateTime? lastActiveDay,
    DateTime? lastHeartLostAt,
    Set<String>? completedLessonIds,
    bool clearLastHeartLostAt = false,
  }) {
    return UserProgress(
      xp: xp ?? this.xp,
      hearts: hearts ?? this.hearts,
      streakDays: streakDays ?? this.streakDays,
      lastActiveDay: lastActiveDay ?? this.lastActiveDay,
      lastHeartLostAt: clearLastHeartLostAt
          ? null
          : (lastHeartLostAt ?? this.lastHeartLostAt),
      completedLessonIds: completedLessonIds ?? this.completedLessonIds,
    );
  }

  Map<String, dynamic> toJson() => <String, dynamic>{
    'xp': xp,
    'hearts': hearts,
    'streakDays': streakDays,
    'lastActiveDay': lastActiveDay?.toIso8601String(),
    'lastHeartLostAt': lastHeartLostAt?.toIso8601String(),
    'completedLessonIds': completedLessonIds.toList(growable: false),
  };

  static DateTime _atMidnight(DateTime value) =>
      DateTime(value.year, value.month, value.day);

  static DateTime? _parseDate(Object? value) =>
      value is String ? DateTime.tryParse(value) : null;

  @override
  bool operator ==(Object other) =>
      other is UserProgress &&
      other.xp == xp &&
      other.hearts == hearts &&
      other.streakDays == streakDays &&
      other.lastActiveDay == lastActiveDay &&
      other.lastHeartLostAt == lastHeartLostAt &&
      setEquals(other.completedLessonIds, completedLessonIds);

  @override
  int get hashCode => Object.hash(
    xp,
    hearts,
    streakDays,
    lastActiveDay,
    lastHeartLostAt,
    Object.hashAllUnordered(completedLessonIds),
  );
}
