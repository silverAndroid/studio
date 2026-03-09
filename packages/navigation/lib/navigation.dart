import 'package:flutter/material.dart';
import 'package:navigation/back_stack.dart';

/// The UI component that observes the back stack and renders the screens.
/// Equivalent to `NavDisplay` in Jetpack Navigation 3.
class NavDisplay extends StatelessWidget {
  final NavBackStack backStack;
  final EntryProvider entryProvider;

  const NavDisplay({
    super.key,
    required this.backStack,
    required this.entryProvider,
  });

  @override
  Widget build(BuildContext context) {
    return ValueListenableBuilder<List<NavKey>>(
      valueListenable: backStack,
      builder: (context, stack, child) {
        return Navigator(
          // Map each NavKey to a Flutter Page
          pages: stack.asMap().entries.map((entry) {
            final index = entry.key;
            final navKey = entry.value;

            return MaterialPage(
              // Ensures unique keys even if the same route is pushed twice
              key: ValueKey('${navKey.runtimeType}_$index'),
              child: entryProvider(context, navKey),
            );
          }).toList(),

          // Handles the OS back button (e.g., Android back swipe/button)
          onDidRemovePage: (page) => {
            // If the removed page is the top of the stack, pop it from the back stack
            if (page.key ==
                ValueKey(
                  '${backStack.value.last.runtimeType}_${backStack.value.length - 1}',
                ))
              {backStack.pop()},
          },
        );
      },
    );
  }
}
