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
package io.javelit.e2e.components.data;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import io.javelit.core.Jt;
import io.javelit.core.JtRunnable;
import io.javelit.e2e.helpers.PlaywrightUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX_CLICK;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_5_SEC_MAX;

/**
 * End-to-end tests for MetricComponent.
 */
public class MetricComponentE2ETest {

  @Test
  void valueAndDeltaAreShownAndUpdated(TestInfo testInfo) {
    final JtRunnable app = () -> {
      final int sales = Jt.button("Tomorrow").use() ? 80 : 120;
      Jt.metric("**Sales**", sales).delta(sales - 100).use();
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      final Locator metric = page.locator("jt-metric");
      assertThat(metric.locator(".value")).isVisible(WAIT_5_SEC_MAX);
      assertThat(metric.locator(".label strong")).hasText("Sales");
      assertThat(metric.locator(".value")).hasText("120");
      assertThat(metric.locator(".delta.good .arrow")).hasText("↑");
      assertThat(metric.locator(".delta-text")).hasText("20");

      page.getByText("Tomorrow", new Page.GetByTextOptions().setExact(true)).click(WAIT_1_SEC_MAX_CLICK);
      assertThat(metric.locator(".value")).hasText("80");
      assertThat(metric.locator(".delta.bad .arrow")).hasText("↓");
      assertThat(metric.locator(".delta-text")).hasText("-20");
    });
  }

  @Test
  void aMetricWithoutDeltaShowsNoArrow(TestInfo testInfo) {
    final JtRunnable app = () -> Jt.metric("Users", "1,024").use();

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      assertThat(page.locator("jt-metric .value")).hasText("1,024");
      assertThat(page.locator("jt-metric .delta")).hasCount(0);
    });
  }
}
