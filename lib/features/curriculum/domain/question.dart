import 'package:flutter/foundation.dart';

import 'localized_text.dart';
import 'question_answer.dart';
import 'recitation.dart';

/// The interaction styles the quiz engine knows how to render.
enum QuestionType {
  /// A teaching card — text, Arabic, optionally audio. Always "correct".
  info('info'),

  /// Four options, one right answer.
  multipleChoice('mcq'),

  /// Shuffled tokens the learner puts back in order.
  reorder('reorder'),

  /// Left column joined to right column; the left side may be audio.
  match('match');

  const QuestionType(this.id);

  final String id;

  static QuestionType fromId(String id) {
    return QuestionType.values.firstWhere(
      (QuestionType t) => t.id == id,
      orElse: () => throw FormatException('Unknown question type "$id"'),
    );
  }
}

/// One thing asked of the learner.
///
/// Sealed so the quiz engine can switch over the variants exhaustively — a new
/// question type will not compile until every renderer handles it.
@immutable
sealed class Question {
  const Question({
    required this.id,
    required this.prompt,
    this.audioAsset,
    this.imageAsset,
  });

  /// Stable id, unique inside its lesson.
  final String id;

  /// The instruction shown above the interaction.
  final LocalizedText prompt;

  /// Clip played when the question appears / when the speaker is tapped.
  final String? audioAsset;

  /// Illustration shown with the prompt.
  final String? imageAsset;

  QuestionType get type;

  /// Whether [answer] is right. A null answer is never right.
  bool evaluate(QuestionAnswer? answer);

  /// Whether [answer] is finished enough to be graded.
  ///
  /// Drives the Check button. Most questions need only *an* answer; matching
  /// needs every pair joined, which is why this is the question's call rather
  /// than a null check in the UI.
  bool isComplete(QuestionAnswer? answer) => answer != null;

  /// Human-readable correct answer, shown after a wrong attempt.
  LocalizedText get correctAnswerLabel;

  bool get hasAudio => audioAsset != null && audioAsset!.isNotEmpty;

  /// Whether a wrong attempt should cost a heart. Teaching cards do not.
  bool get costsHeart => type != QuestionType.info;

  static Question fromJson(Map<String, dynamic> json) {
    final QuestionType type = QuestionType.fromId(json['type'] as String);
    return switch (type) {
      QuestionType.info => InfoQuestion.fromJson(json),
      QuestionType.multipleChoice => MultipleChoiceQuestion.fromJson(json),
      QuestionType.reorder => ReorderQuestion.fromJson(json),
      QuestionType.match => MatchQuestion.fromJson(json),
    };
  }
}

// ---------------------------------------------------------------------------
// Teaching card
// ---------------------------------------------------------------------------

/// Explains something before the learner is asked about it.
final class InfoQuestion extends Question {
  const InfoQuestion({
    required super.id,
    required super.prompt,
    required this.body,
    this.recitation,
    super.audioAsset,
    super.imageAsset,
  });

  factory InfoQuestion.fromJson(Map<String, dynamic> json) {
    return InfoQuestion(
      id: json['id'] as String,
      prompt: localizedTextOrEmpty(json, 'prompt'),
      body: localizedTextOrEmpty(json, 'body'),
      recitation: json['recitation'] == null
          ? null
          : Recitation.fromJson(json['recitation'] as Map<String, dynamic>),
      audioAsset: json['audio'] as String?,
      imageAsset: json['image'] as String?,
    );
  }

  final LocalizedText body;
  final Recitation? recitation;

  @override
  QuestionType get type => QuestionType.info;

  @override
  bool evaluate(QuestionAnswer? answer) => true;

  /// A teaching card needs no input — Continue is live from the start.
  @override
  bool isComplete(QuestionAnswer? answer) => true;

  @override
  LocalizedText get correctAnswerLabel => const LocalizedText.empty();
}

// ---------------------------------------------------------------------------
// Multiple choice
// ---------------------------------------------------------------------------

/// One selectable option. [arabic] renders in the Naskh style when present;
/// [imageAsset] and [audioAsset] turn the option into a visual or audio card.
@immutable
class ChoiceOption {
  const ChoiceOption({
    required this.id,
    required this.label,
    this.arabic,
    this.imageAsset,
    this.audioAsset,
  });

  factory ChoiceOption.fromJson(Map<String, dynamic> json) {
    return ChoiceOption(
      id: json['id'] as String,
      label: localizedTextOrEmpty(json, 'label'),
      arabic: json['arabic'] as String?,
      imageAsset: json['image'] as String?,
      audioAsset: json['audio'] as String?,
    );
  }

  final String id;
  final LocalizedText label;
  final String? arabic;
  final String? imageAsset;
  final String? audioAsset;

  bool get hasAudio => audioAsset != null && audioAsset!.isNotEmpty;
}

final class MultipleChoiceQuestion extends Question {
  const MultipleChoiceQuestion({
    required super.id,
    required super.prompt,
    required this.options,
    required this.correctOptionId,
    this.recitation,
    super.audioAsset,
    super.imageAsset,
  });

  factory MultipleChoiceQuestion.fromJson(Map<String, dynamic> json) {
    final List<ChoiceOption> options = (json['options'] as List<dynamic>)
        .map((dynamic o) => ChoiceOption.fromJson(o as Map<String, dynamic>))
        .toList(growable: false);
    final String correctId = json['correct'] as String;

    assert(
      options.any((ChoiceOption o) => o.id == correctId),
      'Question "${json['id']}" names correct option "$correctId", '
      'which is not among its options.',
    );

    return MultipleChoiceQuestion(
      id: json['id'] as String,
      prompt: localizedTextOrEmpty(json, 'prompt'),
      options: options,
      correctOptionId: correctId,
      recitation: json['recitation'] == null
          ? null
          : Recitation.fromJson(json['recitation'] as Map<String, dynamic>),
      audioAsset: json['audio'] as String?,
      imageAsset: json['image'] as String?,
    );
  }

  final List<ChoiceOption> options;
  final String correctOptionId;

  /// Optional Arabic passage the question is about, shown above the options.
  final Recitation? recitation;

  ChoiceOption get correctOption =>
      options.firstWhere((ChoiceOption o) => o.id == correctOptionId);

  @override
  QuestionType get type => QuestionType.multipleChoice;

  @override
  bool evaluate(QuestionAnswer? answer) =>
      answer is ChoiceAnswer && answer.optionId == correctOptionId;

  @override
  LocalizedText get correctAnswerLabel {
    final ChoiceOption option = correctOption;
    if (option.label.isNotEmpty) return option.label;
    return LocalizedText.fromJson(option.arabic ?? '');
  }
}

// ---------------------------------------------------------------------------
// Reordering
// ---------------------------------------------------------------------------

/// A draggable/tappable word chip.
@immutable
class ReorderToken {
  const ReorderToken({required this.id, required this.label, this.audioAsset});

  factory ReorderToken.fromJson(Map<String, dynamic> json) {
    return ReorderToken(
      id: json['id'] as String,
      label: localizedTextOrEmpty(json, 'label'),
      audioAsset: json['audio'] as String?,
    );
  }

  final String id;
  final LocalizedText label;
  final String? audioAsset;
}

/// Put the words of a du'a — or the steps of wudu — back in order.
final class ReorderQuestion extends Question {
  const ReorderQuestion({
    required super.id,
    required super.prompt,
    required this.tokens,
    required this.correctOrder,
    this.translation = const LocalizedText.empty(),
    super.audioAsset,
    super.imageAsset,
  });

  factory ReorderQuestion.fromJson(Map<String, dynamic> json) {
    final List<ReorderToken> tokens = (json['tokens'] as List<dynamic>)
        .map((dynamic t) => ReorderToken.fromJson(t as Map<String, dynamic>))
        .toList(growable: false);
    final List<String> order = (json['correctOrder'] as List<dynamic>)
        .map((dynamic id) => id as String)
        .toList(growable: false);

    assert(
      order.every((String id) => tokens.any((ReorderToken t) => t.id == id)) &&
          order.length == tokens.length,
      'Question "${json['id']}" has a correctOrder that does not match its '
      'tokens.',
    );

    return ReorderQuestion(
      id: json['id'] as String,
      prompt: localizedTextOrEmpty(json, 'prompt'),
      tokens: tokens,
      correctOrder: order,
      translation: localizedTextOrEmpty(json, 'translation'),
      audioAsset: json['audio'] as String?,
      imageAsset: json['image'] as String?,
    );
  }

  final List<ReorderToken> tokens;

  /// Token ids in the order that counts as correct.
  final List<String> correctOrder;

  /// What the finished sentence means, shown as a hint / after answering.
  final LocalizedText translation;

  ReorderToken tokenById(String id) =>
      tokens.firstWhere((ReorderToken t) => t.id == id);

  @override
  QuestionType get type => QuestionType.reorder;

  @override
  bool evaluate(QuestionAnswer? answer) =>
      answer is OrderAnswer && listEquals(answer.tokenIds, correctOrder);

  @override
  LocalizedText get correctAnswerLabel {
    final List<String> languages = <String>{
      for (final ReorderToken token in tokens) ...token.label.values.keys,
    }.toList(growable: false);

    return LocalizedText(<String, String>{
      for (final String language in languages)
        language: correctOrder
            .map((String id) => tokenById(id).label.resolve(language))
            .join(' '),
    });
  }
}

// ---------------------------------------------------------------------------
// Matching
// ---------------------------------------------------------------------------

/// One left-hand item and the right-hand item it belongs to.
@immutable
class MatchPair {
  const MatchPair({
    required this.id,
    required this.left,
    required this.right,
    this.leftArabic,
    this.leftAudioAsset,
    this.leftImageAsset,
  });

  factory MatchPair.fromJson(Map<String, dynamic> json) {
    return MatchPair(
      id: json['id'] as String,
      left: localizedTextOrEmpty(json, 'left'),
      right: localizedTextOrEmpty(json, 'right'),
      leftArabic: json['leftArabic'] as String?,
      leftAudioAsset: json['leftAudio'] as String?,
      leftImageAsset: json['leftImage'] as String?,
    );
  }

  final String id;
  final LocalizedText left;
  final LocalizedText right;
  final String? leftArabic;
  final String? leftAudioAsset;
  final String? leftImageAsset;

  bool get hasAudio => leftAudioAsset != null && leftAudioAsset!.isNotEmpty;

  /// "left — right" for the answer reveal. Falls back to the Arabic when the
  /// left side is carried by script alone.
  String describe(String languageCode) {
    final String left = this.left.resolve(languageCode);
    final String label = left.isNotEmpty ? left : (leftArabic ?? '');
    return '$label — ${right.resolve(languageCode)}';
  }
}

/// Join each prompt to its answer — the audio/visual matching exercise.
final class MatchQuestion extends Question {
  const MatchQuestion({
    required super.id,
    required super.prompt,
    required this.pairs,
    super.audioAsset,
    super.imageAsset,
  });

  factory MatchQuestion.fromJson(Map<String, dynamic> json) {
    return MatchQuestion(
      id: json['id'] as String,
      prompt: localizedTextOrEmpty(json, 'prompt'),
      pairs: (json['pairs'] as List<dynamic>)
          .map((dynamic p) => MatchPair.fromJson(p as Map<String, dynamic>))
          .toList(growable: false),
      audioAsset: json['audio'] as String?,
      imageAsset: json['image'] as String?,
    );
  }

  final List<MatchPair> pairs;

  @override
  QuestionType get type => QuestionType.match;

  @override
  bool evaluate(QuestionAnswer? answer) {
    if (answer is! MatchAnswer) return false;
    if (answer.assignments.length != pairs.length) return false;
    // Every left item must point at its own pair.
    return answer.assignments.entries.every(
      (MapEntry<String, String> e) => e.key == e.value,
    );
  }

  @override
  bool isComplete(QuestionAnswer? answer) =>
      answer is MatchAnswer && answer.assignments.length == pairs.length;

  @override
  LocalizedText get correctAnswerLabel {
    final List<String> languages = <String>{
      for (final MatchPair pair in pairs) ...pair.left.values.keys,
      for (final MatchPair pair in pairs) ...pair.right.values.keys,
    }.toList(growable: false);

    return LocalizedText(<String, String>{
      for (final String language in languages)
        language: pairs.map((MatchPair p) => p.describe(language)).join('\n'),
    });
  }
}
