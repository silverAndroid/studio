import 'package:cops/auth/screen.dart';
import 'package:cops/ui/scaffold.dart';
import 'package:cops/ui/theme.dart';
import 'package:flutter/material.dart';

void main() {
  runApp(const MyApp());
}

class MyApp extends StatelessWidget {
  const MyApp({super.key});

  // This widget is the root of your application.
  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Flutter Demo',
      theme: nightMarketDarkTheme,
      home: const NightMarketScaffold(body: AuthScreen()),
    );
  }
}
