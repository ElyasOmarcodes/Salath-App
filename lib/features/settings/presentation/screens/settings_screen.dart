import 'package:easy_localization/easy_localization.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/localization/supported_locales.dart';
import '../../../../core/providers/app_providers.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../gamification/presentation/providers/gamification_providers.dart';
import '../../../gamification/presentation/widgets/stat_chips.dart';

/// Language, appearance, sound — and the escape hatch to start over.
class SettingsScreen extends ConsumerWidget {
  const SettingsScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final ThemeMode themeMode = ref.watch(themeModeProvider);
    final bool soundEnabled = ref.watch(soundEnabledProvider);
    final Locale current = context.locale;

    return Scaffold(
      appBar: AppBar(title: Text('settings.title'.tr())),
      body: ListView(
        children: <Widget>[
          const Padding(
            padding: EdgeInsets.fromLTRB(20, 12, 20, 20),
            child: LevelProgressBar(),
          ),
          const Divider(),

          _SectionTitle('settings.language'.tr()),
          // easy_localization owns the locale, so it is the source of truth
          // here rather than a provider of our own.
          RadioGroup<Locale>(
            groupValue: current,
            onChanged: (Locale? locale) {
              if (locale != null) context.setLocale(locale);
            },
            child: Column(
              children: <Widget>[
                for (final AppLanguage language in kAppLanguages)
                  RadioListTile<Locale>(
                    value: language.locale,
                    title: Text(language.nativeName),
                    subtitle: language.nativeName == language.englishName
                        ? null
                        : Text(language.englishName),
                  ),
              ],
            ),
          ),
          const Divider(),

          _SectionTitle('settings.theme'.tr()),
          RadioGroup<ThemeMode>(
            groupValue: themeMode,
            onChanged: (ThemeMode? value) {
              if (value != null) {
                ref.read(themeModeProvider.notifier).set(value);
              }
            },
            child: Column(
              children: <Widget>[
                for (final (ThemeMode mode, String labelKey)
                    in const <(ThemeMode, String)>[
                      (ThemeMode.system, 'settings.themeSystem'),
                      (ThemeMode.light, 'settings.themeLight'),
                      (ThemeMode.dark, 'settings.themeDark'),
                    ])
                  RadioListTile<ThemeMode>(
                    value: mode,
                    title: Text(labelKey.tr()),
                  ),
              ],
            ),
          ),
          const Divider(),

          SwitchListTile(
            value: soundEnabled,
            onChanged: (bool value) =>
                ref.read(soundEnabledProvider.notifier).set(enabled: value),
            title: Text('settings.sound'.tr()),
            secondary: Icon(
              soundEnabled ? Icons.volume_up_rounded : Icons.volume_off_rounded,
            ),
          ),
          const Divider(),

          ListTile(
            leading: const Icon(
              Icons.restart_alt_rounded,
              color: AppColors.wrong,
            ),
            title: Text(
              'settings.resetProgress'.tr(),
              style: const TextStyle(color: AppColors.wrong),
            ),
            onTap: () => _confirmReset(context, ref),
          ),
          const SizedBox(height: 24),
        ],
      ),
    );
  }

  Future<void> _confirmReset(BuildContext context, WidgetRef ref) async {
    final bool? confirmed = await showDialog<bool>(
      context: context,
      builder: (BuildContext context) => AlertDialog(
        title: Text('settings.resetProgress'.tr()),
        content: Text('settings.resetConfirm'.tr()),
        actions: <Widget>[
          TextButton(
            onPressed: () => Navigator.of(context).pop(false),
            child: Text('common.cancel'.tr()),
          ),
          TextButton(
            onPressed: () => Navigator.of(context).pop(true),
            style: TextButton.styleFrom(foregroundColor: AppColors.wrong),
            child: Text('settings.resetProgress'.tr()),
          ),
        ],
      ),
    );

    if (confirmed ?? false) {
      await ref.read(userProgressProvider.notifier).reset();
    }
  }
}

class _SectionTitle extends StatelessWidget {
  const _SectionTitle(this.title);

  final String title;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.fromLTRB(20, 18, 20, 6),
      child: Text(
        title,
        style: Theme.of(context).textTheme.titleMedium
            ?.copyWith(color: Theme.of(context).colorScheme.primary),
      ),
    );
  }
}
