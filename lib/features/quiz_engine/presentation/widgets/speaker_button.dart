import 'package:easy_localization/easy_localization.dart';
import 'package:flutter/material.dart';

import '../../../../core/theme/app_colors.dart';

/// Round "play this audio" button used wherever a clip is attached.
class SpeakerButton extends StatelessWidget {
  const SpeakerButton({
    required this.onPressed,
    this.size = 44,
    this.color = AppColors.accent,
    super.key,
  });

  final VoidCallback onPressed;
  final double size;
  final Color color;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      button: true,
      label: 'quiz.tapToListen'.tr(),
      child: SizedBox(
        width: size,
        height: size,
        child: Material(
          color: color,
          shape: const CircleBorder(),
          clipBehavior: Clip.antiAlias,
          child: InkWell(
            onTap: onPressed,
            child: Icon(
              Icons.volume_up_rounded,
              color: Colors.white,
              size: size * 0.55,
            ),
          ),
        ),
      ),
    );
  }
}
