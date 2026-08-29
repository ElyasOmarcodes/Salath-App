import 'package:easy_localization/easy_localization.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../gamification/presentation/providers/gamification_providers.dart';
import '../../../gamification/presentation/widgets/stat_chips.dart';
import '../../domain/quiz_state.dart';
import '../providers/quiz_controller.dart';

/// The end-of-lesson screen — a win to celebrate, or an out-of-hearts stop.
class LessonResultScreen extends ConsumerWidget {
  const LessonResultScreen({
    required this.lessonId,
    required this.state,
    super.key,
  });

  final String lessonId;
  final QuizState state;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final ThemeData theme = Theme.of(context);
    final bool won = state.outcome == LessonOutcome.completed;
    final Color accent = won ? AppColors.correct : AppColors.heart;

    return Scaffold(
      body: SafeArea(
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 16),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: <Widget>[
              const Spacer(),
              Icon(
                won
                    ? Icons.workspace_premium_rounded
                    : Icons.heart_broken_rounded,
                size: 96,
                color: accent,
              ),
              const SizedBox(height: 20),
              Text(
                won ? 'quiz.lessonComplete'.tr() : 'quiz.lessonFailed'.tr(),
                textAlign: TextAlign.center,
                style: theme.textTheme.headlineMedium?.copyWith(color: accent),
              ),
              const SizedBox(height: 10),
              Text(
                won
                    ? state.lesson.title.of(context)
                    : 'quiz.lessonFailedBody'.tr(),
                textAlign: TextAlign.center,
                style: theme.textTheme.bodyLarge?.copyWith(
                  color: theme.colorScheme.onSurfaceVariant,
                ),
              ),
              const SizedBox(height: 28),
              if (won)
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                  children: <Widget>[
                    _ResultTile(
                      icon: Icons.bolt_rounded,
                      color: AppColors.xp,
                      label: 'gamification.xp'.tr(),
                      value: '+${state.earnedXp}',
                    ),
                    _ResultTile(
                      icon: Icons.my_location_rounded,
                      color: AppColors.accent,
                      label: 'quiz.accuracy'.tr(),
                      value: '${(state.accuracy * 100).round()}%',
                    ),
                    _ResultTile(
                      icon: Icons.local_fire_department_rounded,
                      color: AppColors.streak,
                      label: 'gamification.streak'.tr(),
                      value: '${ref.watch(streakProvider)}',
                    ),
                  ],
                ),
              const SizedBox(height: 24),
              const LevelProgressBar(),
              const Spacer(),
              FilledButton(
                onPressed: () => context.pop(),
                child: Text(won ? 'common.continue'.tr() : 'common.close'.tr()),
              ),
              if (!won) ...<Widget>[
                const SizedBox(height: 10),
                OutlinedButton(
                  onPressed: () => ref
                      .read(quizControllerProvider(lessonId).notifier)
                      .restart(),
                  child: Text('common.retry'.tr()),
                ),
              ],
              const SizedBox(height: 8),
            ],
          ),
        ),
      ),
    );
  }
}

class _ResultTile extends StatelessWidget {
  const _ResultTile({
    required this.icon,
    required this.color,
    required this.label,
    required this.value,
  });

  final IconData icon;
  final Color color;
  final String label;
  final String value;

  @override
  Widget build(BuildContext context) {
    final ThemeData theme = Theme.of(context);
    return Column(
      mainAxisSize: MainAxisSize.min,
      children: <Widget>[
        Icon(icon, color: color, size: 30),
        const SizedBox(height: 6),
        Text(value, style: theme.textTheme.titleLarge?.copyWith(color: color)),
        Text(
          label,
          style: theme.textTheme.bodySmall?.copyWith(
            color: theme.colorScheme.onSurfaceVariant,
          ),
        ),
      ],
    );
  }
}
