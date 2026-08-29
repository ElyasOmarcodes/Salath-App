import 'package:flutter/foundation.dart';

import 'question.dart';

/// A single screen inside a lesson.
///
/// Today a step is a thin wrapper around one [Question]; it exists as its own
/// concept so steps can later carry their own metadata (a hint budget, a
/// "teach then test" pairing, a per-step reward) without reshaping questions.
@immutable
class LessonStep {
  const LessonStep({
    required this.id,
    required this.order,
    required this.question,
  });

  factory LessonStep.fromJson(Map<String, dynamic> json, {required int index}) {
    final Question question = Question.fromJson(json);
    return LessonStep(
      id: json['id'] as String,
      order: json['order'] as int? ?? index,
      question: question,
    );
  }

  final String id;
  final int order;
  final Question question;
}
