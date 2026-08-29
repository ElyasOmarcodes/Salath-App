import 'package:flutter/widgets.dart';

import '../../../core/localization/supported_locales.dart';

/// A piece of *content* text that exists in several languages at once.
///
/// This is deliberately separate from `easy_localization`, which handles the
/// app's chrome. Curriculum text ships inside the lesson JSON, so a new
/// language for the UI and a new language for the content can land
/// independently.
@immutable
class LocalizedText {
  const LocalizedText(this.values);

  const LocalizedText.empty() : values = const <String, String>{};

  /// Accepts either a plain string (treated as language-neutral, which is what
  /// Arabic recitation usually is) or a `{"ps": "...", "en": "..."}` map.
  factory LocalizedText.fromJson(Object? json) {
    if (json is String) {
      return LocalizedText(<String, String>{kFallbackLanguageCode: json});
    }
    if (json is Map) {
      return LocalizedText(<String, String>{
        for (final MapEntry<Object?, Object?> entry in json.entries)
          entry.key.toString(): entry.value.toString(),
      });
    }
    return const LocalizedText.empty();
  }

  final Map<String, String> values;

  bool get isEmpty => values.isEmpty;
  bool get isNotEmpty => values.isNotEmpty;

  /// Best available string for [languageCode], degrading to the fallback
  /// language and finally to any translation at all — a learner seeing text in
  /// the wrong language is better served than a learner seeing a blank.
  String resolve(String languageCode) {
    return values[languageCode] ??
        values[kFallbackLanguageCode] ??
        (values.isEmpty ? '' : values.values.first);
  }

  /// Convenience for widgets: resolves against the active locale.
  String of(BuildContext context) =>
      resolve(Localizations.localeOf(context).languageCode);

  Map<String, dynamic> toJson() => Map<String, dynamic>.from(values);

  @override
  String toString() => 'LocalizedText(${values.keys.join(', ')})';
}

/// Reads a `LocalizedText` from a JSON map, returning an empty instance when
/// the key is absent.
LocalizedText localizedTextOrEmpty(Map<String, dynamic> json, String key) =>
    json.containsKey(key)
    ? LocalizedText.fromJson(json[key])
    : const LocalizedText.empty();
