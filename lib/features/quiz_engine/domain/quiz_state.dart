import 'package:flutter/foundation.dart';

import '../../curriculum/domain/lesson.dart';
import '../../curriculum/domain/lesson_step.dart';
import '../../curriculum/domain/question.dart';
import '../../curriculum/domain/question_answer.dart';

/// Where the learner stands on the current step.
enum AnswerPhase {
  /// Still choosing; the Check button reflects whether anything is selected.
  answering,

  /// Checked and right — the Continue button moves on.
  correct,

  /// Checked and wrong — the correct answer is shown before moving on.
  wrong,
}

/// How a lesson ended.
enum LessonOutcome {
  /// Still in progress.
  inProgress,

  /// Every step answered.
  completed,

  /// Ran out of hearts.
  outOfHearts,
}

/// The full state of one lesson run.
@immutable
class QuizState {
  const QuizState({
    required this.lesson,
    this.stepIndex = 0,
    this.answer,
    this.phase = AnswerPhase.answering,
    this.correctCount = 0,
    this.mistakeCount = 0,
    this.earnedXp = 0,
    this.outcome = LessonOutcome.inProgress,
    this.queue = const <String>[],
  });

  final Lesson lesson;

  /// Position in [queue].
  final int stepIndex;

  /// What the learner has entered for the current step, if anything.
  final QuestionAnswer? answer;

  final AnswerPhase phase;

  final int correctCount;
  final int mistakeCount;

  /// XP banked so far in this run; awarded on completion.
  final int earnedXp;

  final LessonOutcome outcome;

  /// Step ids in the order they will be shown.
  ///
  /// Wrong answers push the step back onto the end, so a learner sees a
  /// question again rather than simply losing it — the same spaced-repetition
  /// trick Duolingo uses.
  final List<String> queue;

  // --- Derived ----------------------------------------------------------

  bool get isFinished => outcome != LessonOutcome.inProgress;

  LessonStep get currentStep {
    final String id = queue[stepIndex];
    return lesson.steps.firstWhere((LessonStep s) => s.id == id);
  }

  Question get currentQuestion => currentStep.question;

  bool get hasAnswer => answer != null;

  /// Whether the Check button should be live.
  bool get canCheck => !isChecked && currentQuestion.isComplete(answer);

  bool get isChecked => phase != AnswerPhase.answering;

  /// 0..1 across the queue, used by the top progress bar.
  double get progress => queue.isEmpty ? 0 : stepIndex / queue.length;

  int get totalAttempts => correctCount + mistakeCount;

  /// Share of first-pass answers that were right, 0..1.
  double get accuracy => totalAttempts == 0 ? 1 : correctCount / totalAttempts;

  QuizState copyWith({
    int? stepIndex,
    QuestionAnswer? answer,
    AnswerPhase? phase,
    int? correctCount,
    int? mistakeCount,
    int? earnedXp,
    LessonOutcome? outcome,
    List<String>? queue,
    bool clearAnswer = false,
  }) {
    return QuizState(
      lesson: lesson,
      stepIndex: stepIndex ?? this.stepIndex,
      answer: clearAnswer ? null : (answer ?? this.answer),
      phase: phase ?? this.phase,
      correctCount: correctCount ?? this.correctCount,
      mistakeCount: mistakeCount ?? this.mistakeCount,
      earnedXp: earnedXp ?? this.earnedXp,
      outcome: outcome ?? this.outcome,
      queue: queue ?? this.queue,
    );
  }
}
