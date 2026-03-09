import 'package:flutter/widgets.dart';
import 'package:navigation/back_stack.dart' show NavBackStack;

class NavRouter extends InheritedWidget {
  final NavBackStack backStack;

  const NavRouter({super.key, required this.backStack, required super.child});

  /// Allows descendants to access the back stack via `NavRouter.of(context)`
  static NavBackStack of(BuildContext context) {
    final NavRouter? result = context
        .dependOnInheritedWidgetOfExactType<NavRouter>();
    assert(
      result != null,
      'No NavRouter found in context. Make sure you wrapped your app with NavRouter.',
    );
    return result!.backStack;
  }

  @override
  bool updateShouldNotify(NavRouter oldWidget) {
    // We don't need to notify here because NavBackStack is a ValueNotifier.
    // The ValueListenableBuilder inside NavDisplay handles the reactivity.
    return backStack != oldWidget.backStack;
  }
}
