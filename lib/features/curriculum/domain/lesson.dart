import 'package:flutter/foundation.dart';

import 'lesson_step.dart';
import 'localized_text.dart';

/// A short, finishable run of steps — the unit of progress a learner
/// completes in one sitting.
@immutable
class Lesson {
  const Lesson({
    required this.id,
    required this.order,
    required this.title,
    required this.steps,
    this.subtitle = const LocalizedText.empty(),
    this.xpReward = 20,
    this.iconAsset,
  });

  factory Lesson.fromJson(Map<String, dynamic> json, {required int index}) {
    final List<dynamic> rawSteps = json['steps'] as List<dynamic>;
    final List<LessonStep> steps = <LessonStep>[
      for (int i = 0; i < rawSteps.length; i++)
        LessonStep.fromJson(rawSteps[i] as Map<String, dynamic>, index: i),
    ]..sort((LessonStep a, LessonStep b) => a.order.compareTo(b.order));

    return Lesson(
      id: json['id'] as String,
      order: json['order'] as int? ?? index,
      title: localizedTextOrEmpty(json, 'title'),
      subtitle: localizedTextOrEmpty(json, 'subtitle'),
      xpReward: json['xpReward'] as int? ?? 20,
      iconAsset: json['icon'] as String?,
      steps: steps,
    );
  }

  final String id;
  final int order;
  final LocalizedText title;
  final LocalizedText subtitle;

  /// XP granted for finishing the lesson, on top of per-answer XP.
  final int xpReward;

  final String? iconAsset;
  final List<LessonStep> steps;

  int get stepCount => steps.length;

  /// Steps that actually count towards a score (teaching cards do not).
  int get scoredStepCount =>
      steps.where((LessonStep s) => s.question.costsHeart).length;
}
