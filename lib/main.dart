import 'package:cops/auth/screen.dart';
import 'package:cops/nav.dart';
import 'package:cops/ui/scaffold.dart';
import 'package:cops/ui/theme.dart';
import 'package:flutter/material.dart';
import 'package:navigation/back_stack.dart' show NavBackStack;
import 'package:navigation/navigation.dart' show NavDisplay;
import 'package:navigation/router.dart' show NavRouter;

void main() {
  runApp(const COpsApp());
}

class COpsApp extends StatefulWidget {
  const COpsApp({super.key});

  // This widget is the root of your application.
  @override
  State<COpsApp> createState() => _COpsAppState();
}

class _COpsAppState extends State<COpsApp> {
  late final NavBackStack _backStack;

  @override
  void initState() {
    super.initState();
    _backStack = NavBackStack([AuthRoute()]);
  }

  @override
  void dispose() {
    _backStack.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return NavRouter(
      backStack: _backStack,
      child: MaterialApp(
        theme: cOpsDarkTheme,
        title: 'COps',
        home: COpsScaffold(
          body: NavDisplay(
            entryProvider: (context, key) {
              return switch (key) {
                AuthRoute() => const AuthScreen(),
                _ => Scaffold(body: Center(child: Text('Unknown Route $key'))),
              };
            },
          ),
        ),
      ),
    );
  }
}
