import 'package:flutter/material.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/theme/app_theme.dart';
import '../../../../core/utils/app_constants.dart';

/// Visual state of a selectable card in the quiz.
enum OptionState { idle, selected, correct, wrong, disabled }

/// The one card style shared by every question type.
///
/// Centralising it means a selected option in a multiple-choice question and a
/// selected chip in a matching question read identically — the learner learns
/// the visual language once.
class AnswerOptionTile extends StatelessWidget {
  const AnswerOptionTile({
    required this.child,
    required this.state,
    this.onTap,
    this.padding = const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
    this.leading,
    super.key,
  });

  final Widget child;
  final OptionState state;
  final VoidCallback? onTap;
  final EdgeInsetsGeometry padding;
  final Widget? leading;

  @override
  Widget build(BuildContext context) {
    final ColorScheme scheme = Theme.of(context).colorScheme;
    final bool isDark = Theme.of(context).brightness == Brightness.dark;

    final (Color border, Color fill) = switch (state) {
      OptionState.idle => (scheme.outlineVariant, scheme.surface),
      OptionState.selected => (
        AppColors.accent,
        AppColors.accent.withValues(alpha: isDark ? 0.18 : 0.10),
      ),
      OptionState.correct => (
        AppColors.correct,
        isDark
            ? AppColors.correct.withValues(alpha: 0.20)
            : AppColors.correctSurface,
      ),
      OptionState.wrong => (
        AppColors.wrong,
        isDark
            ? AppColors.wrong.withValues(alpha: 0.20)
            : AppColors.wrongSurface,
      ),
      OptionState.disabled => (
        scheme.outlineVariant,
        scheme.surface.withValues(alpha: 0.5),
      ),
    };

    return AnimatedContainer(
      duration: AppConstants.shortAnimation,
      curve: Curves.easeOut,
      decoration: BoxDecoration(
        color: fill,
        borderRadius: BorderRadius.circular(AppTheme.radius),
        border: Border.all(color: border, width: 2),
      ),
      clipBehavior: Clip.antiAlias,
      child: Material(
        color: Colors.transparent,
        child: InkWell(
          onTap: state == OptionState.disabled ? null : onTap,
          child: Padding(
            padding: padding,
            child: Row(
              children: <Widget>[
                if (leading != null) ...<Widget>[
                  leading!,
                  const SizedBox(width: 12),
                ],
                Expanded(child: child),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
