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
package io.javelit.e2e.components.status;

import com.microsoft.playwright.Locator;
import io.javelit.core.Jt;
import io.javelit.core.JtContainer;
import io.javelit.core.JtRunnable;
import io.javelit.e2e.helpers.PlaywrightUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX_CLICK;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_5_SEC_MAX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * End-to-end tests for ProgressComponent.
 */
public class ProgressComponentE2ETest {

  @Test
  void theBarHasTheRightLength(TestInfo testInfo) {
    final JtRunnable app = () -> Jt.progress(0.25).text("A **quarter**").width(400).use();

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      assertThat(page.getByText("A quarter")).isVisible(WAIT_5_SEC_MAX);
      final Locator track = page.locator("jt-progress .track");
      assertThat(track).hasAttribute("aria-valuenow", "25");
      assertThat(track.boundingBox().width).isCloseTo(400, within(1.0));
      assertThat(page.locator("jt-progress .bar").boundingBox().width).isCloseTo(100, within(1.0));
    });
  }

  @Test
  void itFollowsALongTask(TestInfo testInfo) {
    final JtRunnable app = () -> {
      final JtContainer slot = Jt.empty().use();
      if (Jt.button("Start").use()) {
        Jt.progress(10).use(slot);
        Thread.sleep(700);
        Jt.progress(60).use(slot);
        Thread.sleep(700);
        Jt.success("Done").use(slot);
      }
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      page.locator("jt-button button").click(WAIT_1_SEC_MAX_CLICK);
      final Locator track = page.locator("jt-progress .track");
      assertThat(track).hasAttribute("aria-valuenow", "10");
      assertThat(track).hasAttribute("aria-valuenow", "60");
      assertThat(page.getByText("Done")).isVisible(WAIT_5_SEC_MAX);
      assertThat(track).hasCount(0);
    });
  }
}
