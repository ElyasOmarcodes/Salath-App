import 'package:flutter/material.dart';

/// The SalahLearn palette.
///
/// Green carries the app (it reads as calm and, for the audience, as
/// familiar), with a warm amber for streaks and a red reserved strictly for
/// hearts and wrong answers so those signals never compete with decoration.
abstract final class AppColors {
  const AppColors._();

  static const Color primary = Color(0xFF2E9E5B);
  static const Color primaryDark = Color(0xFF1F7A44);
  static const Color primaryLight = Color(0xFF62C68A);

  static const Color accent = Color(0xFF1CB0F6);

  /// Streaks, XP and anything that celebrates.
  static const Color streak = Color(0xFFFF9600);
  static const Color xp = Color(0xFFFFC800);

  /// Hearts and wrong answers.
  static const Color heart = Color(0xFFE5384A);

  static const Color correct = Color(0xFF58CC02);
  static const Color correctSurface = Color(0xFFD7FFB8);
  static const Color wrong = Color(0xFFEA2B2B);
  static const Color wrongSurface = Color(0xFFFFDFE0);

  static const Color locked = Color(0xFFB7B7B7);

  // --- Light ------------------------------------------------------------
  static const Color lightBackground = Color(0xFFFBFDFB);
  static const Color lightSurface = Color(0xFFFFFFFF);
  static const Color lightBorder = Color(0xFFE3E7E4);
  static const Color lightText = Color(0xFF152219);
  static const Color lightTextMuted = Color(0xFF6B7A70);

  // --- Dark -------------------------------------------------------------
  static const Color darkBackground = Color(0xFF101612);
  static const Color darkSurface = Color(0xFF1A231D);
  static const Color darkBorder = Color(0xFF2C3A31);
  static const Color darkText = Color(0xFFF2F6F3);
  static const Color darkTextMuted = Color(0xFF9AAAA0);
}
