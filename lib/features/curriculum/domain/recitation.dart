import 'package:flutter/foundation.dart';

import 'localized_text.dart';

/// A piece of Arabic text a learner is meant to recite, with everything
/// needed to teach it: the script, how to say it, what it means, and how it
/// sounds.
@immutable
class Recitation {
  const Recitation({
    required this.arabic,
    this.transliteration = const LocalizedText.empty(),
    this.translation = const LocalizedText.empty(),
    this.audioAsset,
  });

  factory Recitation.fromJson(Map<String, dynamic> json) {
    return Recitation(
      arabic: json['arabic'] as String? ?? '',
      transliteration: localizedTextOrEmpty(json, 'transliteration'),
      translation: localizedTextOrEmpty(json, 'translation'),
      audioAsset: json['audio'] as String?,
    );
  }

  /// The Arabic script, fully vowelled.
  final String arabic;

  /// Latin (or local-script) transliteration, per language.
  final LocalizedText transliteration;

  /// What the words mean, per language.
  final LocalizedText translation;

  /// Optional recitation clip under `assets/audio/`.
  final String? audioAsset;

  bool get hasAudio => audioAsset != null && audioAsset!.isNotEmpty;
}
