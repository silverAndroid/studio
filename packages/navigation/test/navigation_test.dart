import 'package:flutter_test/flutter_test.dart';

import 'package:navigation/back_stack.dart';

class _TestKey extends NavKey {
  final String name;

  const _TestKey(this.name);

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is _TestKey &&
          runtimeType == other.runtimeType &&
          name == other.name;

  @override
  int get hashCode => name.hashCode;
}

void main() {
  group('NavBackStack', () {
    test('initial stack is not empty', () {
      expect(() => NavBackStack([]), throwsAssertionError);
    });

    test('push adds a new key to the stack', () {
      final backStack = NavBackStack([_TestKey('Home')]);
      backStack.push(_TestKey('Profile'));
      expect(backStack.value, [_TestKey('Home'), _TestKey('Profile')]);
    });

    test('pop removes the top key from the stack', () {
      final backStack = NavBackStack([_TestKey('Home'), _TestKey('Profile')]);
      backStack.pop();
      expect(backStack.value, [_TestKey('Home')]);
    });

    test('pop does not remove the last key', () {
      final backStack = NavBackStack([_TestKey('Home')]);
      backStack.pop();
      expect(backStack.value, [_TestKey('Home')]);
    });

    test('popTo pops until the specified key is at the top', () {
      final backStack = NavBackStack([
        _TestKey('Home'),
        _TestKey('Profile'),
        _TestKey('Settings'),
      ]);
      backStack.popTo(_TestKey('Profile'));
      expect(backStack.value, [_TestKey('Home'), _TestKey('Profile')]);
    });

    test('replaceAll clears the stack and sets a new root key', () {
      final backStack = NavBackStack([_TestKey('Home'), _TestKey('Profile')]);
      backStack.replaceAll(_TestKey('Login'));
      expect(backStack.value, [_TestKey('Login')]);
    });
  });
}
