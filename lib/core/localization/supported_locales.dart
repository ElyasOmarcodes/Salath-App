import 'package:flutter/widgets.dart';

/// The language that content falls back to when a translation is missing.
const String kFallbackLanguageCode = 'en';

/// A language the app ships with, together with the label shown in the
/// language picker. The label is deliberately written in the language itself
/// so a learner can find their own tongue without reading English.
@immutable
class AppLanguage {
  const AppLanguage({
    required this.locale,
    required this.nativeName,
    required this.englishName,
  });

  final Locale locale;
  final String nativeName;
  final String englishName;

  String get code => locale.languageCode;
}

/// Languages with a bundled translation file in `assets/translations/`.
///
/// Adding a language is a two-step job: drop `<code>.json` next to the
/// existing files and add an entry here.
const List<AppLanguage> kAppLanguages = <AppLanguage>[
  AppLanguage(locale: Locale('ps'), nativeName: 'پښتو', englishName: 'Pashto'),
  AppLanguage(
    locale: Locale('en'),
    nativeName: 'English',
    englishName: 'English',
  ),
];

/// Locales handed to `EasyLocalization` and `MaterialApp`.
List<Locale> get kSupportedLocales =>
    kAppLanguages.map((AppLanguage l) => l.locale).toList(growable: false);

/// The locale used when the device language is not one we ship.
const Locale kFallbackLocale = Locale('ps');

/// Language codes that read right-to-left.
///
/// Flutter derives direction from the locale on its own; this list exists for
/// the places where we need to know the direction *before* a
/// `Directionality` is in scope (splash, first frame, layout maths).
const Set<String> kRtlLanguageCodes = <String>{
  'ps', // Pashto
  'ar', // Arabic
  'fa', // Dari / Persian
  'ur', // Urdu
  'he',
  'sd',
  'ug',
};

bool isRtlLanguage(String languageCode) =>
    kRtlLanguageCodes.contains(languageCode);
