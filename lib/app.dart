import 'package:easy_localization/easy_localization.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import 'core/localization/cupertino_fallback_delegate.dart';
import 'core/providers/app_providers.dart';
import 'core/router/app_router.dart';
import 'core/theme/app_theme.dart';
import 'features/gamification/presentation/providers/gamification_providers.dart';

/// The root widget.
///
/// `EasyLocalization` sits *above* this (see `main.dart`) so `context.locale`
/// and the delegates are already in scope by the time `MaterialApp` is built.
class SalahLearnApp extends ConsumerStatefulWidget {
  const SalahLearnApp({super.key});

  @override
  ConsumerState<SalahLearnApp> createState() => _SalahLearnAppState();
}

class _SalahLearnAppState extends ConsumerState<SalahLearnApp>
    with WidgetsBindingObserver {
  late final GoRouter _router = createRouter();

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    _router.dispose();
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    // Hearts regenerate on a wall clock, so they need catching up whenever the
    // app comes back from the background.
    if (state == AppLifecycleState.resumed) {
      ref.read(userProgressProvider.notifier).refreshHearts();
    }
  }

  @override
  Widget build(BuildContext context) {
    return MaterialApp.router(
      title: 'SalahLearn',
      debugShowCheckedModeBanner: false,
      theme: AppTheme.light,
      darkTheme: AppTheme.dark,
      themeMode: ref.watch(themeModeProvider),
      routerConfig: _router,

      // Direction (RTL for Pashto, Dari, Urdu and Arabic) follows from these
      // delegates — Flutter derives it from the active locale, so no screen
      // needs a Directionality of its own.
      //
      // The fallback goes last so it only catches locales the real Cupertino
      // translations do not cover; Pashto is one of them.
      localizationsDelegates: <LocalizationsDelegate<dynamic>>[
        ...context.localizationDelegates,
        const CupertinoFallbackLocalizationsDelegate(),
      ],
      supportedLocales: context.supportedLocales,
      locale: context.locale,
    );
  }
}
