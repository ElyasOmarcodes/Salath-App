import 'package:flutter/foundation.dart';

/// What a learner has entered for the question currently on screen.
///
/// Each question type produces its own answer shape; `Question.evaluate`
/// decides whether it is right. Keeping the two apart means the quiz widgets
/// never need to know how correctness is judged.
@immutable
sealed class QuestionAnswer {
  const QuestionAnswer();
}

/// One option picked out of several (multiple choice, audio choice).
final class ChoiceAnswer extends QuestionAnswer {
  const ChoiceAnswer(this.optionId);

  final String optionId;

  @override
  bool operator ==(Object other) =>
      other is ChoiceAnswer && other.optionId == optionId;

  @override
  int get hashCode => optionId.hashCode;
}

/// Tokens arranged into a sequence (du'a / sentence ordering).
final class OrderAnswer extends QuestionAnswer {
  const OrderAnswer(this.tokenIds);

  final List<String> tokenIds;

  bool get isEmpty => tokenIds.isEmpty;

  @override
  bool operator ==(Object other) =>
      other is OrderAnswer && listEquals(other.tokenIds, tokenIds);

  @override
  int get hashCode => Object.hashAll(tokenIds);
}

/// Left-hand prompts mapped onto right-hand answers (matching).
///
/// Keys and values are both *pair ids*; a mapping is correct when every key
/// points at itself.
final class MatchAnswer extends QuestionAnswer {
  const MatchAnswer(this.assignments);

  const MatchAnswer.empty() : assignments = const <String, String>{};

  final Map<String, String> assignments;

  MatchAnswer withAssignment(String leftId, String rightId) {
    return MatchAnswer(<String, String>{
      // A right-hand item can only be used once, so drop any earlier claim.
      for (final MapEntry<String, String> e in assignments.entries)
        if (e.key != leftId && e.value != rightId) e.key: e.value,
      leftId: rightId,
    });
  }

  MatchAnswer without(String leftId) {
    return MatchAnswer(<String, String>{
      for (final MapEntry<String, String> e in assignments.entries)
        if (e.key != leftId) e.key: e.value,
    });
  }

  @override
  bool operator ==(Object other) =>
      other is MatchAnswer && mapEquals(other.assignments, assignments);

  @override
  int get hashCode => Object.hashAllUnordered(
    assignments.entries.map(
      (MapEntry<String, String> e) => '${e.key}:${e.value}',
    ),
  );
}

/// A teaching card that was read; there is nothing to get wrong.
final class AcknowledgeAnswer extends QuestionAnswer {
  const AcknowledgeAnswer();

  @override
  bool operator ==(Object other) => other is AcknowledgeAnswer;

  @override
  int get hashCode => 0;
}
