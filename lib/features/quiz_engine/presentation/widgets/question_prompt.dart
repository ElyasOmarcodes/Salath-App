import 'package:flutter/material.dart';

import '../../../../core/theme/app_typography.dart';
import '../../../curriculum/domain/localized_text.dart';
import '../../../curriculum/domain/recitation.dart';
import 'speaker_button.dart';

/// The instruction at the top of every question, plus the optional Arabic
/// passage the question is about.
class QuestionPrompt extends StatelessWidget {
  const QuestionPrompt({
    required this.prompt,
    this.recitation,
    this.audioAsset,
    this.onPlayAudio,
    super.key,
  });

  final LocalizedText prompt;
  final Recitation? recitation;
  final String? audioAsset;
  final ValueChanged<String>? onPlayAudio;

  @override
  Widget build(BuildContext context) {
    final ThemeData theme = Theme.of(context);
    final String text = prompt.of(context);

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: <Widget>[
        Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: <Widget>[
            if (audioAsset != null && onPlayAudio != null) ...<Widget>[
              SpeakerButton(onPressed: () => onPlayAudio!(audioAsset!)),
              const SizedBox(width: 12),
            ],
            Expanded(child: Text(text, style: theme.textTheme.headlineSmall)),
          ],
        ),
        if (recitation != null) ...<Widget>[
          const SizedBox(height: 20),
          _RecitationCard(recitation: recitation!, onPlayAudio: onPlayAudio),
        ],
      ],
    );
  }
}

class _RecitationCard extends StatelessWidget {
  const _RecitationCard({required this.recitation, this.onPlayAudio});

  final Recitation recitation;
  final ValueChanged<String>? onPlayAudio;

  @override
  Widget build(BuildContext context) {
    final ThemeData theme = Theme.of(context);
    final String translation = recitation.translation.of(context);
    final String transliteration = recitation.transliteration.of(context);

    return Card(
      child: Padding(
        padding: const EdgeInsets.all(18),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: <Widget>[
            // Arabic is always laid out RTL, whatever the UI language is.
            Directionality(
              textDirection: TextDirection.rtl,
              child: Text(
                recitation.arabic,
                textAlign: TextAlign.center,
                style: AppTypography.arabic(context),
              ),
            ),
            if (transliteration.isNotEmpty) ...<Widget>[
              const SizedBox(height: 10),
              Text(
                transliteration,
                textAlign: TextAlign.center,
                style: AppTypography.transliteration(context),
              ),
            ],
            if (translation.isNotEmpty) ...<Widget>[
              const SizedBox(height: 10),
              Text(
                translation,
                textAlign: TextAlign.center,
                style: theme.textTheme.bodyMedium?.copyWith(
                  color: theme.colorScheme.onSurfaceVariant,
                ),
              ),
            ],
            if (recitation.hasAudio && onPlayAudio != null) ...<Widget>[
              const SizedBox(height: 14),
              Align(
                child: SpeakerButton(
                  onPressed: () => onPlayAudio!(recitation.audioAsset!),
                ),
              ),
            ],
          ],
        ),
      ),
    );
  }
}
