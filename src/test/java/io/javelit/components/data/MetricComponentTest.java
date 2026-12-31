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
package io.javelit.components.data;

import io.javelit.components.data.MetricComponent.DeltaColor;
import io.javelit.core.Jt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class MetricComponentTest {

  @Test
  void numbersAreShownWithoutScientificNotation() {
    assertThat(Jt.metric("m", 12_345_678.9).build().value).isEqualTo("12345678.9");
    assertThat(Jt.metric("m", 0.1f).build().value).isEqualTo("0.1");
    assertThat(Jt.metric("m", 42).build().value).isEqualTo("42");
    assertThat(Jt.metric("m", Double.NaN).build().value).isEqualTo("NaN");
    assertThat(Jt.metric("m", "70 °F").build().value).isEqualTo("70 °F");
    assertThat(Jt.metric("m", null).build().value).isEqualTo("—");
  }

  @ParameterizedTest
  @CsvSource({
      "1.2 °F, NORMAL, up, good",
      "-8%, NORMAL, down, bad",
      "−8%, NORMAL, down, bad",
      "1.2, INVERSE, up, bad",
      "-8%, INVERSE, down, good",
      "-8%, OFF, down, off"
  })
  void theSignOfTheDeltaGivesTheArrowAndTheColor(String delta, DeltaColor color, String direction, String tone) {
    final MetricComponent metric = Jt.metric("m", 1).delta(delta).deltaColor(color).build();
    assertThat(metric.deltaDirection).isEqualTo(direction);
    assertThat(metric.deltaTone).isEqualTo(tone);
  }

  @Test
  void theDeltaIsOptional() {
    assertThat(Jt.metric("m", 1).build().render()).doesNotContain("delta");
    assertThat(Jt.metric("m", 1).delta(" ").build().render()).doesNotContain("delta");
    assertThat(Jt.metric("m", 1).delta(-0.5).build().render()).contains("delta=\"-0.5\"");
  }

  @Test
  void textsAreEscaped() {
    assertThat(Jt.metric("m", "<script>").delta("<script>").build().render()).doesNotContain("<script>");
  }
}
