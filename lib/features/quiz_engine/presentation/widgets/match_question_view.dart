import 'dart:math';

import 'package:flutter/material.dart';

import '../../../../core/theme/app_typography.dart';
import '../../../curriculum/domain/question.dart';
import '../../../curriculum/domain/question_answer.dart';
import '../../domain/quiz_state.dart';
import 'answer_option_tile.dart';
import 'question_prompt.dart';
import 'speaker_button.dart';

/// Audio / visual matching: join each left-hand prompt to its right-hand
/// answer.
///
/// The interaction is two taps — pick a left item, then pick its partner. The
/// right column is shuffled deterministically from the question id, so the
/// layout is stable across rebuilds but not simply parallel to the left.
class MatchQuestionView extends StatefulWidget {
  const MatchQuestionView({
    required this.question,
    required this.answer,
    required this.phase,
    required this.onAnswerChanged,
    required this.onPlayAudio,
    super.key,
  });

  final MatchQuestion question;
  final QuestionAnswer? answer;
  final AnswerPhase phase;
  final ValueChanged<QuestionAnswer?> onAnswerChanged;
  final ValueChanged<String> onPlayAudio;

  @override
  State<MatchQuestionView> createState() => _MatchQuestionViewState();
}

class _MatchQuestionViewState extends State<MatchQuestionView> {
  String? _pendingLeftId;
  late List<MatchPair> _rightColumn;

  @override
  void initState() {
    super.initState();
    _rightColumn = _shuffledRight();
  }

  @override
  void didUpdateWidget(MatchQuestionView oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.question.id != widget.question.id) {
      _pendingLeftId = null;
      _rightColumn = _shuffledRight();
    }
  }

  /// Shuffled by the question id rather than by `Random()` so a rebuild — a
  /// theme change, a keyboard opening — never reshuffles under the learner.
  List<MatchPair> _shuffledRight() {
    final List<MatchPair> pairs = List<MatchPair>.of(widget.question.pairs);
    final int seed = widget.question.id.codeUnits.fold<int>(
      7,
      (int acc, int unit) => (acc * 31 + unit) & 0x7fffffff,
    );
    pairs.shuffle(Random(seed));
    return List<MatchPair>.unmodifiable(pairs);
  }

  MatchAnswer get _answer => widget.answer is MatchAnswer
      ? widget.answer! as MatchAnswer
      : const MatchAnswer.empty();

  bool get _locked => widget.phase != AnswerPhase.answering;

  void _tapLeft(String leftId) {
    if (_locked) return;
    setState(() {
      if (_answer.assignments.containsKey(leftId)) {
        // Tapping an already-joined item breaks the link.
        widget.onAnswerChanged(_orNull(_answer.without(leftId)));
        _pendingLeftId = null;
        return;
      }
      _pendingLeftId = _pendingLeftId == leftId ? null : leftId;
    });

    final MatchPair pair = widget.question.pairs.firstWhere(
      (MatchPair p) => p.id == leftId,
    );
    if (pair.hasAudio) widget.onPlayAudio(pair.leftAudioAsset!);
  }

  void _tapRight(String rightId) {
    if (_locked) return;
    final String? leftId = _pendingLeftId;
    if (leftId == null) return;

    widget.onAnswerChanged(_orNull(_answer.withAssignment(leftId, rightId)));
    setState(() => _pendingLeftId = null);
  }

  /// An empty mapping is "nothing answered yet"; partial mappings are kept so
  /// the joins the learner has already made stay on screen. Whether a partial
  /// mapping is *checkable* is `MatchQuestion.isComplete`'s call, not ours.
  QuestionAnswer? _orNull(MatchAnswer answer) =>
      answer.assignments.isEmpty ? null : answer;

  @override
  Widget build(BuildContext context) {
    final Map<String, String> assignments = _answer.assignments;
    final Map<String, String> rightToLeft = <String, String>{
      for (final MapEntry<String, String> e in assignments.entries)
        e.value: e.key,
    };

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: <Widget>[
        QuestionPrompt(
          prompt: widget.question.prompt,
          audioAsset: widget.question.audioAsset,
          onPlayAudio: widget.onPlayAudio,
        ),
        const SizedBox(height: 24),
        Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: <Widget>[
            Expanded(
              child: Column(
                children: <Widget>[
                  for (final MatchPair pair in widget.question.pairs)
                    Padding(
                      padding: const EdgeInsets.only(bottom: 12),
                      child: AnswerOptionTile(
                        state: _leftState(pair, assignments),
                        onTap: () => _tapLeft(pair.id),
                        leading: pair.hasAudio
                            ? SpeakerButton(
                                size: 34,
                                onPressed: () =>
                                    widget.onPlayAudio(pair.leftAudioAsset!),
                              )
                            : null,
                        child: _PairLabel(
                          text: pair.left.of(context),
                          arabic: pair.leftArabic,
                          imageAsset: pair.leftImageAsset,
                        ),
                      ),
                    ),
                ],
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                children: <Widget>[
                  for (final MatchPair pair in _rightColumn)
                    Padding(
                      padding: const EdgeInsets.only(bottom: 12),
                      child: AnswerOptionTile(
                        state: _rightState(pair, rightToLeft),
                        onTap: () => _tapRight(pair.id),
                        child: _PairLabel(text: pair.right.of(context)),
                      ),
                    ),
                ],
              ),
            ),
          ],
        ),
      ],
    );
  }

  OptionState _leftState(MatchPair pair, Map<String, String> assignments) {
    if (_locked) {
      final String? joinedTo = assignments[pair.id];
      if (joinedTo == null) return OptionState.disabled;
      return joinedTo == pair.id ? OptionState.correct : OptionState.wrong;
    }
    if (_pendingLeftId == pair.id) return OptionState.selected;
    return assignments.containsKey(pair.id)
        ? OptionState.correct
        : OptionState.idle;
  }

  OptionState _rightState(MatchPair pair, Map<String, String> rightToLeft) {
    final String? joinedFrom = rightToLeft[pair.id];
    if (_locked) {
      if (joinedFrom == null) return OptionState.disabled;
      return joinedFrom == pair.id ? OptionState.correct : OptionState.wrong;
    }
    if (joinedFrom != null) return OptionState.correct;
    // Nothing selected on the left yet — the right column is not actionable.
    return _pendingLeftId == null ? OptionState.disabled : OptionState.idle;
  }
}

class _PairLabel extends StatelessWidget {
  const _PairLabel({required this.text, this.arabic, this.imageAsset});

  final String text;
  final String? arabic;
  final String? imageAsset;

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: <Widget>[
        if (imageAsset != null) ...<Widget>[
          ClipRRect(
            borderRadius: BorderRadius.circular(8),
            child: Image.asset(
              imageAsset!,
              height: 64,
              fit: BoxFit.contain,
              errorBuilder: (_, _, _) => const SizedBox.shrink(),
            ),
          ),
          const SizedBox(height: 8),
        ],
        if (arabic != null && arabic!.isNotEmpty)
          Directionality(
            textDirection: TextDirection.rtl,
            child: Text(
              arabic!,
              style: AppTypography.arabic(context, fontSize: 19),
            ),
          ),
        if (text.isNotEmpty)
          Text(text, style: Theme.of(context).textTheme.titleMedium),
      ],
    );
  }
}
