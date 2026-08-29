import 'package:easy_localization/easy_localization.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'app.dart';
import 'core/database/local_storage.dart';
import 'core/localization/supported_locales.dart';
import 'core/providers/app_providers.dart';
import 'features/curriculum/data/curriculum_repository.dart';
import 'features/curriculum/domain/curriculum.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await EasyLocalization.ensureInitialized();

  // Everything the provider graph needs is resolved here, before the first
  // frame, and injected as overrides. That keeps every downstream provider
  // synchronous — no screen has to render a spinner for data that was already
  // on disk or in the asset bundle.
  final LocalStorage storage = await LocalStorage.open();
  final Curriculum curriculum = await const CurriculumRepository().load();

  runApp(
    EasyLocalization(
      supportedLocales: kSupportedLocales,
      path: 'assets/translations',
      fallbackLocale: kFallbackLocale,
      useOnlyLangCode: true,
      child: ProviderScope(
        overrides: [
          localStorageProvider.overrideWithValue(storage),
          curriculumProvider.overrideWithValue(curriculum),
        ],
        child: const SalahLearnApp(),
      ),
    ),
  );
}
