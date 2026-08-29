import 'package:flutter_test/flutter_test.dart';
import 'package:salah_learn/features/curriculum/data/curriculum_repository.dart';
import 'package:salah_learn/features/curriculum/domain/curriculum.dart';
import 'package:salah_learn/features/curriculum/domain/lesson.dart';
import 'package:salah_learn/features/curriculum/domain/lesson_step.dart';
import 'package:salah_learn/features/curriculum/domain/question.dart';
import 'package:salah_learn/features/curriculum/domain/question_answer.dart';
import 'package:salah_learn/features/curriculum/domain/unit.dart';

/// Guards the *shipped* content, not a fixture.
///
/// A curriculum author adding a unit gets these checks for free: a typo in a
/// `correct` id or a missing Pashto string fails the build rather than
/// reaching a learner.
void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  late Curriculum curriculum;

  setUpAll(() async {
    curriculum = await const CurriculumRepository().load();
  });

  test('the bundled curriculum loads', () {
    expect(curriculum.isEmpty, isFalse);
    expect(curriculum.units, hasLength(greaterThanOrEqualTo(1)));
  });

  test('unit 1 teaches Wudu and has lessons', () {
    final Unit unit = curriculum.units.first;
    expect(unit.id, 'unit_wudu');
    expect(unit.lessons, isNotEmpty);
    expect(unit.color, isNotNull);
  });

  test('every unit, lesson and step id is unique', () {
    final Set<String> unitIds = <String>{};
    final Set<String> lessonIds = <String>{};

    for (final Unit unit in curriculum.units) {
      expect(unitIds.add(unit.id), isTrue, reason: 'duplicate unit ${unit.id}');

      for (final Lesson lesson in unit.lessons) {
        expect(
          lessonIds.add(lesson.id),
          isTrue,
          reason: 'duplicate lesson ${lesson.id}',
        );

        final Set<String> stepIds = <String>{};
        for (final LessonStep step in lesson.steps) {
          expect(
            stepIds.add(step.id),
            isTrue,
            reason: 'duplicate step ${step.id} in ${lesson.id}',
          );
        }
      }
    }
  });

  test('every lesson has steps and a positive XP reward', () {
    for (final Lesson lesson in curriculum.orderedLessons) {
      expect(lesson.steps, isNotEmpty, reason: lesson.id);
      expect(lesson.xpReward, greaterThan(0), reason: lesson.id);
    }
  });

  test('every question is answerable and has a Pashto and English prompt', () {
    for (final Lesson lesson in curriculum.orderedLessons) {
      for (final LessonStep step in lesson.steps) {
        final Question q = step.question;
        final String where = '${lesson.id}/${step.id}';

        expect(
          q.prompt.values['ps'],
          isNotEmpty,
          reason: '$where has no ps prompt',
        );
        expect(
          q.prompt.values['en'],
          isNotEmpty,
          reason: '$where has no en prompt',
        );

        switch (q) {
          case MultipleChoiceQuestion():
            expect(q.options.length, greaterThanOrEqualTo(2), reason: where);
            expect(
              q.options.map((ChoiceOption o) => o.id).toSet(),
              hasLength(q.options.length),
              reason: '$where has duplicate option ids',
            );
            expect(
              q.options.any((ChoiceOption o) => o.id == q.correctOptionId),
              isTrue,
              reason: '$where names a correct option that does not exist',
            );
          case ReorderQuestion():
            expect(q.tokens, isNotEmpty, reason: where);
            expect(
              q.correctOrder.length,
              q.tokens.length,
              reason: '$where orders a different number of tokens than it has',
            );
            expect(
              q.correctOrder.toSet(),
              q.tokens.map((ReorderToken t) => t.id).toSet(),
              reason:
                  '$where has a correctOrder that does not match its tokens',
            );
          case MatchQuestion():
            expect(q.pairs.length, greaterThanOrEqualTo(2), reason: where);
            expect(
              q.pairs.map((MatchPair p) => p.id).toSet(),
              hasLength(q.pairs.length),
              reason: '$where has duplicate pair ids',
            );
          case InfoQuestion():
            expect(
              q.body.isNotEmpty || q.recitation != null,
              isTrue,
              reason: '$where teaches nothing',
            );
        }
      }
    }
  });

  test('a correct run through every question is graded correct', () {
    // Exercises the real content against the real grading logic — a content
    // change that makes a question unanswerable shows up here.
    for (final Lesson lesson in curriculum.orderedLessons) {
      for (final LessonStep step in lesson.steps) {
        final Question q = step.question;
        final String where = '${lesson.id}/${step.id}';

        expect(
          q.evaluate(_perfectAnswer(q)),
          isTrue,
          reason: '$where cannot be answered',
        );
      }
    }
  });

  test('lessons are ordered and navigable', () {
    final List<Lesson> ordered = curriculum.orderedLessons;
    expect(curriculum.indexOfLesson(ordered.first.id), 0);
    expect(curriculum.lessonAfter(ordered.first.id)?.id, ordered[1].id);
    expect(curriculum.lessonAfter(ordered.last.id), isNull);
    expect(curriculum.unitOfLesson(ordered.first.id), isNotNull);
    expect(curriculum.lessonById('does_not_exist'), isNull);
  });
}

/// Builds the answer a learner who knows the material would give.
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
