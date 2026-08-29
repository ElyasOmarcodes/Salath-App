import 'package:flutter/foundation.dart';

import 'lesson.dart';
import 'unit.dart';

/// The whole syllabus, plus the lookups the rest of the app needs.
///
/// The path on the home screen is linear: lessons unlock one after another
/// across unit boundaries, so a flattened ordering is the primary view.
@immutable
class Curriculum {
  Curriculum(List<Unit> units)
    : units = List<Unit>.unmodifiable(
        units.toList()..sort((Unit a, Unit b) => a.order.compareTo(b.order)),
      );

  const Curriculum.empty() : units = const <Unit>[];

  final List<Unit> units;

  bool get isEmpty => units.isEmpty;

  /// Every lesson, in the order a learner meets them.
  List<Lesson> get orderedLessons => <Lesson>[
    for (final Unit unit in units) ...unit.lessons,
  ];

  int get totalLessonCount =>
      units.fold(0, (int sum, Unit u) => sum + u.lessonCount);

  Unit? unitById(String id) {
    for (final Unit unit in units) {
      if (unit.id == id) return unit;
    }
    return null;
  }

  Lesson? lessonById(String id) {
    for (final Unit unit in units) {
      for (final Lesson lesson in unit.lessons) {
        if (lesson.id == id) return lesson;
      }
    }
    return null;
  }

  Unit? unitOfLesson(String lessonId) {
    for (final Unit unit in units) {
      if (unit.lessons.any((Lesson l) => l.id == lessonId)) return unit;
    }
    return null;
  }

  /// Index of [lessonId] in [orderedLessons], or -1.
  int indexOfLesson(String lessonId) {
    int index = 0;
    for (final Unit unit in units) {
      for (final Lesson lesson in unit.lessons) {
        if (lesson.id == lessonId) return index;
        index++;
      }
    }
    return -1;
  }

  /// The lesson after [lessonId], or null at the end of the syllabus.
  Lesson? lessonAfter(String lessonId) {
    final List<Lesson> ordered = orderedLessons;
    final int index = indexOfLesson(lessonId);
    if (index < 0 || index + 1 >= ordered.length) return null;
    return ordered[index + 1];
  }
}
