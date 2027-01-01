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
package io.javelit.components.input;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MultiSelectComponentTest {

  private static final List<String> COLORS = List.of("Red", "Green", "Blue");

  // no getters and no public field: this object cannot be written as JSON
  private static final class Engine {
  }

  private static MultiSelectComponent.Builder<String> colors() {
    return new MultiSelectComponent.Builder<>("Colors", COLORS);
  }

  @Test
  void positionsSentByTheBrowserBecomeTheJavaObjects() {
    final Engine diesel = new Engine();
    final Engine electric = new Engine();
    final MultiSelectComponent<Engine> component =
        new MultiSelectComponent.Builder<>("Engines", List.of(diesel, electric)).build();
    assertThat(component.convert(List.of(1, 0))).containsExactly(electric, diesel);
  }

  @Test
  void theSelectionKeepsTheOrderOfTheClicksAndHasNoDuplicate() {
    assertThat(colors().build().convert(List.of(2, 0, 2))).containsExactly("Blue", "Red");
  }

  @Test
  void anEmptySelectionIsAnEmptyList() {
    assertThat(colors().build().convert(List.of())).isEmpty();
    assertThat(colors().build().validate(null)).isEmpty();
  }

  @Test
  void theReturnedListCannotBeModified() {
    final List<String> selection = colors().build().convert(List.of(0));
    assertThatThrownBy(() -> selection.add("Blue")).isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void invalidValuesFromTheBrowserAreRejected() {
    final MultiSelectComponent<String> component = colors().maxSelections(2).build();
    assertThatThrownBy(() -> component.convert(List.of(3))).hasMessageContaining("Index is 3");
    assertThatThrownBy(() -> component.convert(List.of(-1))).hasMessageContaining("Index is -1");
    assertThatThrownBy(() -> component.convert("Red")).hasMessageContaining("Unsupported value");
    assertThatThrownBy(() -> component.convert(List.of("Pink"))).hasMessageContaining("Unsupported option");
    assertThatThrownBy(() -> component.convert(List.of(0, 1, 2))).hasMessageContaining("maxSelections is 2");
  }

  @Test
  void newOptionsAreAcceptedOnlyIfEnabled() {
    final MultiSelectComponent<String> component = colors().acceptNewOptions(true).build();
    assertThat(component.convert(List.of(0, " Pink "))).containsExactly("Red", "Pink");
    assertThatThrownBy(() -> new MultiSelectComponent.Builder<>("Numbers", List.of(1, 2)).acceptNewOptions(true))
        .hasMessageContaining("must all be of type String");
  }

  @Test
  void theInitialSelectionMustBeValid() {
    assertThatThrownBy(() -> colors().value(List.of("Pink")).build()).hasMessageContaining("Pink is not in the options");
    assertThatThrownBy(() -> colors().value(COLORS).maxSelections(1).build()).hasMessageContaining("maxSelections is 1");
    assertThatThrownBy(() -> colors().maxSelections(0)).hasMessageContaining("greater than 0");
  }

  @Test
  void theHtmlContainsTheCurrentSelection() {
    final MultiSelectComponent<String> component = colors().value(List.of("Blue", "Red")).build();
    assertThat(component.render()).contains("selected-json=\"[2,0]\"");
  }

  @Test
  void textsAreEscapedInTheHtml() {
    final MultiSelectComponent<String> component =
        new MultiSelectComponent.Builder<>("Tags", List.of("\"><script>alert(1)</script>")).build();
    assertThat(component.render()).doesNotContain("<script>");
  }

  @Test
  void nullCanBeAnOption() {
    final MultiSelectComponent<String> component =
        new MultiSelectComponent.Builder<>("Size", Arrays.asList("Small", null)).build();
    assertThat(component.convert(List.of(1))).containsExactly((String) null);
    assertThat(component.getOptionsJson()).isEqualTo("[\"Small\",\"null\"]");
  }
}
