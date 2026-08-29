import 'package:flutter/material.dart';

import '../../../curriculum/domain/question.dart';
import 'question_prompt.dart';

/// A teaching card: explain the thing before asking about it.
///
/// It has no interaction — the Continue button is live immediately — but it
/// sits in the same step queue as the exercises so a lesson can teach and test
/// in one uninterrupted flow.
class InfoQuestionView extends StatelessWidget {
  const InfoQuestionView({
    required this.question,
    required this.onPlayAudio,
    super.key,
  });

  final InfoQuestion question;
  final ValueChanged<String> onPlayAudio;

  @override
  Widget build(BuildContext context) {
    final ThemeData theme = Theme.of(context);
    final String body = question.body.of(context);

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: <Widget>[
        QuestionPrompt(
          prompt: question.prompt,
          recitation: question.recitation,
          audioAsset: question.audioAsset,
          onPlayAudio: onPlayAudio,
        ),
        if (question.imageAsset != null) ...<Widget>[
          const SizedBox(height: 20),
          ClipRRect(
            borderRadius: BorderRadius.circular(14),
            child: Image.asset(
              question.imageAsset!,
              height: 180,
              fit: BoxFit.contain,
              errorBuilder: (_, _, _) => const SizedBox.shrink(),
            ),
          ),
        ],
        if (body.isNotEmpty) ...<Widget>[
          const SizedBox(height: 20),
          Text(body, style: theme.textTheme.bodyLarge),
        ],
      ],
    );
  }
}
