import 'package:flutter/material.dart';

/// Represents a unique destination in your app.
/// Equivalent to the `NavKey` interface in Jetpack Navigation 3.
abstract class NavKey {
  const NavKey();
}

/// A function that maps a [NavKey] to a [Widget].
/// Equivalent to the entry provider DSL in Nav3.
typedef EntryProvider = Widget Function(BuildContext context, NavKey key);

/// The developer-owned back stack.
/// You have full control over this list, just like `SnapshotStateList<T>` in Compose.
class NavBackStack extends ValueNotifier<List<NavKey>> {
  NavBackStack(super.initialStack) : assert(initialStack.isNotEmpty);

  /// Pushes a new screen onto the stack.
  void push(NavKey key) {
    value = [...value, key];
  }

  /// Pops the top screen off the stack.
  void pop() {
    if (value.length > 1) {
      value = List.from(value)..removeLast();
    }
  }

  /// Pops routes until the specified key is at the top.
  void popTo(NavKey key) {
    final index = value.indexOf(key);
    if (index != -1) {
      value = value.sublist(0, index + 1);
    }
  }

  /// Clears the stack and sets a new root destination.
  void replaceAll(NavKey key) {
    value = [key];
  }
}
