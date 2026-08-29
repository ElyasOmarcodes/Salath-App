import 'package:flutter/material.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/theme/app_theme.dart';
import '../../../../core/theme/app_typography.dart';
import '../../../curriculum/domain/question.dart';
import '../../../curriculum/domain/question_answer.dart';
import '../../domain/quiz_state.dart';
import 'question_prompt.dart';

/// Tap-to-build sentence ordering: a du'a broken into words, or the steps of
/// wudu, that the learner puts back in sequence.
///
/// Tapping a chip in the bank moves it to the answer line; tapping it in the
/// answer line sends it back. Tapping rather than dragging keeps it usable on
/// a small phone and with a mouse on Windows alike.
class ReorderQuestionView extends StatelessWidget {
  const ReorderQuestionView({
    required this.question,
    required this.answer,
    required this.phase,
    required this.onAnswerChanged,
    required this.onPlayAudio,
    super.key,
  });

  final ReorderQuestion question;
  final QuestionAnswer? answer;
  final AnswerPhase phase;
  final ValueChanged<QuestionAnswer?> onAnswerChanged;
  final ValueChanged<String> onPlayAudio;

  List<String> get _selected => answer is OrderAnswer
      ? (answer! as OrderAnswer).tokenIds
      : const <String>[];

  @override
  Widget build(BuildContext context) {
    final ThemeData theme = Theme.of(context);
    final bool locked = phase != AnswerPhase.answering;
    final List<String> selected = _selected;
    final List<ReorderToken> bank = question.tokens
        .where((ReorderToken t) => !selected.contains(t.id))
        .toList(growable: false);
    final String translation = question.translation.of(context);

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: <Widget>[
        QuestionPrompt(
          prompt: question.prompt,
          audioAsset: question.audioAsset,
          onPlayAudio: onPlayAudio,
        ),
        if (translation.isNotEmpty) ...<Widget>[
          const SizedBox(height: 8),
          Text(
            translation,
            style: theme.textTheme.bodyMedium?.copyWith(
              color: theme.colorScheme.onSurfaceVariant,
            ),
          ),
        ],
        const SizedBox(height: 24),

        // The answer line. Ruled like a writing pad so an empty slot reads as
        // "something goes here" rather than as blank space.
        _AnswerLines(
          child: Wrap(
            spacing: 8,
            runSpacing: 8,
            children: <Widget>[
              for (final String id in selected)
                _TokenChip(
                  label: question.tokenById(id).label.of(context),
                  state: switch (phase) {
                    AnswerPhase.answering => OptionChipState.selected,
                    AnswerPhase.correct => OptionChipState.correct,
                    AnswerPhase.wrong => OptionChipState.wrong,
                  },
                  onTap: locked
                      ? null
                      : () => onAnswerChanged(
                          _order(<String>[...selected]..remove(id)),
                        ),
                ),
            ],
          ),
        ),
        const SizedBox(height: 28),

        // The bank of remaining words.
        Wrap(
          spacing: 8,
          runSpacing: 8,
          children: <Widget>[
            for (final ReorderToken token in bank)
              _TokenChip(
                label: token.label.of(context),
                state: locked ? OptionChipState.disabled : OptionChipState.idle,
                onTap: locked
                    ? null
                    : () => onAnswerChanged(
                        _order(<String>[...selected, token.id]),
                      ),
              ),
          ],
        ),
      ],
    );
  }

  /// An empty selection means "no answer yet", so the Check button stays off.
  QuestionAnswer? _order(List<String> ids) =>
      ids.isEmpty ? null : OrderAnswer(ids);
}

class _AnswerLines extends StatelessWidget {
  const _AnswerLines({required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) {
    final Color line = Theme.of(context).colorScheme.outlineVariant;
    return Container(
      constraints: const BoxConstraints(minHeight: 76),
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 12),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(AppTheme.radius),
        border: Border.all(color: line, width: 2),
      ),
      child: Align(alignment: AlignmentDirectional.topStart, child: child),
    );
  }
}

enum OptionChipState { idle, selected, correct, wrong, disabled }

class _TokenChip extends StatelessWidget {
  const _TokenChip({required this.label, required this.state, this.onTap});

  final String label;
  final OptionChipState state;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    final ColorScheme scheme = Theme.of(context).colorScheme;
    final bool isDark = Theme.of(context).brightness == Brightness.dark;

    final (Color border, Color fill) = switch (state) {
      OptionChipState.idle => (scheme.outlineVariant, scheme.surface),
      OptionChipState.selected => (scheme.outlineVariant, scheme.surface),
      OptionChipState.correct => (
        AppColors.correct,
        isDark
            ? AppColors.correct.withValues(alpha: 0.20)
            : AppColors.correctSurface,
      ),
      OptionChipState.wrong => (
        AppColors.wrong,
        isDark
            ? AppColors.wrong.withValues(alpha: 0.20)
            : AppColors.wrongSurface,
      ),
      OptionChipState.disabled => (
        scheme.outlineVariant,
        scheme.surface.withValues(alpha: 0.5),
      ),
    };

    return Material(
      color: fill,
      borderRadius: BorderRadius.circular(12),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: Container(
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(12),
            border: Border.all(color: border, width: 2),
          ),
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
          child: Text(
            label,
            style: AppTypography.arabic(context, fontSize: 20).copyWith(
              height: 1.4,
              color: state == OptionChipState.disabled
                  ? scheme.onSurfaceVariant
                  : scheme.onSurface,
            ),
          ),
        ),
      ),
    );
  }
}
