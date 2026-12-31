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
package io.javelit.components.layout;

import java.math.BigDecimal;
import java.util.List;

import io.javelit.core.Jt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Checks what the form accepts. See RecordFormE2ETest for the form itself.
 */
class RecordFormTest {

  record Person(String name, int age) {
  }

  record Invoice(String customer, BigDecimal amount) {
  }

  record Tags(List<String> tags) {
  }

  record Nothing() {
  }

  @ParameterizedTest
  @CsvSource({
      "name, Name",
      "firstName, First name",
      "homeURL, Home URL",
      "URLOfThePage, URL of the page",
      "address2Line, Address2 line",
      "first_name, First name",
      "IN_PROGRESS, In progress",
      "PRO, Pro",
      "x, X",
      "_, _"
  })
  void namesBecomeReadable(String javaName, String expected) {
    assertThat(RecordForm.readable(javaName)).isEqualTo(expected);
  }

  @Test
  void anUnsupportedFieldGivesAClearError() {
    assertThatThrownBy(() -> Jt.form(Invoice.class))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("The field amount of the record Invoice has the type java.math.BigDecimal")
        .hasMessageContaining("Supported types: String, int");
    assertThatThrownBy(() -> Jt.form(Tags.class)).hasMessageContaining("java.util.List<java.lang.String>");
    assertThatThrownBy(() -> Jt.form(Nothing.class)).hasMessageContaining("at least one field");
  }

  @Test
  void aTypoInTheNameOfAFieldGivesAClearError() {
    assertThatThrownBy(() -> Jt.form(Person.class).label("nam", "Name"))
        .hasMessageContaining("The record Person has no field nam. Fields: [name, age]");
    assertThatThrownBy(() -> Jt.form(Person.class).help("Age", "In years")).hasMessageContaining("has no field Age");
  }

  @Test
  void supportedNumbersAndTheirObjectVersionsAreAccepted() {
    record Numbers(int a, long b, float c, double d, Integer e, Long f, Float g, Double h) {
    }
    assertThat(Jt.form(Numbers.class)).isNotNull();
  }
}
