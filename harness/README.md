Headless harness used to verify the effects and capture the screenshots.

It compiles the same sources the APK uses and runs them against the Android framework on the JVM
(Robolectric, native graphics), so the real view code and the real image pipeline execute without a
device. The models are run separately on the test photos and their landmark and mask output is fed
in, because MediaPipe's native inference cannot run on the JVM:

  - face landmarks  -> a text file, one "x y" per line, 478 lines
  - person mask     -> a greyscale PNG, 0 = background, 255 = person

  UiShots.java       the FACE / BODY / CROP captures in screenshots/
  EffectHarness.java one tile per effect, plus the heal before/after and the body tests
  UiHarness.java     the editor screen with sliders driven by real touch events

Run with: gradle test --tests UiShots   (see build.gradle.txt for the dependencies)
