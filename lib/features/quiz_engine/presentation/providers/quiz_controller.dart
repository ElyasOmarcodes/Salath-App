import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/providers/app_providers.dart';
import '../../../../core/utils/app_constants.dart';
import '../../../../core/utils/sound_player.dart';
import '../../../curriculum/domain/lesson.dart';
import '../../../curriculum/domain/lesson_step.dart';
import '../../../curriculum/domain/question.dart';
import '../../../curriculum/domain/question_answer.dart';
import '../../../curriculum/presentation/providers/curriculum_providers.dart';
import '../../../gamification/presentation/providers/gamification_providers.dart';
import '../../domain/quiz_state.dart';

/// Drives one run through a lesson, keyed by lesson id.
///
/// Auto-disposed: leaving the lesson screen discards the run, which is exactly
/// what the "leave the lesson?" dialog warns about.
final quizControllerProvider = NotifierProvider.autoDispose
    .family<QuizController, QuizState, String>(QuizController.new);

class QuizController extends Notifier<QuizState> {
  QuizController(this.lessonId);

  final String lessonId;

  @override
  QuizState build() {
    final Lesson? lesson = ref.read(lessonByIdProvider(lessonId));
    if (lesson == null) {
      throw StateError('No lesson with id "$lessonId" in the curriculum.');
    }
    return QuizState(
      lesson: lesson,
      queue: lesson.steps.map((LessonStep s) => s.id).toList(growable: true),
    );
  }

  SoundPlayer get _audio => ref.read(soundPlayerProvider);

  /// Records the learner's current selection. Ignored once the step has been
  /// checked, so the answer shown alongside the feedback cannot change.
  void setAnswer(QuestionAnswer? answer) {
    if (state.isChecked || state.isFinished) return;
    state = answer == null
        ? state.copyWith(clearAnswer: true)
        : state.copyWith(answer: answer);
  }

  /// Grades the current step.
  ///
  /// A wrong answer costs a heart and re-queues the step; running out of
  /// hearts ends the run there and then.
  ///
  /// Dependencies are resolved up front: a learner can close the lesson mid
  /// `await`, which disposes this provider, and reading `ref` after that
  /// throws.
  Future<void> check() async {
    if (state.isChecked || state.isFinished) return;

    final Question question = state.currentQuestion;
    final SoundPlayer audio = _audio;
    final UserProgressNotifier progress = ref.read(
      userProgressProvider.notifier,
    );

    if (question.evaluate(state.answer)) {
      state = state.copyWith(
        phase: AnswerPhase.correct,
        correctCount: state.correctCount + 1,
        earnedXp: question.costsHeart
            ? state.earnedXp + AppConstants.xpPerCorrectAnswer
            : state.earnedXp,
      );
      if (question.costsHeart) {
        await audio.playCorrect();
      }
      return;
    }

    state = state.copyWith(
      phase: AnswerPhase.wrong,
      mistakeCount: state.mistakeCount + 1,
      // Show it again later in this run.
      queue: <String>[...state.queue, state.currentStep.id],
    );
    await audio.playWrong();

    if (!question.costsHeart) return;

    await progress.loseHeart();
    if (!ref.mounted) return;

    if (ref.read(heartsProvider) <= 0) {
      state = state.copyWith(outcome: LessonOutcome.outOfHearts);
    }
  }

  /// Moves to the next step, or finishes the lesson.
  Future<void> advance() async {
    if (state.isFinished) return;

    final int nextIndex = state.stepIndex + 1;
    if (nextIndex >= state.queue.length) {
      await _finish();
      return;
    }

    state = state.copyWith(
      stepIndex: nextIndex,
      phase: AnswerPhase.answering,
      clearAnswer: true,
    );
  }

  Future<void> _finish() async {
    final int totalXp = state.earnedXp + state.lesson.xpReward;
    final SoundPlayer audio = _audio;
    final UserProgressNotifier progress = ref.read(
      userProgressProvider.notifier,
    );

    state = state.copyWith(
      outcome: LessonOutcome.completed,
      earnedXp: totalXp,
      phase: AnswerPhase.answering,
      clearAnswer: true,
    );

    // Banked before any await on audio, so a learner who closes the results
    // screen instantly still keeps the XP.
    await progress.completeLesson(lessonId: lessonId, xpEarned: totalXp);
    await audio.playLessonComplete();
  }

  /// Plays the clip attached to the current question, if any.
  Future<void> replayAudio() =>
      _audio.playAsset(state.currentQuestion.audioAsset);

  Future<void> playAsset(String? assetPath) => _audio.playAsset(assetPath);

  /// Starts the lesson over from the first step, keeping XP already banked out
  /// of it — a fresh run earns fresh XP.
  void restart() {
    ref.invalidateSelf();
  }
}
