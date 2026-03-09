import 'package:cops/auth/button.dart';
import 'package:cops/ui/scaffold.dart';
import 'package:cops/ui/theme.dart';
import 'package:flutter/material.dart';

class AuthScreen extends StatelessWidget {
  const AuthScreen({super.key});

  @override
  Widget build(BuildContext context) {
    // Access our custom theme extensions
    final nightTheme = Theme.of(context).extension<NightMarketTheme>()!;

    return NightMarketScaffold(
      body: Center(
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 40.0),
          child: Column(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              // 1. Branding / Logo Area
              const Icon(
                Icons.bolt,
                size: 80,
                color: Color(0xFF05D9E8),
              ), // Neon Cyan
              const SizedBox(height: 20),
              Text(
                "NIGHT MARKET",
                style: Theme.of(context).textTheme.displayLarge,
              ),
              const Text(
                "> STATUS: UNAUTHORIZED",
                style: TextStyle(
                  color: Colors.redAccent,
                  fontFamily: 'JetBrainsMono',
                ),
              ),
              const SizedBox(height: 80),

              // 2. The "No-Scrub" Social Buttons
              SocialAuthButton(
                label: "SYNC WITH GOOGLE",
                icon: Icons.g_mobiledata,
                onTap: () => _handleGoogleSignIn(),
                color: nightTheme.neonCyan,
              ),
              const SizedBox(height: 20),
              SocialAuthButton(
                label: "SYNC WITH APPLE",
                icon: Icons.apple,
                onTap: () => _handleAppleSignIn(),
                color: nightTheme.neonPink,
              ),
            ],
          ),
        ),
      ),
    );
  }

  void _handleGoogleSignIn() {
    /* Trigger native sheet */
  }
  void _handleAppleSignIn() {
    /* Trigger native sheet */
  }
}
