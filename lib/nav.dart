import 'package:navigation/back_stack.dart' show NavKey;

sealed class Route extends NavKey {
  const Route();
}

class AuthRoute extends Route {
  const AuthRoute();
}

class OnboardingRoute extends Route {
  const OnboardingRoute(this.step);

  final OnboardingStep step;
}

enum OnboardingStep { calibration, profile }

class StashRoute extends Route {
  const StashRoute();
}
