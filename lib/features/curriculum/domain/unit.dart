import 'dart:ui' show Color;

import 'package:flutter/foundation.dart';

import 'lesson.dart';
import 'localized_text.dart';

/// A themed group of lessons — "Wudu", "The prayer positions", "Rulings" —
/// rendered as one coloured section of the learning path.
@immutable
class Unit {
  const Unit({
    required this.id,
    required this.order,
    required this.title,
    required this.lessons,
    this.description = const LocalizedText.empty(),
    this.color,
    this.iconAsset,
  });

  factory Unit.fromJson(Map<String, dynamic> json) {
    final List<dynamic> rawLessons = json['lessons'] as List<dynamic>;
    final List<Lesson> lessons = <Lesson>[
      for (int i = 0; i < rawLessons.length; i++)
        Lesson.fromJson(rawLessons[i] as Map<String, dynamic>, index: i),
    ]..sort((Lesson a, Lesson b) => a.order.compareTo(b.order));

    return Unit(
      id: json['id'] as String,
      order: json['order'] as int? ?? 0,
      title: localizedTextOrEmpty(json, 'title'),
      description: localizedTextOrEmpty(json, 'description'),
      color: _parseColor(json['color'] as String?),
      iconAsset: json['icon'] as String?,
      lessons: lessons,
    );
  }

  final String id;
  final int order;
  final LocalizedText title;
  final LocalizedText description;

  /// Accent colour for this unit's section of the path.
  final Color? color;

  final String? iconAsset;
  final List<Lesson> lessons;

  int get lessonCount => lessons.length;

  /// Parses `"#RRGGBB"` or `"#AARRGGBB"`; returns null for anything else so a
  /// typo in the content falls back to the theme rather than crashing.
  static Color? _parseColor(String? hex) {
    if (hex == null) return null;
    final String cleaned = hex.replaceFirst('#', '').trim();
    final String withAlpha = switch (cleaned.length) {
      6 => 'FF$cleaned',
      8 => cleaned,
      _ => '',
    };
    final int? value = int.tryParse(withAlpha, radix: 16);
    return value == null ? null : Color(value);
  }
}
