import 'dart:math' as math;

import 'package:easy_localization/easy_localization.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/router/app_routes.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../curriculum/domain/unit.dart';
import '../../../curriculum/presentation/providers/curriculum_providers.dart';
import '../../../gamification/presentation/providers/gamification_providers.dart';
import '../../../gamification/presentation/widgets/stat_chips.dart';
import '../widgets/lesson_path_node.dart';
import '../widgets/unit_header.dart';

/// The dashboard: the learning path, with the learner's stats above it.
class HomeScreen extends ConsumerWidget {
  const HomeScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final List<LessonNode> path = ref.watch(lessonPathProvider);

    return Scaffold(
      appBar: AppBar(
        titleSpacing: 20,
        title: Row(
          children: <Widget>[
            const StreakChip(),
            const SizedBox(width: 18),
            const XpChip(),
            const Spacer(),
            const HeartsIndicator(showCount: true),
          ],
        ),
        actions: <Widget>[
          IconButton(
            icon: const Icon(Icons.settings_outlined),
            tooltip: 'settings.title'.tr(),
            onPressed: () => context.pushNamed(AppRoutes.settingsName),
          ),
        ],
      ),
      body: SafeArea(
        child: path.isEmpty
            ? const _EmptyCurriculum()
            : _LearningPath(path: path),
      ),
    );
  }
}

class _LearningPath extends ConsumerWidget {
  const _LearningPath({required this.path});

  final List<LessonNode> path;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    // Insert a header each time the unit changes, so the flat path still reads
    // as chapters.
    final List<Widget> children = <Widget>[const _Greeting()];

    Unit? previousUnit;
    for (final LessonNode node in path) {
      if (node.unit.id != previousUnit?.id) {
        children.add(
          Padding(
            padding: const EdgeInsets.fromLTRB(20, 28, 20, 20),
            child: UnitHeader(unit: node.unit),
          ),
        );
        previousUnit = node.unit;
      } else {
        children.add(
          PathConnector(isCleared: node.status != LessonStatus.locked),
        );
      }
      children.add(_PositionedNode(node: node));
    }

    children.add(const SizedBox(height: 48));

    return ListView(padding: EdgeInsets.zero, children: children);
  }
}

/// Offsets each node along a gentle sine wave — the winding-path look — while
/// keeping the whole thing inside the screen on narrow devices.
class _PositionedNode extends ConsumerWidget {
  const _PositionedNode({required this.node});

  final LessonNode node;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final double width = MediaQuery.sizeOf(context).width;
    final double amplitude = math.min(width * 0.22, 96);
    final double offset = math.sin(node.indexInPath * math.pi / 2) * amplitude;

    return Align(
      // AlignmentDirectional keeps the wave mirrored correctly in RTL.
      alignment: AlignmentDirectional(
        (offset / (width / 2)).clamp(-1.0, 1.0),
        0,
      ),
      child: LessonPathNode(node: node, onTap: () => _openLesson(context, ref)),
    );
  }

  void _openLesson(BuildContext context, WidgetRef ref) {
    if (node.status == LessonStatus.locked) {
      ScaffoldMessenger.of(context)
        ..hideCurrentSnackBar()
        ..showSnackBar(SnackBar(content: Text('home.unlockHint'.tr())));
      return;
    }

    if (ref.read(heartsProvider) <= 0) {
      _showOutOfHearts(context, ref);
      return;
    }

    context.pushNamed(
      AppRoutes.lessonName,
      pathParameters: <String, String>{'lessonId': node.lesson.id},
    );
  }

  void _showOutOfHearts(BuildContext context, WidgetRef ref) {
    final Duration? wait = ref.read(nextHeartInProvider);
    showDialog<void>(
      context: context,
      builder: (BuildContext context) => AlertDialog(
        icon: const Icon(
          Icons.heart_broken_rounded,
          color: AppColors.heart,
          size: 40,
        ),
        title: Text('gamification.outOfHeartsTitle'.tr()),
        content: Text(
          <String>[
            'gamification.outOfHeartsBody'.tr(),
            if (wait != null)
              'gamification.refillIn'.tr(args: <String>[_formatWait(wait)]),
          ].join('\n\n'),
          textAlign: TextAlign.center,
        ),
        actions: <Widget>[
          TextButton(
            onPressed: () => Navigator.of(context).pop(),
            child: Text('common.close'.tr()),
          ),
        ],
      ),
    );
  }

  static String _formatWait(Duration duration) {
    final int minutes = duration.inMinutes;
    final int seconds = duration.inSeconds % 60;
    return '$minutes:${seconds.toString().padLeft(2, '0')}';
  }
}

class _Greeting extends ConsumerWidget {
  const _Greeting();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final ThemeData theme = Theme.of(context);
    final double overall = ref.watch(overallProgressProvider);

    return Padding(
      padding: const EdgeInsets.fromLTRB(20, 8, 20, 0),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: <Widget>[
          Text('home.greeting'.tr(), style: theme.textTheme.headlineMedium),
          const SizedBox(height: 4),
          Text(
            'home.subtitle'.tr(),
            style: theme.textTheme.bodyMedium?.copyWith(
              color: theme.colorScheme.onSurfaceVariant,
            ),
          ),
          const SizedBox(height: 18),
          ClipRRect(
            borderRadius: BorderRadius.circular(8),
            child: LinearProgressIndicator(
              value: overall,
              minHeight: 8,
              color: AppColors.primary,
              backgroundColor: theme.colorScheme.outlineVariant,
            ),
          ),
        ],
      ),
    );
  }
}

class _EmptyCurriculum extends StatelessWidget {
  const _EmptyCurriculum();

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(32),
        child: Text(
          'common.errorTitle'.tr(),
          textAlign: TextAlign.center,
          style: Theme.of(context).textTheme.titleMedium,
        ),
      ),
    );
  }
}
