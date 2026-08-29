import 'package:flutter/cupertino.dart';
import 'package:flutter_localizations/flutter_localizations.dart';

import 'supported_locales.dart';

/// Serves Cupertino strings for locales Flutter has no Cupertino translation
/// for.
///
/// Flutter ships Material translations for Pashto but not Cupertino ones, so
/// the stock delegate refuses `ps` and the framework throws
/// "A CupertinoLocalizations delegate that supports the ps locale was not
/// found" as soon as anything Cupertino-flavoured appears — a text field's
/// selection handles are enough. This delegate accepts every locale and falls
/// back to the closest language that does have translations.
///
/// Register it *after* `GlobalCupertinoLocalizations.delegate`: Flutter takes
/// the first delegate that claims support, so the real translations still win
/// wherever they exist.
class CupertinoFallbackLocalizationsDelegate
    extends LocalizationsDelegate<CupertinoLocalizations> {
  const CupertinoFallbackLocalizationsDelegate();

  @override
  bool isSupported(Locale locale) => true;

  @override
  Future<CupertinoLocalizations> load(Locale locale) {
    if (GlobalCupertinoLocalizations.delegate.isSupported(locale)) {
      return GlobalCupertinoLocalizations.delegate.load(locale);
    }
    // Arabic for right-to-left languages so directional strings still read the
    // right way round for Pashto, Dari and Urdu; English otherwise.
    final Locale fallback = isRtlLanguage(locale.languageCode)
        ? const Locale('ar')
        : const Locale('en');
    return GlobalCupertinoLocalizations.delegate.load(fallback);
  }

  @override
  bool shouldReload(CupertinoFallbackLocalizationsDelegate old) => false;
}
