import 'dart:ui';

import 'package:flutter/material.dart';
import 'package:google_fonts/google_fonts.dart';

final nightMarketDarkTheme = ThemeData(
  useMaterial3: true,
  brightness: Brightness.dark,
  scaffoldBackgroundColor: const Color(0xFF0F0F13), // Void Black
  colorScheme: ColorScheme.fromSeed(
    seedColor: const Color(0xFFFF2A6D), // Neon Pink
    brightness: Brightness.dark,
    surface: const Color(0xFF1A1A24),
  ),
  textTheme: TextTheme(
    displayLarge: GoogleFonts.chakraPetch(
      fontWeight: FontWeight.bold,
      fontSize: 32,
      letterSpacing: 1.5,
      color: Colors.white,
    ),
    bodyMedium: GoogleFonts.jetBrainsMono(
      fontSize: 14,
      color: const Color(0xFFF0F6F0),
    ),
  ),
  extensions: [
    const NightMarketTheme(
      neonPink: Color(0xFFFF2A6D),
      neonCyan: Color(0xFF05D9E8),
    ),
  ],
);

@immutable
class NightMarketTheme extends ThemeExtension<NightMarketTheme> {
  final Color neonPink;
  final Color neonCyan;
  final double scanlineOpacity;
  final double glowSpread;

  const NightMarketTheme({
    required this.neonPink,
    required this.neonCyan,
    this.scanlineOpacity = 0.1,
    this.glowSpread = 10.0,
  });

  @override
  NightMarketTheme copyWith({
    Color? pink,
    Color? cyan,
    double? scan,
    double? glow,
  }) {
    return NightMarketTheme(
      neonPink: pink ?? neonPink,
      neonCyan: cyan ?? neonCyan,
      scanlineOpacity: scan ?? scanlineOpacity,
      glowSpread: glow ?? glowSpread,
    );
  }

  @override
  NightMarketTheme lerp(ThemeExtension<NightMarketTheme>? other, double t) {
    if (other is! NightMarketTheme) return this;
    return NightMarketTheme(
      neonPink: Color.lerp(neonPink, other.neonPink, t)!,
      neonCyan: Color.lerp(neonCyan, other.neonCyan, t)!,
      scanlineOpacity: lerpDouble(scanlineOpacity, other.scanlineOpacity, t)!,
      glowSpread: lerpDouble(glowSpread, other.glowSpread, t)!,
    );
  }
}
