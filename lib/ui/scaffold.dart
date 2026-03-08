import 'package:cops/ui/painter.dart';
import 'package:flutter/material.dart';

class NightMarketScaffold extends StatelessWidget {
  final Widget body;
  final String? title;

  const NightMarketScaffold({super.key, required this.body, this.title});

  @override
  Widget build(BuildContext context) {
    // Check if we are in "Safe Mode" (we'll define this in the next step)
    final isSafeMode = Theme.of(context).brightness == Brightness.light;

    return Scaffold(
      body: Stack(
        children: [
          // 1. The Actual Content
          SafeArea(child: body),

          // 2. The Cyberpunk FX (Hidden in Safe Mode)
          if (!isSafeMode)
            IgnorePointer(
              child: CustomPaint(
                size: Size.infinite,
                painter: ScanlinePainter(opacity: 0.08, lineGap: 4.0),
              ),
            ),
        ],
      ),
    );
  }
}
