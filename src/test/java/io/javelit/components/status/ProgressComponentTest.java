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
package io.javelit.components.status;

import io.javelit.core.Jt;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProgressComponentTest {

  @Test
  void integersArePercentsAndDecimalsAreRatios() {
    assertThat(Jt.progress(1).build().percent).isEqualTo(1);
    assertThat(Jt.progress(1.0).build().percent).isEqualTo(100);
    assertThat(Jt.progress(0.25).build().percent).isEqualTo(25);
    assertThat(Jt.progress(0.25f).build().percent).isEqualTo(25);
  }

  @Test
  void valuesOutOfRangeAreRejected() {
    assertThatThrownBy(() -> Jt.progress(101)).hasMessageContaining("between 0 and 100");
    assertThatThrownBy(() -> Jt.progress(-1)).hasMessageContaining("between 0 and 100");
    assertThatThrownBy(() -> Jt.progress(1.01)).hasMessageContaining("between 0.0 and 1.0");
    assertThatThrownBy(() -> Jt.progress(Double.NaN)).hasMessageContaining("between 0.0 and 1.0");
  }

  @Test
  void theTextIsOptionalAndSupportsMarkdown() {
    assertThat(Jt.progress(10).build().render()).doesNotContain("text=");
    // escaped, because it is the value of an HTML attribute
    assertThat(Jt.progress(10).text("**ten**").build().render()).contains("text=\"&lt;strong&gt;ten&lt;/strong&gt;\"");
  }

  @Test
  void widthIsChecked() {
    assertThat(Jt.progress(10).width(300).build().render()).contains("width=\"300\"");
    assertThatThrownBy(() -> Jt.progress(10).width("wide")).hasMessageContaining("Got: wide");
    assertThatThrownBy(() -> Jt.progress(10).width(-1)).hasMessageContaining("Got: -1");
  }
}
