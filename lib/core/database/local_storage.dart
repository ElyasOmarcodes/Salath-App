import 'dart:convert';

import 'package:hive_ce_flutter/hive_flutter.dart';

import 'hive_boxes.dart';

/// The app's key/value persistence layer, backed by Hive.
///
/// Everything is stored as a `String` so the box is homogeneously typed and
/// values survive schema changes without adapters. Callers work with maps and
/// primitives; encoding is this class's business.
class LocalStorage {
  LocalStorage._(this._box);

  final Box<String> _box;

  /// Opens Hive and the app box. Call once, before `runApp`.
  static Future<LocalStorage> open() async {
    await Hive.initFlutter();
    final Box<String> box = await Hive.openBox<String>(HiveBoxes.app);
    return LocalStorage._(box);
  }

  /// Opens the box rooted at [path] rather than the platform's documents
  /// directory. Used by tests, which have no `path_provider`.
  static Future<LocalStorage> openAt(String path, {String? boxName}) async {
    Hive.init(path);
    final Box<String> box = await Hive.openBox<String>(
      boxName ?? HiveBoxes.app,
    );
    return LocalStorage._(box);
  }

  Map<String, dynamic>? readJson(String key) {
    final String? raw = _box.get(key);
    if (raw == null || raw.isEmpty) return null;
    try {
      final Object? decoded = jsonDecode(raw);
      return decoded is Map<String, dynamic> ? decoded : null;
    } on FormatException {
      // A corrupt value is not worth crashing over — treat it as absent.
      return null;
    }
  }

  Future<void> writeJson(String key, Map<String, dynamic> value) =>
      _box.put(key, jsonEncode(value));

  String? readString(String key) => _box.get(key);

  Future<void> writeString(String key, String value) => _box.put(key, value);

  bool? readBool(String key) => switch (_box.get(key)) {
    'true' => true,
    'false' => false,
    _ => null,
  };

  Future<void> writeBool(String key, {required bool value}) =>
      _box.put(key, value ? 'true' : 'false');

  Future<void> delete(String key) => _box.delete(key);

  Future<void> clear() => _box.clear();

  Future<void> close() => _box.close();
}
