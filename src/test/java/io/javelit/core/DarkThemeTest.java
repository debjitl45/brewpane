/*
 * Copyright © 2025 Cyril de Catheu (cdecatheu@hey.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.javelit.core;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks the colors of the dark theme without a browser. See ThemeE2ETest for the setting itself.
 */
class DarkThemeTest {

  private static final Map<String, String> LIGHT = new HashMap<>();
  private static final Map<String, String> DARK = new HashMap<>();

  static {
    final String css;
    try (InputStream in = DarkThemeTest.class.getResourceAsStream("/design_system.html.mustache")) {
      css = new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new AssertionError(e);
    }
    final int darkStart = css.indexOf("[data-theme=\"dark\"]");
    assertThat(darkStart).isPositive();
    readVariables(css.substring(0, darkStart), LIGHT);
    readVariables(css.substring(darkStart), DARK);
  }

  private static void readVariables(final String css, final Map<String, String> variables) {
    final Matcher m = Pattern.compile("(--jt-[a-z0-9-]+):\\s*([^;]+);").matcher(css);
    while (m.find()) {
      variables.put(m.group(1), m.group(2).trim());
    }
  }

  @Test
  void theDarkThemeOnlyRedefinesVariablesThatExist() {
    assertThat(DARK).isNotEmpty();
    assertThat(LIGHT.keySet()).containsAll(DARK.keySet());
  }

  @Test
  void everyBackgroundAndTextColorHasADarkVersion() {
    assertThat(LIGHT.keySet().stream()
                    .filter(k -> k.matches("--jt-(bg|text|code)-.*"))
                    // white is used on top of a colored background
                    .filter(k -> !k.equals("--jt-text-white")))
        .isSubsetOf(DARK.keySet());
  }

  /** 4.5 is the minimum contrast for texts in WCAG 2, level AA. */
  @ParameterizedTest
  @CsvSource({
      "--jt-text-primary, --jt-bg-primary, ",
      "--jt-text-primary, --jt-bg-secondary, ",
      "--jt-text-primary, --jt-bg-tertiary, ",
      "--jt-text-primary, --jt-bg-input, ",
      "--jt-text-secondary, --jt-bg-primary, ",
      "--jt-text-secondary, --jt-bg-secondary, ",
      "--jt-text-secondary, --jt-bg-input, ",
      "--jt-text-muted, --jt-bg-primary, ",
      "--jt-theme-color, --jt-bg-primary, ",
      "--jt-danger-color, --jt-bg-primary, ",
      "--jt-success-color, --jt-bg-primary, ",
      "--jt-error-color, --jt-bg-primary, --jt-bg-error",
      "--jt-success-color, --jt-bg-primary, --jt-bg-success",
      "--jt-info-color, --jt-bg-primary, --jt-bg-info",
      "--jt-warning-color, --jt-bg-primary, --jt-bg-warning",
      "--jt-code-text, --jt-code-bg, ",
      "--jt-code-comment, --jt-code-bg, ",
      "--jt-code-punctuation, --jt-code-bg, ",
      "--jt-code-number, --jt-code-bg, ",
      "--jt-code-string, --jt-code-bg, ",
      "--jt-code-operator, --jt-code-bg, ",
      "--jt-code-keyword, --jt-code-bg, ",
      "--jt-code-function, --jt-code-bg, ",
      "--jt-code-variable, --jt-code-bg, "
  })
  void textsAreReadable(String text, String background, String overlay) {
    double[] behind = rgba(DARK.get(background));
    if (overlay != null) {
      behind = blend(rgba(DARK.get(overlay)), behind);
    }
    assertThat(contrast(rgba(DARK.get(text)), behind)).isGreaterThanOrEqualTo(4.5);
  }

  // red, green, blue between 0 and 255, and opacity between 0 and 1
  private static double[] rgba(final String color) {
    if (color.startsWith("#")) {
      final int hex = Integer.parseInt(color.substring(1), 16);
      return new double[]{hex >> 16, hex >> 8 & 255, hex & 255, 1};
    }
    final Matcher m = Pattern.compile("rgba\\((\\d+), (\\d+), (\\d+), ([\\d.]+)\\)").matcher(color);
    assertThat(m.matches()).as("format of %s", color).isTrue();
    final double[] res = new double[4];
    for (int i = 0; i < 4; i++) {
      res[i] = Double.parseDouble(m.group(i + 1));
    }
    return res;
  }

  private static double[] blend(final double[] front, final double[] back) {
    final double[] res = {0, 0, 0, 1};
    for (int i = 0; i < 3; i++) {
      res[i] = front[i] * front[3] + back[i] * (1 - front[3]);
    }
    return res;
  }

  private static double contrast(final double[] a, final double[] b) {
    final double la = luminance(a);
    final double lb = luminance(b);
    return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
  }

  private static double luminance(final double[] color) {
    final double[] linear = new double[3];
    for (int i = 0; i < 3; i++) {
      final double c = color[i] / 255;
      linear[i] = c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
    return 0.2126 * linear[0] + 0.7152 * linear[1] + 0.0722 * linear[2];
  }
}
