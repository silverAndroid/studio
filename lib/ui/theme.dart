import 'dart:ui';

import 'package:flutter/material.dart';
import 'package:google_fonts/google_fonts.dart';

final cOpsDarkTheme = ThemeData(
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
    const COpsTheme(neonPink: Color(0xFFFF2A6D), neonCyan: Color(0xFF05D9E8)),
  ],
);

@immutable
class COpsTheme extends ThemeExtension<COpsTheme> {
  final Color neonPink;
  final Color neonCyan;
  final double scanlineOpacity;
  final double glowSpread;

  const COpsTheme({
    required this.neonPink,
    required this.neonCyan,
    this.scanlineOpacity = 0.1,
    this.glowSpread = 10.0,
  });

  @override
  COpsTheme copyWith({Color? pink, Color? cyan, double? scan, double? glow}) {
    return COpsTheme(
      neonPink: pink ?? neonPink,
      neonCyan: cyan ?? neonCyan,
      scanlineOpacity: scan ?? scanlineOpacity,
      glowSpread: glow ?? glowSpread,
    );
  }

  @override
  COpsTheme lerp(ThemeExtension<COpsTheme>? other, double t) {
    if (other is! COpsTheme) return this;
    return COpsTheme(
      neonPink: Color.lerp(neonPink, other.neonPink, t)!,
      neonCyan: Color.lerp(neonCyan, other.neonCyan, t)!,
      scanlineOpacity: lerpDouble(scanlineOpacity, other.scanlineOpacity, t)!,
      glowSpread: lerpDouble(glowSpread, other.glowSpread, t)!,
    );
  }
}
