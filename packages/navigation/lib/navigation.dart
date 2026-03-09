import 'package:flutter/material.dart';
import 'package:navigation/back_stack.dart';
import 'package:navigation/router.dart' show NavRouter;

/// The UI component that observes the back stack and renders the screens.
/// Equivalent to `NavDisplay` in Jetpack Navigation 3.
class NavDisplay extends StatelessWidget {
  final EntryProvider entryProvider;

  const NavDisplay({super.key, required this.entryProvider});

  @override
  Widget build(BuildContext context) {
    // Fetch the injected back stack
    final backStack = NavRouter.of(context);

    return ValueListenableBuilder<List<NavKey>>(
      valueListenable: backStack,
      builder: (context, stack, child) {
        return Navigator(
          pages: stack.asMap().entries.map((entry) {
            final index = entry.key;
            final navKey = entry.value;

            print('${navKey.runtimeType}_$index is being built');
            return MaterialPage(
              key: ValueKey('${navKey.runtimeType}_$index'),
              child: entryProvider(context, navKey),
            );
          }).toList(),
          onDidRemovePage: (page) {
            backStack.pop();
          },
        );
      },
    );
  }
}
