import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/providers/app_providers.dart';
import '../../../gamification/domain/user_progress.dart';
import '../../../gamification/presentation/providers/gamification_providers.dart';
import '../../domain/curriculum.dart';
import '../../domain/lesson.dart';
import '../../domain/unit.dart';

/// Where a lesson sits on the learning path.
enum LessonStatus {
  /// Not reachable yet — the lesson before it is unfinished.
  locked,

  /// The next thing to do.
  current,

  /// Already finished; can be replayed for practice.
  completed,
}

/// A lesson together with everything the path needs to draw it.
@immutable
class LessonNode {
  const LessonNode({
    required this.lesson,
    required this.unit,
    required this.status,
    required this.indexInPath,
  });

  final Lesson lesson;
  final Unit unit;
  final LessonStatus status;

  /// Position across the whole syllabus, used for the zig-zag layout.
  final int indexInPath;

  bool get isPlayable => status != LessonStatus.locked;
}

final lessonByIdProvider = Provider.family<Lesson?, String>(
  (Ref ref, String lessonId) =>
      ref.watch(curriculumProvider).lessonById(lessonId),
);

final unitOfLessonProvider = Provider.family<Unit?, String>(
  (Ref ref, String lessonId) =>
      ref.watch(curriculumProvider).unitOfLesson(lessonId),
);

/// The learning path: every lesson in order, each tagged with its status.
///
/// Unlocking is strictly linear — a lesson opens once the one before it is
/// done — which keeps the mental model simple and means a learner always has
/// exactly one obvious next step.
final lessonPathProvider = Provider<List<LessonNode>>((Ref ref) {
  final Curriculum curriculum = ref.watch(curriculumProvider);
  final Set<String> completed = ref.watch(
    userProgressProvider.select((UserProgress p) => p.completedLessonIds),
  );

  final List<LessonNode> nodes = <LessonNode>[];
  int index = 0;
  bool previousCleared = true;

  for (final Unit unit in curriculum.units) {
    for (final Lesson lesson in unit.lessons) {
      final bool isCompleted = completed.contains(lesson.id);
      final LessonStatus status;
      if (isCompleted) {
        status = LessonStatus.completed;
      } else if (previousCleared) {
        status = LessonStatus.current;
      } else {
        status = LessonStatus.locked;
      }

      nodes.add(
        LessonNode(
          lesson: lesson,
          unit: unit,
          status: status,
          indexInPath: index,
        ),
      );

      previousCleared = previousCleared && isCompleted;
      index++;
    }
  }

  return List<LessonNode>.unmodifiable(nodes);
});

/// The lesson the "Continue" button should open, or null when the syllabus is
/// finished.
final nextLessonProvider = Provider<LessonNode?>((Ref ref) {
  for (final LessonNode node in ref.watch(lessonPathProvider)) {
    if (node.status == LessonStatus.current) return node;
  }
  return null;
});

final lessonStatusProvider = Provider.family<LessonStatus, String>((
  Ref ref,
  String lessonId,
) {
  for (final LessonNode node in ref.watch(lessonPathProvider)) {
    if (node.lesson.id == lessonId) return node.status;
  }
  return LessonStatus.locked;
});

/// Fraction of the syllabus finished, 0..1.
final overallProgressProvider = Provider<double>((Ref ref) {
  final int total = ref.watch(curriculumProvider).totalLessonCount;
  if (total == 0) return 0;
  final int done = ref
      .watch(
        userProgressProvider.select((UserProgress p) => p.completedLessonIds),
      )
      .length;
  return (done / total).clamp(0.0, 1.0);
});
