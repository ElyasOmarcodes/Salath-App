import 'package:flutter/material.dart';

import '../../../curriculum/domain/question.dart';
import '../../../curriculum/domain/question_answer.dart';
import '../../domain/quiz_state.dart';
import 'info_question_view.dart';
import 'match_question_view.dart';
import 'mcq_question_view.dart';
import 'reorder_question_view.dart';

/// Picks the renderer for whatever question is on screen.
///
/// The switch is exhaustive over the sealed `Question` hierarchy, so adding a
/// new question type is a compile error here until it has a view — which is
/// exactly the reminder you want.
class QuestionHost extends StatelessWidget {
  const QuestionHost({
    required this.question,
    required this.answer,
    required this.phase,
    required this.onAnswerChanged,
    required this.onPlayAudio,
    super.key,
  });

  final Question question;
  final QuestionAnswer? answer;
  final AnswerPhase phase;
  final ValueChanged<QuestionAnswer?> onAnswerChanged;
  final ValueChanged<String> onPlayAudio;

  @override
  Widget build(BuildContext context) {
    return switch (question) {
      InfoQuestion() => InfoQuestionView(
        key: ValueKey<String>(question.id),
        question: question as InfoQuestion,
        onPlayAudio: onPlayAudio,
      ),
      MultipleChoiceQuestion() => McqQuestionView(
        key: ValueKey<String>(question.id),
        question: question as MultipleChoiceQuestion,
        answer: answer,
        phase: phase,
        onAnswerChanged: onAnswerChanged,
        onPlayAudio: onPlayAudio,
      ),
      ReorderQuestion() => ReorderQuestionView(
        key: ValueKey<String>(question.id),
        question: question as ReorderQuestion,
        answer: answer,
        phase: phase,
        onAnswerChanged: onAnswerChanged,
        onPlayAudio: onPlayAudio,
      ),
      MatchQuestion() => MatchQuestionView(
        key: ValueKey<String>(question.id),
        question: question as MatchQuestion,
        answer: answer,
        phase: phase,
        onAnswerChanged: onAnswerChanged,
        onPlayAudio: onPlayAudio,
      ),
    };
  }
}
