import 'dart:io';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:salah_learn/core/database/local_storage.dart';
import 'package:salah_learn/core/providers/app_providers.dart';
import 'package:salah_learn/core/utils/sound_player.dart';
import 'package:salah_learn/core/utils/app_constants.dart';
import 'package:salah_learn/features/curriculum/data/curriculum_repository.dart';
import 'package:salah_learn/features/curriculum/domain/curriculum.dart';
import 'package:salah_learn/features/curriculum/domain/lesson.dart';
import 'package:salah_learn/features/curriculum/domain/question.dart';
import 'package:salah_learn/features/curriculum/domain/question_answer.dart';
import 'package:salah_learn/features/gamification/presentation/providers/gamification_providers.dart';
import 'package:salah_learn/features/quiz_engine/domain/quiz_state.dart';
import 'package:salah_learn/features/quiz_engine/presentation/providers/quiz_controller.dart';

/// Drives the quiz engine end to end over the real Wudu unit.
void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  late Curriculum curriculum;
  late String firstLessonId;
  late Directory tempDir;
  late ProviderContainer container;
  int boxCounter = 0;

  setUpAll(() async {
    curriculum = await const CurriculumRepository().load();
    firstLessonId = curriculum.orderedLessons.first.id;
  });

  setUp(() async {
    tempDir = await Directory.systemTemp.createTemp('salah_learn_test');
    final LocalStorage storage = await LocalStorage.openAt(
      tempDir.path,
      boxName: 'test_box_${boxCounter++}',
    );
    container = ProviderContainer(
      overrides: [
        localStorageProvider.overrideWithValue(storage),
        curriculumProvider.overrideWithValue(curriculum),
        // No audio backend in tests.
        soundPlayerProvider.overrideWithValue(const SilentSoundPlayer()),
      ],
    );
  });

  tearDown(() async {
    container.dispose();
    await tempDir.delete(recursive: true);
  });

  /// Keeps the auto-disposed quiz provider alive for the length of a test,
  /// standing in for the `ref.watch` the lesson screen holds.
  QuizController openLesson(String lessonId) {
    container.listen(
      quizControllerProvider(lessonId),
      (QuizState? _, QuizState _) {},
      fireImmediately: true,
    );
    return container.read(quizControllerProvider(lessonId).notifier);
  }

  /// Answers the current step correctly and moves on.
  Future<void> answerCorrectly(QuizController controller) async {
    final QuizState state = container.read(
      quizControllerProvider(controller.lessonId),
    );
    controller.setAnswer(_perfectAnswer(state.currentQuestion));
    await controller.check();
    await controller.advance();
  }

  test('a lesson starts on its first step with a full queue', () {
    final QuizState state = container.read(
      quizControllerProvider(firstLessonId),
    );
    final Lesson lesson = curriculum.orderedLessons.first;

    expect(state.stepIndex, 0);
    expect(state.queue, hasLength(lesson.steps.length));
    expect(state.phase, AnswerPhase.answering);
    expect(state.outcome, LessonOutcome.inProgress);
  });

  test(
    'a perfect run completes the lesson and banks XP and a streak',
    () async {
      final QuizController controller = openLesson(firstLessonId);

      // Bounded so a bug in `advance` fails the test rather than hanging it.
      for (int i = 0; i < 50; i++) {
        if (container.read(quizControllerProvider(firstLessonId)).isFinished) {
          break;
        }
        await answerCorrectly(controller);
      }

      final QuizState state = container.read(
        quizControllerProvider(firstLessonId),
      );
      expect(state.outcome, LessonOutcome.completed);
      expect(state.mistakeCount, 0);
      expect(state.accuracy, 1.0);

      final progress = container.read(userProgressProvider);
      expect(progress.completedLessonIds, contains(firstLessonId));
      expect(progress.xp, state.earnedXp);
      expect(
        progress.xp,
        greaterThan(curriculum.orderedLessons.first.xpReward),
      );
      expect(progress.streakDays, 1);
      // A clean run costs nothing.
      expect(progress.hearts, AppConstants.maxHearts);
    },
  );

  test('a wrong answer costs a heart and re-queues the question', () async {
    final QuizController controller = openLesson(firstLessonId);

    // Step 0 of lesson 1 is a teaching card; move past it to a real question.
    await answerCorrectly(controller);

    final QuizState before = container.read(
      quizControllerProvider(firstLessonId),
    );
    final int queueLengthBefore = before.queue.length;
    expect(before.currentQuestion, isA<MultipleChoiceQuestion>());

    final MultipleChoiceQuestion question =
        before.currentQuestion as MultipleChoiceQuestion;
    final ChoiceOption wrong = question.options.firstWhere(
      (ChoiceOption o) => o.id != question.correctOptionId,
    );

    controller.setAnswer(ChoiceAnswer(wrong.id));
    await controller.check();

    final QuizState after = container.read(
      quizControllerProvider(firstLessonId),
    );
    expect(after.phase, AnswerPhase.wrong);
    expect(after.mistakeCount, 1);
    expect(after.queue.length, queueLengthBefore + 1);
    expect(
      container.read(heartsProvider),
      AppConstants.maxHearts - 1,
      reason: 'a wrong answer should cost exactly one heart',
    );
  });

  test('the answer is locked once the step has been checked', () async {
    final QuizController controller = openLesson(firstLessonId);
    await answerCorrectly(controller);

    final QuizState state = container.read(
      quizControllerProvider(firstLessonId),
    );
    final MultipleChoiceQuestion question =
        state.currentQuestion as MultipleChoiceQuestion;

    controller.setAnswer(ChoiceAnswer(question.correctOptionId));
    await controller.check();

    // Trying to change the answer after checking must be a no-op.
    final ChoiceOption other = question.options.firstWhere(
      (ChoiceOption o) => o.id != question.correctOptionId,
    );
    controller.setAnswer(ChoiceAnswer(other.id));

    expect(
      container.read(quizControllerProvider(firstLessonId)).answer,
      ChoiceAnswer(question.correctOptionId),
    );
  });

  test('running out of hearts ends the run', () async {
    final QuizController controller = openLesson(firstLessonId);

    // Answer every gradeable question wrong until the hearts are gone.
    // Bounded so a bug fails the test instead of hanging it.
    for (int i = 0; i < 40; i++) {
      final QuizState state = container.read(
        quizControllerProvider(firstLessonId),
      );
      if (state.isFinished || container.read(heartsProvider) == 0) break;

      final Question question = state.currentQuestion;
      if (question is MultipleChoiceQuestion) {
        controller.setAnswer(
          ChoiceAnswer(
            question.options
                .firstWhere(
                  (ChoiceOption o) => o.id != question.correctOptionId,
                )
                .id,
          ),
        );
        await controller.check();
      } else {
        // Teaching cards and other types: answer correctly and move past them.
        controller.setAnswer(_perfectAnswer(question));
        await controller.check();
      }
      await controller.advance();
    }

    expect(container.read(heartsProvider), 0);
    expect(
      container.read(quizControllerProvider(firstLessonId)).outcome,
      LessonOutcome.outOfHearts,
    );
  });

  test('progress is written through to storage', () async {
    final QuizController controller = openLesson(firstLessonId);
    for (int i = 0; i < 50; i++) {
      if (container.read(quizControllerProvider(firstLessonId)).isFinished) {
        break;
      }
      await answerCorrectly(controller);
    }

    // A fresh repository reading the same box must see the finished lesson.
    final reloaded = container.read(progressRepositoryProvider).load();
    expect(reloaded.completedLessonIds, contains(firstLessonId));
    expect(reloaded.xp, greaterThan(0));
  });
}

QuestionAnswer? _perfectAnswer(Question question) {
  return switch (question) {
    InfoQuestion() => null,
    MultipleChoiceQuestion() => ChoiceAnswer(question.correctOptionId),
    ReorderQuestion() => OrderAnswer(question.correctOrder),
    MatchQuestion() => MatchAnswer(<String, String>{
      for (final MatchPair pair in question.pairs) pair.id: pair.id,
    }),
  };
}
