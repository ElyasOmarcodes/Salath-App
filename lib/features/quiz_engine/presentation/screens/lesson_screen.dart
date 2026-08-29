import 'package:easy_localization/easy_localization.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/utils/app_constants.dart';
import '../../../gamification/presentation/widgets/stat_chips.dart';
import '../../domain/quiz_state.dart';
import '../providers/quiz_controller.dart';
import '../widgets/feedback_bar.dart';
import '../widgets/question_host.dart';
import 'lesson_result_screen.dart';

/// One lesson, one step at a time.
class LessonScreen extends ConsumerWidget {
  const LessonScreen({required this.lessonId, super.key});

  final String lessonId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final QuizState state = ref.watch(quizControllerProvider(lessonId));
    final QuizController controller = ref.read(
      quizControllerProvider(lessonId).notifier,
    );

    if (state.isFinished) {
      return LessonResultScreen(lessonId: lessonId, state: state);
    }

    return PopScope<Object?>(
      // Leaving mid-lesson throws the run away, so make it deliberate.
      canPop: false,
      onPopInvokedWithResult: (bool didPop, Object? result) async {
        if (didPop) return;
        final bool shouldLeave = await _confirmExit(context);
        if (shouldLeave && context.mounted) context.pop();
      },
      child: Scaffold(
        appBar: AppBar(
          leading: IconButton(
            icon: const Icon(Icons.close_rounded),
            tooltip: 'quiz.exitTitle'.tr(),
            onPressed: () async {
              final bool shouldLeave = await _confirmExit(context);
              if (shouldLeave && context.mounted) context.pop();
            },
          ),
          title: _LessonProgressBar(progress: state.progress),
          actions: const <Widget>[
            Padding(
              padding: EdgeInsets.only(right: 12, left: 12),
              child: Center(child: HeartsIndicator()),
            ),
          ],
        ),
        body: SafeArea(
          bottom: false,
          child: Column(
            children: <Widget>[
              Expanded(
                child: SingleChildScrollView(
                  padding: const EdgeInsets.fromLTRB(20, 16, 20, 24),
                  child: AnimatedSwitcher(
                    duration: AppConstants.mediumAnimation,
                    child: QuestionHost(
                      key: ValueKey<String>(
                        '${state.currentStep.id}#${state.stepIndex}',
                      ),
                      question: state.currentQuestion,
                      answer: state.answer,
                      phase: state.phase,
                      onAnswerChanged: controller.setAnswer,
                      onPlayAudio: controller.playAsset,
                    ),
                  ),
                ),
              ),
              FeedbackBar(
                phase: state.phase,
                canCheck: state.canCheck,
                correctAnswer: state.currentQuestion.correctAnswerLabel,
                onCheck: controller.check,
                onContinue: controller.advance,
              ),
            ],
          ),
        ),
      ),
    );
  }

  Future<bool> _confirmExit(BuildContext context) async {
    final bool? result = await showDialog<bool>(
      context: context,
      builder: (BuildContext context) => AlertDialog(
        title: Text('quiz.exitTitle'.tr()),
        content: Text('quiz.exitBody'.tr()),
        actions: <Widget>[
          TextButton(
            onPressed: () => Navigator.of(context).pop(false),
            child: Text('quiz.keepLearning'.tr()),
          ),
          TextButton(
            onPressed: () => Navigator.of(context).pop(true),
            style: TextButton.styleFrom(foregroundColor: AppColors.wrong),
            child: Text('quiz.exitConfirm'.tr()),
          ),
        ],
      ),
    );
    return result ?? false;
  }
}

class _LessonProgressBar extends StatelessWidget {
  const _LessonProgressBar({required this.progress});

  final double progress;

  @override
  Widget build(BuildContext context) {
    return ClipRRect(
      borderRadius: BorderRadius.circular(8),
      child: TweenAnimationBuilder<double>(
        tween: Tween<double>(begin: 0, end: progress),
        duration: AppConstants.mediumAnimation,
        curve: Curves.easeOut,
        builder: (BuildContext context, double value, _) =>
            LinearProgressIndicator(value: value),
      ),
    );
  }
}
