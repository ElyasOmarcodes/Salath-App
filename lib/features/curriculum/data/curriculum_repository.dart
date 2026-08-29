import 'dart:convert';

import 'package:flutter/services.dart' show AssetBundle, rootBundle;

import '../../../core/utils/app_constants.dart';
import '../domain/curriculum.dart';
import '../domain/unit.dart';

/// Loads the syllabus from the bundled JSON assets.
///
/// The content is deliberately data rather than Dart: curriculum authors and
/// translators can add a unit without touching the app, and the same files can
/// later be served from a backend by swapping this one class.
class CurriculumRepository {
  const CurriculumRepository({this.bundle});

  /// Overridable so tests can serve curriculum JSON without a real bundle.
  final AssetBundle? bundle;

  AssetBundle get _assets => bundle ?? rootBundle;

  /// Reads `assets/curriculum/index.json` and every unit it names.
  Future<Curriculum> load() async {
    final String indexRaw = await _assets.loadString(
      AppConstants.curriculumIndexAsset,
    );
    final Map<String, dynamic> index =
        jsonDecode(indexRaw) as Map<String, dynamic>;

    final List<String> unitFiles = (index['units'] as List<dynamic>)
        .map((dynamic f) => f as String)
        .toList(growable: false);

    final List<Unit> units = <Unit>[];
    for (final String file in unitFiles) {
      units.add(await _loadUnit(file));
    }

    return Curriculum(units);
  }

  Future<Unit> _loadUnit(String fileName) async {
    final String path = '${AppConstants.curriculumAssetFolder}/$fileName';
    final String raw = await _assets.loadString(path);
    try {
      return Unit.fromJson(jsonDecode(raw) as Map<String, dynamic>);
    } on Object catch (error) {
      // Point the author at the file that is actually broken.
      throw FormatException('Could not parse curriculum unit "$path": $error');
    }
  }
}
