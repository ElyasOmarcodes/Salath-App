import 'package:flutter/material.dart';

import '../../../../core/theme/app_typography.dart';
import '../../../curriculum/domain/question.dart';
import '../../../curriculum/domain/question_answer.dart';
import '../../domain/quiz_state.dart';
import 'answer_option_tile.dart';
import 'question_prompt.dart';
import 'speaker_button.dart';

/// Four options, one right answer.
///
/// Options that carry audio double as the "pick the correct recitation"
/// exercise — the same widget covers both because the only difference is
/// whether a speaker icon is attached.
class McqQuestionView extends StatelessWidget {
  const McqQuestionView({
    required this.question,
    required this.answer,
    required this.phase,
    required this.onAnswerChanged,
    required this.onPlayAudio,
    super.key,
  });

  final MultipleChoiceQuestion question;
  final QuestionAnswer? answer;
  final AnswerPhase phase;
  final ValueChanged<QuestionAnswer?> onAnswerChanged;
  final ValueChanged<String> onPlayAudio;

  String? get _selectedId =>
      answer is ChoiceAnswer ? (answer! as ChoiceAnswer).optionId : null;

  OptionState _stateFor(ChoiceOption option) {
    final bool isSelected = option.id == _selectedId;

    return switch (phase) {
      AnswerPhase.answering =>
        isSelected ? OptionState.selected : OptionState.idle,
      // After checking, always reveal the right answer — including when the
      // learner got it right, so the association is reinforced either way.
      AnswerPhase.correct || AnswerPhase.wrong => switch ((
        option.id == question.correctOptionId,
        isSelected,
      )) {
        (true, _) => OptionState.correct,
        (false, true) => OptionState.wrong,
        (false, false) => OptionState.disabled,
      },
    };
  }

  @override
  Widget build(BuildContext context) {
    final bool locked = phase != AnswerPhase.answering;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: <Widget>[
        QuestionPrompt(
          prompt: question.prompt,
          recitation: question.recitation,
          audioAsset: question.audioAsset,
          onPlayAudio: onPlayAudio,
        ),
        const SizedBox(height: 24),
        for (final ChoiceOption option in question.options)
          Padding(
            padding: const EdgeInsets.only(bottom: 12),
            child: AnswerOptionTile(
              state: _stateFor(option),
              onTap: locked
                  ? null
                  : () => onAnswerChanged(
                      option.id == _selectedId ? null : ChoiceAnswer(option.id),
                    ),
              leading: option.hasAudio
                  ? SpeakerButton(
                      size: 38,
                      onPressed: () => onPlayAudio(option.audioAsset!),
                    )
                  : null,
              child: _OptionContent(option: option),
            ),
          ),
      ],
    );
  }
}

class _OptionContent extends StatelessWidget {
  const _OptionContent({required this.option});

  final ChoiceOption option;

  @override
  Widget build(BuildContext context) {
    final ThemeData theme = Theme.of(context);
    final String label = option.label.of(context);
    final String? arabic = option.arabic;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: <Widget>[
        if (option.imageAsset != null) ...<Widget>[
          ClipRRect(
            borderRadius: BorderRadius.circular(10),
            child: Image.asset(
              option.imageAsset!,
              height: 96,
              fit: BoxFit.contain,
              // A missing illustration must not break the question.
              errorBuilder: (_, _, _) => const SizedBox.shrink(),
            ),
          ),
          const SizedBox(height: 10),
        ],
        if (arabic != null && arabic.isNotEmpty)
          Directionality(
            textDirection: TextDirection.rtl,
            child: Text(
              arabic,
              style: AppTypography.arabic(context, fontSize: 22),
            ),
          ),
        if (label.isNotEmpty) Text(label, style: theme.textTheme.titleMedium),
      ],
    );
  }
}
