import 'package:easy_localization/easy_localization.dart';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../features/home/presentation/screens/home_screen.dart';
import '../../features/quiz_engine/presentation/screens/lesson_screen.dart';
import '../../features/settings/presentation/screens/settings_screen.dart';
import 'app_routes.dart';

/// The app's route table.
///
/// Lessons and settings are nested under the home route so the back stack is
/// always rooted at the learning path — there is no state in which a learner
/// can back out of the app from the middle of a lesson.
GoRouter createRouter() {
  return GoRouter(
    initialLocation: AppRoutes.home,
    routes: <RouteBase>[
      GoRoute(
        path: AppRoutes.home,
        name: AppRoutes.homeName,
        builder: (BuildContext context, GoRouterState state) =>
            const HomeScreen(),
        routes: <RouteBase>[
          GoRoute(
            path: AppRoutes.lesson,
            name: AppRoutes.lessonName,
            builder: (BuildContext context, GoRouterState state) {
              final String? lessonId = state.pathParameters['lessonId'];
              if (lessonId == null || lessonId.isEmpty) {
                return const _RouteError(message: 'Missing lesson id');
              }
              return LessonScreen(lessonId: lessonId);
            },
          ),
          GoRoute(
            path: AppRoutes.settings,
            name: AppRoutes.settingsName,
            builder: (BuildContext context, GoRouterState state) =>
                const SettingsScreen(),
          ),
        ],
      ),
    ],
    errorBuilder: (BuildContext context, GoRouterState state) =>
        _RouteError(message: state.error?.toString() ?? state.uri.toString()),
  );
}

class _RouteError extends StatelessWidget {
  const _RouteError({required this.message});

  final String message;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(),
      body: Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              const Icon(Icons.error_outline_rounded, size: 48),
              const SizedBox(height: 12),
              Text(
                'common.errorTitle'.tr(),
                style: Theme.of(context).textTheme.titleLarge,
              ),
              const SizedBox(height: 8),
              Text(message, textAlign: TextAlign.center),
              const SizedBox(height: 20),
              FilledButton(
                onPressed: () => context.goNamed(AppRoutes.homeName),
                child: Text('common.back'.tr()),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
