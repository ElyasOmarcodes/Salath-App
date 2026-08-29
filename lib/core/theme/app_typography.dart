import 'package:flutter/material.dart';

/// Type scale.
///
/// Two families are in play: the UI family (system default, which already
/// carries good Pashto/Urdu coverage on Android and Windows) and a Naskh
/// family for Qur'anic and du'a text, where shaping actually matters.
abstract final class AppTypography {
  const AppTypography._();

  /// Set once a Naskh font is bundled — see the `fonts:` block in
  /// `pubspec.yaml`. Left null so the app falls back to the platform font
  /// rather than silently rendering nothing.
  static const String? arabicFontFamily = null;

  /// Style for Arabic recitation text (du'as, adhkar, Qur'an).
  ///
  /// Deliberately large with generous line height — diacritics need the room.
  static TextStyle arabic(BuildContext context, {double fontSize = 26}) {
    return TextStyle(
      fontFamily: arabicFontFamily,
      fontSize: fontSize,
      height: 1.9,
      fontWeight: FontWeight.w600,
      color: Theme.of(context).colorScheme.onSurface,
    );
  }

  /// Latin transliteration shown under Arabic text.
  static TextStyle transliteration(BuildContext context) {
    return TextStyle(
      fontSize: 14,
      height: 1.5,
      fontStyle: FontStyle.italic,
      color: Theme.of(context).colorScheme.onSurfaceVariant,
    );
  }

  static const TextTheme textTheme = TextTheme(
    displaySmall: TextStyle(
      fontSize: 34,
      fontWeight: FontWeight.w800,
      height: 1.3,
    ),
    headlineMedium: TextStyle(
      fontSize: 26,
      fontWeight: FontWeight.w800,
      height: 1.3,
    ),
    headlineSmall: TextStyle(
      fontSize: 22,
      fontWeight: FontWeight.w700,
      height: 1.35,
    ),
    titleLarge: TextStyle(
      fontSize: 19,
      fontWeight: FontWeight.w700,
      height: 1.4,
    ),
    titleMedium: TextStyle(
      fontSize: 16,
      fontWeight: FontWeight.w700,
      height: 1.45,
    ),
    bodyLarge: TextStyle(fontSize: 16, height: 1.6),
    bodyMedium: TextStyle(fontSize: 14, height: 1.6),
    labelLarge: TextStyle(
      fontSize: 15,
      fontWeight: FontWeight.w700,
      letterSpacing: 0.4,
    ),
  );
}
