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
/* Modified for Brewpane by Debjit Karmakar. See the NOTICE file. */
package io.javelit.e2e.components.input;

import java.util.concurrent.atomic.AtomicReference;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.options.WaitUntilState;
import io.javelit.core.Jt;
import io.javelit.core.JtRunnable;
import io.javelit.e2e.helpers.PlaywrightUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX_CLICK;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX_FILL;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX_PRESS;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX_VALUE;

/**
 * End-to-end tests for NumberInputComponent.
 */
public class NumberInputComponentE2ETest {

  @Test
  void testDirectInput(TestInfo testInfo) {
    JtRunnable app = () -> {
      final Number value = Jt.numberInput("Test Input").use();
      Jt.text("Value: " + value).use();
    };

    // number input exists
    // number input text is correct
    // Enter a value in the number input
    // Press Enter to submit
    // Verify the value is displayed
    PlaywrightUtils.runInBrowser(testInfo, app, page -> {

      // number input exists
      assertThat(page.locator("jt-number-input")).isVisible(WAIT_1_SEC_MAX);
      // number input text is correct
      assertThat(page.getByText("Test Input")).isVisible(WAIT_1_SEC_MAX);
      // Enter a value in the number input
      final Locator input = page.locator("jt-number-input input");
      input.fill("42", WAIT_1_SEC_MAX_FILL);
      // Press Enter to submit
      input.press("Enter", WAIT_1_SEC_MAX_PRESS);
      // Verify the value is displayed
      assertThat(page.getByText("Value: 42")).isVisible(WAIT_1_SEC_MAX);
    });
  }

  /**
   * The library that formats the number comes from the internet: it can arrive after the number is shown.
   */
  @Test
  void testFormatWhenTheLibraryIsLate(TestInfo testInfo) {
    final JtRunnable app = () -> Jt.numberInput("Price", Double.class).value(3.14159).format("%.2f").use();

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      final AtomicReference<Route> library = new AtomicReference<>();
      page.route("**/sprintf*.js", library::set);
      // the page is not complete without the library: do not wait for that
      page.reload(new Page.ReloadOptions().setWaitUntil(WaitUntilState.COMMIT));
      page.waitForCondition(() -> library.get() != null);
      final Locator input = page.locator("jt-number-input input");
      assertThat(input).hasValue("3.14159", WAIT_1_SEC_MAX_VALUE);

      library.get().resume();
      assertThat(input).hasValue("3.14", WAIT_1_SEC_MAX_VALUE);
    });
  }

  @Test
  void testStepButtons(TestInfo testInfo) {
    JtRunnable app = () -> {
      Integer value = Jt.numberInput("Counter", Integer.class)
                        .value(5)
                        .step(1)
                        .use();
      Jt.text("Count: " + value).use();
    };

    // button exists
    // Initial value should be 5
    // Click the + button --> value should increment
    // Click the - button twice - value should decrement
    PlaywrightUtils.runInBrowser(testInfo, app, page -> {

      // button exists
      assertThat(page.locator("jt-number-input")).isVisible(WAIT_1_SEC_MAX);
      // Initial value should be 5
      assertThat(page.getByText("Count: 5")).isVisible(WAIT_1_SEC_MAX);
      // Click the + button --> value should increment
      final Locator plusButton = page.locator("jt-number-input .step-up");
      plusButton.click(WAIT_1_SEC_MAX_CLICK);
      assertThat(page.getByText("Count: 6")).isVisible(WAIT_1_SEC_MAX);
      // Click the - button twice - value should decrement
      final Locator minusButton = page.locator("jt-number-input .step-down");
      minusButton.click(new Locator.ClickOptions().setClickCount(2));
      assertThat(page.getByText("Count: 4")).isVisible(WAIT_1_SEC_MAX);

    });
  }
}
