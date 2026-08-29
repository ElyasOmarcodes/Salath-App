import 'package:easy_localization/easy_localization.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/utils/app_constants.dart';
import '../providers/gamification_providers.dart';

/// The row of hearts shown in the lesson app bar.
///
/// Spent hearts stay in place as outlines rather than disappearing, so the
/// learner can see at a glance how much margin is left.
class HeartsIndicator extends ConsumerWidget {
  const HeartsIndicator({this.showCount = false, super.key});

  final bool showCount;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final int hearts = ref.watch(heartsProvider);

    if (showCount) {
      return _StatChip(
        icon: Icons.favorite_rounded,
        color: AppColors.heart,
        label: '$hearts',
        semanticsLabel: 'gamification.hearts'.tr(),
      );
    }

    return Semantics(
      label: '${'gamification.hearts'.tr()}: $hearts',
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          for (int i = 0; i < AppConstants.maxHearts; i++)
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 1.5),
              child: Icon(
                i < hearts
                    ? Icons.favorite_rounded
                    : Icons.favorite_border_rounded,
                size: 20,
                color: i < hearts
                    ? AppColors.heart
                    : Theme.of(context).colorScheme.outlineVariant,
              ),
            ),
        ],
      ),
    );
  }
}

/// Day-streak badge.
class StreakChip extends ConsumerWidget {
  const StreakChip({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final int streak = ref.watch(streakProvider);
    return _StatChip(
      icon: Icons.local_fire_department_rounded,
      color: AppColors.streak,
      label: '$streak',
      semanticsLabel: 'gamification.streak'.tr(),
    );
  }
}

/// Total XP.
class XpChip extends ConsumerWidget {
  const XpChip({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final int xp = ref.watch(xpProvider);
    return _StatChip(
      icon: Icons.bolt_rounded,
      color: AppColors.xp,
      label: '$xp',
      semanticsLabel: 'gamification.xpLabel'.tr(),
    );
  }
}

class _StatChip extends StatelessWidget {
  const _StatChip({
    required this.icon,
    required this.color,
    required this.label,
    required this.semanticsLabel,
  });

  final IconData icon;
  final Color color;
  final String label;
  final String semanticsLabel;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      label: '$semanticsLabel: $label',
      excludeSemantics: true,
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          Icon(icon, color: color, size: 22),
          const SizedBox(width: 4),
          Text(
            label,
            style: Theme.of(context).textTheme.titleMedium
                ?.copyWith(color: color, fontWeight: FontWeight.w800),
          ),
        ],
      ),
    );
  }
}

/// Level number with a bar showing progress towards the next one.
class LevelProgressBar extends ConsumerWidget {
  const LevelProgressBar({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final ThemeData theme = Theme.of(context);
    final progress = ref.watch(userProgressProvider);

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: <Widget>[
        Row(
          children: <Widget>[
            Text(
              '${'gamification.level'.tr()} ${progress.level}',
              style: theme.textTheme.titleMedium,
            ),
            const Spacer(),
            Text(
              '${progress.xpIntoCurrentLevel} / ${AppConstants.xpPerLevel} '
              '${'gamification.xp'.tr()}',
              style: theme.textTheme.bodySmall?.copyWith(
                color: theme.colorScheme.onSurfaceVariant,
              ),
            ),
          ],
        ),
        const SizedBox(height: 8),
        ClipRRect(
          borderRadius: BorderRadius.circular(8),
          child: LinearProgressIndicator(
            value: progress.levelProgress,
            color: AppColors.xp,
            backgroundColor: theme.colorScheme.outlineVariant,
            minHeight: 10,
          ),
        ),
      ],
    );
  }
}
