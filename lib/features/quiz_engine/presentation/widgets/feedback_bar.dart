import 'package:easy_localization/easy_localization.dart';
import 'package:flutter/material.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/theme/app_theme.dart';
import '../../../curriculum/domain/localized_text.dart';
import '../../domain/quiz_state.dart';

/// The slab that slides up under a checked answer.
///
/// It carries both the verdict and the button that moves on, so after
/// checking, the learner's eyes and their next tap are in the same place.
class FeedbackBar extends StatelessWidget {
  const FeedbackBar({
    required this.phase,
    required this.correctAnswer,
    required this.onContinue,
    required this.onCheck,
    required this.canCheck,
    super.key,
  });

  final AnswerPhase phase;
  final LocalizedText correctAnswer;
  final VoidCallback onContinue;
  final VoidCallback onCheck;
  final bool canCheck;

  @override
  Widget build(BuildContext context) {
    final ThemeData theme = Theme.of(context);
    final bool isDark = theme.brightness == Brightness.dark;

    final (Color? background, Color? foreground) = switch (phase) {
      AnswerPhase.answering => (null, null),
      AnswerPhase.correct => (
        isDark
            ? AppColors.correct.withValues(alpha: 0.16)
            : AppColors.correctSurface,
        AppColors.primaryDark,
      ),
      AnswerPhase.wrong => (
        isDark
            ? AppColors.wrong.withValues(alpha: 0.16)
            : AppColors.wrongSurface,
        AppColors.wrong,
      ),
    };

    return Container(
      width: double.infinity,
      color: background,
      child: SafeArea(
        top: false,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(20, 16, 20, 16),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: <Widget>[
              if (phase != AnswerPhase.answering) ...<Widget>[
                _Verdict(
                  phase: phase,
                  foreground: foreground!,
                  correctAnswer: correctAnswer,
                ),
                const SizedBox(height: 14),
              ],
              if (phase == AnswerPhase.answering)
                FilledButton(
                  onPressed: canCheck ? onCheck : null,
                  child: Text('common.check'.tr()),
                )
              else
                FilledButton(
                  onPressed: onContinue,
                  style: FilledButton.styleFrom(
                    backgroundColor: phase == AnswerPhase.correct
                        ? AppColors.correct
                        : AppColors.wrong,
                    foregroundColor: Colors.white,
                    shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(
                        AppTheme.buttonRadius,
                      ),
                    ),
                  ),
                  child: Text('common.continue'.tr()),
                ),
            ],
          ),
        ),
      ),
    );
  }
}

class _Verdict extends StatelessWidget {
  const _Verdict({
    required this.phase,
    required this.foreground,
    required this.correctAnswer,
  });

  final AnswerPhase phase;
  final Color foreground;
  final LocalizedText correctAnswer;

  @override
  Widget build(BuildContext context) {
    final ThemeData theme = Theme.of(context);
    final bool isCorrect = phase == AnswerPhase.correct;
    final String answerText = correctAnswer.of(context);

    return Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: <Widget>[
        Icon(
          isCorrect ? Icons.check_circle_rounded : Icons.cancel_rounded,
          color: foreground,
          size: 28,
        ),
        const SizedBox(width: 12),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: <Widget>[
              Text(
                isCorrect
                    ? 'quiz.correctFeedback'.tr()
                    : 'quiz.wrongFeedback'.tr(),
                style: theme.textTheme.titleLarge?.copyWith(color: foreground),
              ),
              if (!isCorrect && answerText.isNotEmpty) ...<Widget>[
                const SizedBox(height: 4),
                Text(
                  '${'quiz.correctAnswerIs'.tr()} $answerText',
                  style: theme.textTheme.bodyMedium?.copyWith(
                    color: foreground,
                  ),
                ),
              ],
            ],
          ),
        ),
      ],
    );
  }
}
