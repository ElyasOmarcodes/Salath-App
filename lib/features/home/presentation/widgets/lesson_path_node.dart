import 'package:flutter/material.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/utils/app_constants.dart';
import '../../../curriculum/presentation/providers/curriculum_providers.dart';

/// One circular stop on the learning path.
///
/// The three states are drawn very differently on purpose: the learner should
/// be able to find their next lesson from across the room.
class LessonPathNode extends StatelessWidget {
  const LessonPathNode({
    required this.node,
    required this.onTap,
    this.diameter = 76,
    super.key,
  });

  final LessonNode node;
  final VoidCallback onTap;
  final double diameter;

  @override
  Widget build(BuildContext context) {
    final ColorScheme scheme = Theme.of(context).colorScheme;
    final Color accent = node.unit.color ?? AppColors.primary;

    final (Color fill, Color foreground, IconData icon) = switch (node.status) {
      LessonStatus.completed => (accent, Colors.white, Icons.check_rounded),
      LessonStatus.current => (accent, Colors.white, Icons.star_rounded),
      LessonStatus.locked => (
        scheme.surface,
        AppColors.locked,
        Icons.lock_rounded,
      ),
    };

    final bool isCurrent = node.status == LessonStatus.current;

    return Semantics(
      button: node.isPlayable,
      enabled: node.isPlayable,
      label: node.lesson.title.of(context),
      child: SizedBox(
        width: diameter + 16,
        height: diameter + 16,
        child: Stack(
          alignment: Alignment.center,
          children: <Widget>[
            // A halo marks the one lesson the learner should tap next.
            if (isCurrent)
              Container(
                width: diameter + 16,
                height: diameter + 16,
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  color: accent.withValues(alpha: 0.18),
                ),
              ),
            SizedBox(
              width: diameter,
              height: diameter,
              child: Material(
                color: fill,
                shape: CircleBorder(
                  side: BorderSide(
                    color: node.status == LessonStatus.locked
                        ? scheme.outlineVariant
                        : Colors.transparent,
                    width: 2,
                  ),
                ),
                clipBehavior: Clip.antiAlias,
                // A locked node still responds, so tapping it can explain why
                // it is locked instead of doing nothing.
                child: InkWell(
                  onTap: onTap,
                  child: Icon(icon, color: foreground, size: diameter * 0.42),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

/// The dotted connector drawn between two nodes.
class PathConnector extends StatelessWidget {
  const PathConnector({required this.isCleared, this.height = 34, super.key});

  final bool isCleared;
  final double height;

  @override
  Widget build(BuildContext context) {
    final Color color = isCleared
        ? AppColors.primary
        : Theme.of(context).colorScheme.outlineVariant;

    return SizedBox(
      height: height,
      child: Center(
        child: AnimatedContainer(
          duration: AppConstants.mediumAnimation,
          width: 6,
          height: height,
          decoration: BoxDecoration(
            color: color,
            borderRadius: BorderRadius.circular(3),
          ),
        ),
      ),
    );
  }
}
