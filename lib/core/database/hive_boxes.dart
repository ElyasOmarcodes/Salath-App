/// Names of the Hive boxes the app opens.
abstract final class HiveBoxes {
  const HiveBoxes._();

  /// Single box holding progress and settings as JSON strings.
  ///
  /// Values are stored encoded rather than as typed objects on purpose: it
  /// keeps the project free of `build_runner` code generation, and migrating
  /// a JSON shape is far easier than migrating a Hive type adapter.
  static const String app = 'salah_learn_app';
}
