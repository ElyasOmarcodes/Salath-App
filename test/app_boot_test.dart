import 'dart:io';

import 'package:easy_localization/easy_localization.dart' hide TextDirection;
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'package:salah_learn/app.dart';
import 'package:salah_learn/core/database/local_storage.dart';
import 'package:salah_learn/core/localization/supported_locales.dart';
import 'package:salah_learn/core/providers/app_providers.dart';
import 'package:salah_learn/core/utils/sound_player.dart';
import 'package:salah_learn/features/curriculum/data/curriculum_repository.dart';
import 'package:salah_learn/features/curriculum/domain/curriculum.dart';
import 'package:salah_learn/features/home/presentation/screens/home_screen.dart';
import 'package:salah_learn/features/quiz_engine/presentation/screens/lesson_screen.dart';

/// Boots the real app — real curriculum, real router, real localization — and
/// walks into the first lesson. This is the check that the whole wiring holds
/// together, which is exactly what a scaffold has to prove.
void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  late Curriculum curriculum;
  late Directory tempDir;
  late LocalStorage storage;
  int boxCounter = 0;

  setUpAll(() async {
    // easy_localization persists the chosen locale in shared_preferences,
    // which has no platform implementation under `flutter test`.
    SharedPreferences.setMockInitialValues(<String, Object>{});
    await EasyLocalization.ensureInitialized();
    curriculum = await const CurriculumRepository().load();
  });

  setUp(() async {
    tempDir = await Directory.systemTemp.createTemp('salah_learn_boot');
    // Opened here rather than in the test body: a `testWidgets` body runs in a
    // fake-async zone where real file I/O never completes.
    storage = await LocalStorage.openAt(
      tempDir.path,
      boxName: 'boot_box_${boxCounter++}',
    );
  });

  tearDown(() async {
    await tempDir.delete(recursive: true);
  });

  Future<void> pumpApp(WidgetTester tester, {Locale? locale}) async {
    // `runAsync` gives the first pump the real event loop: easy_localization
    // reads its JSON from the asset bundle and Hive touches the file system,
    // and neither completes inside the fake-async zone `testWidgets` uses.
    await tester.runAsync(() async {
      await tester.pumpWidget(
        EasyLocalization(
          supportedLocales: kSupportedLocales,
          path: 'assets/translations',
          fallbackLocale: kFallbackLocale,
          startLocale: locale,
          useOnlyLangCode: true,
          child: ProviderScope(
            overrides: [
              localStorageProvider.overrideWithValue(storage),
              curriculumProvider.overrideWithValue(curriculum),
              soundPlayerProvider.overrideWithValue(const SilentSoundPlayer()),
            ],
            child: const SalahLearnApp(),
          ),
        ),
      );
      // Let the asynchronous translation load land.
      await Future<void>.delayed(const Duration(milliseconds: 50));
      await tester.pump();
    });
    await tester.pumpAndSettle(
      const Duration(milliseconds: 100),
      EnginePhase.sendSemanticsUpdate,
      const Duration(seconds: 5),
    );
  }

  testWidgets('the app boots to the learning path', (
    WidgetTester tester,
  ) async {
    await pumpApp(tester);

    expect(find.byType(HomeScreen), findsOneWidget);
    expect(tester.takeException(), isNull);
  });

  testWidgets('Pashto renders right-to-left', (WidgetTester tester) async {
    await pumpApp(tester, locale: const Locale('ps'));

    final BuildContext context = tester.element(find.byType(HomeScreen));
    expect(Directionality.of(context), TextDirection.rtl);
    // The greeting comes from ps.json, so this also proves the bundle loaded.
    expect(find.text('السلام علیکم!'), findsOneWidget);
  });

  testWidgets('English renders left-to-right', (WidgetTester tester) async {
    await pumpApp(tester, locale: const Locale('en'));

    final BuildContext context = tester.element(find.byType(HomeScreen));
    expect(Directionality.of(context), TextDirection.ltr);
    expect(find.text('As-salamu alaykum!'), findsOneWidget);
  });

  testWidgets('tapping the first node opens the lesson', (
    WidgetTester tester,
  ) async {
    await pumpApp(tester, locale: const Locale('en'));

    // The first node is the only unlocked one on a fresh install.
    await tester.tap(find.byIcon(Icons.star_rounded).first);
    await tester.pumpAndSettle(
      const Duration(milliseconds: 100),
      EnginePhase.sendSemanticsUpdate,
      const Duration(seconds: 5),
    );

    expect(find.byType(LessonScreen), findsOneWidget);
    expect(tester.takeException(), isNull);
  });

  testWidgets('later lessons are locked on a fresh install', (
    WidgetTester tester,
  ) async {
    await pumpApp(tester, locale: const Locale('en'));

    // Exactly one lesson is playable; the rest carry a padlock.
    expect(find.byIcon(Icons.star_rounded), findsOneWidget);
    expect(find.byIcon(Icons.lock_rounded), findsWidgets);
  });
}
