import 'package:flutter/material.dart';

class AppTheme {
  static const Color primary = Color(0xFFFF6B00);
  static const Color background = Color(0xFF0E0E12);
  static const Color surface = Color(0xFF16161C);

  static ThemeData dark() => ThemeData.dark(useMaterial3: true).copyWith(
        scaffoldBackgroundColor: background,
        colorScheme: const ColorScheme.dark(
          primary: primary,
          surface: surface,
        ),
      );
}
