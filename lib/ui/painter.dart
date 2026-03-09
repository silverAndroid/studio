import 'package:flutter/material.dart';

class ScanlinePainter extends CustomPainter {
  final double opacity;
  final double lineGap;

  ScanlinePainter({this.opacity = 0.1, this.lineGap = 3.0});

  @override
  void paint(Canvas canvas, Size size) {
    final paint = Paint()
      ..color = Colors.black.withOpacity(opacity)
      ..strokeWidth = 1.0;

    // Draw horizontal lines across the entire screen
    for (double y = 0; y < size.height; y += lineGap) {
      canvas.drawLine(Offset(0, y), Offset(size.width, y), paint);
    }

    // Optional: Add a subtle vignette (darker edges)
    final Rect rect = Offset.zero & size;
    final Paint vignettePaint = Paint()
      ..shader = RadialGradient(
        colors: [Colors.transparent, Colors.black.withOpacity(0.3)],
        stops: const [0.6, 1.0],
      ).createShader(rect);

    canvas.drawRect(rect, vignettePaint);
  }

  @override
  bool shouldRepaint(covariant ScanlinePainter oldDelegate) =>
      oldDelegate.opacity != opacity || oldDelegate.lineGap != lineGap;
}
