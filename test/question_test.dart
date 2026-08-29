import 'package:flutter_test/flutter_test.dart';
import 'package:salah_learn/features/curriculum/domain/localized_text.dart';
import 'package:salah_learn/features/curriculum/domain/question.dart';
import 'package:salah_learn/features/curriculum/domain/question_answer.dart';

void main() {
  group('LocalizedText', () {
    test('resolves the requested language', () {
      const LocalizedText text = LocalizedText(<String, String>{
        'ps': 'اودس',
        'en': 'Wudu',
      });
      expect(text.resolve('ps'), 'اودس');
      expect(text.resolve('en'), 'Wudu');
    });

    test('falls back to English, then to anything present', () {
      const LocalizedText withEn = LocalizedText(<String, String>{
        'en': 'Wudu',
      });
      expect(withEn.resolve('ur'), 'Wudu');

      const LocalizedText psOnly = LocalizedText(<String, String>{
        'ps': 'اودس',
      });
      expect(psOnly.resolve('ur'), 'اودس');
    });

    test('a bare string in JSON is treated as language-neutral', () {
      final LocalizedText text = LocalizedText.fromJson('أَشْهَدُ');
      expect(text.resolve('ps'), 'أَشْهَدُ');
      expect(text.resolve('en'), 'أَشْهَدُ');
    });
  });

  group('MultipleChoiceQuestion', () {
    final MultipleChoiceQuestion question = MultipleChoiceQuestion.fromJson(
      <String, dynamic>{
        'id': 'q1',
        'type': 'mcq',
        'prompt': <String, dynamic>{'en': 'What comes before prayer?'},
        'correct': 'b',
        'options': <dynamic>[
          <String, dynamic>{
            'id': 'a',
            'label': <String, dynamic>{'en': 'Sleep'},
          },
          <String, dynamic>{
            'id': 'b',
            'label': <String, dynamic>{'en': 'Wudu'},
          },
        ],
      },
    );

    test('accepts the right option', () {
      expect(question.evaluate(const ChoiceAnswer('b')), isTrue);
    });

    test(
      'rejects a wrong option, a missing answer and a wrong answer type',
      () {
        expect(question.evaluate(const ChoiceAnswer('a')), isFalse);
        expect(question.evaluate(null), isFalse);
        expect(question.evaluate(const OrderAnswer(<String>['b'])), isFalse);
      },
    );

    test('reveals the right answer by label', () {
      expect(question.correctAnswerLabel.resolve('en'), 'Wudu');
    });

    test('is checkable as soon as an option is picked', () {
      expect(question.isComplete(null), isFalse);
      expect(question.isComplete(const ChoiceAnswer('a')), isTrue);
    });
  });

  group('ReorderQuestion', () {
    final ReorderQuestion question = ReorderQuestion.fromJson(<String, dynamic>{
      'id': 'q2',
      'type': 'reorder',
      'prompt': <String, dynamic>{'en': 'Order the words'},
      'correctOrder': <dynamic>['t1', 't2', 't3'],
      'tokens': <dynamic>[
        <String, dynamic>{'id': 't1', 'label': 'أَشْهَدُ'},
        <String, dynamic>{'id': 't2', 'label': 'أَنْ'},
        <String, dynamic>{'id': 't3', 'label': 'لَا إِلٰهَ'},
      ],
    });

    test('accepts only the exact sequence', () {
      expect(
        question.evaluate(const OrderAnswer(<String>['t1', 't2', 't3'])),
        isTrue,
      );
      expect(
        question.evaluate(const OrderAnswer(<String>['t2', 't1', 't3'])),
        isFalse,
      );
    });

    test('rejects an incomplete sequence', () {
      expect(
        question.evaluate(const OrderAnswer(<String>['t1', 't2'])),
        isFalse,
      );
    });

    test('joins the tokens for the answer reveal', () {
      expect(
        question.correctAnswerLabel.resolve('en'),
        'أَشْهَدُ أَنْ لَا إِلٰهَ',
      );
    });
  });

  group('MatchQuestion', () {
    final MatchQuestion question = MatchQuestion.fromJson(<String, dynamic>{
      'id': 'q3',
      'type': 'match',
      'prompt': <String, dynamic>{'en': 'Match the pairs'},
      'pairs': <dynamic>[
        <String, dynamic>{
          'id': 'p1',
          'left': <String, dynamic>{'en': 'The face'},
          'right': <String, dynamic>{'en': 'Is washed'},
        },
        <String, dynamic>{
          'id': 'p2',
          'left': <String, dynamic>{'en': 'The head'},
          'right': <String, dynamic>{'en': 'Is wiped'},
        },
      ],
    });

    test('every left item must point at its own pair', () {
      expect(
        question.evaluate(
          const MatchAnswer(<String, String>{'p1': 'p1', 'p2': 'p2'}),
        ),
        isTrue,
      );
      expect(
        question.evaluate(
          const MatchAnswer(<String, String>{'p1': 'p2', 'p2': 'p1'}),
        ),
        isFalse,
      );
    });

    test('a partial mapping is neither complete nor correct', () {
      const MatchAnswer partial = MatchAnswer(<String, String>{'p1': 'p1'});
      expect(question.isComplete(partial), isFalse);
      expect(question.evaluate(partial), isFalse);
    });

    test('assigning a right item to a second left item releases the first', () {
      const MatchAnswer answer = MatchAnswer(<String, String>{'p1': 'p2'});
      final MatchAnswer reassigned = answer.withAssignment('p2', 'p2');
      expect(reassigned.assignments, <String, String>{'p2': 'p2'});
    });
  });

  group('InfoQuestion', () {
    final InfoQuestion question = InfoQuestion.fromJson(<String, dynamic>{
      'id': 'q4',
      'type': 'info',
      'prompt': <String, dynamic>{'en': 'What is Wudu?'},
      'body': <String, dynamic>{'en': 'Ritual purification.'},
    });

    test(
      'is always complete and always correct — there is nothing to fail',
      () {
        expect(question.isComplete(null), isTrue);
        expect(question.evaluate(null), isTrue);
      },
    );

    test('does not cost a heart', () {
      expect(question.costsHeart, isFalse);
    });
  });

  test('Question.fromJson dispatches on the type field', () {
    expect(
      Question.fromJson(<String, dynamic>{
        'id': 'x',
        'type': 'info',
        'prompt': <String, dynamic>{'en': 'Hi'},
        'body': <String, dynamic>{'en': 'There'},
      }),
      isA<InfoQuestion>(),
    );
    expect(
      () => Question.fromJson(<String, dynamic>{'id': 'x', 'type': 'nope'}),
      throwsA(isA<FormatException>()),
    );
  });
}
