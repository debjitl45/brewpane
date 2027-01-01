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

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import io.javelit.core.Jt;
import io.javelit.core.JtRunnable;
import io.javelit.e2e.helpers.PlaywrightUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX_CLICK;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_50_MS_MAX;

/**
 * End-to-end tests for ToggleComponent.
 */
public class CheckboxComponentE2ETest {

  @Test
  void testSimpleToggleClick(TestInfo testInfo) {
    JtRunnable app = () -> {
      boolean toggle = Jt.checkbox("Enable notifications").use();
      if (toggle) {
        Jt.text("Notifications are **enabled**").use();
      } else {
        Jt.text("Notifications are **disabled**").use();
      }
    };

    // Toggle component exists
    // Initial state shows "disabled" message
    // "Enabled" message is not visible initially
    // Wait for toggle input to be visible and click it
    // "Enabled" message is now visible
    // "Disabled" message is no longer visible
    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      // Toggle component exists
      assertThat(page.locator("jt-checkbox")).isVisible(WAIT_1_SEC_MAX);
      // Initial state shows "disabled" message
      assertThat(page.getByText("Notifications are **disabled**")).isVisible(WAIT_1_SEC_MAX);
      // "Enabled" message is not visible initially
      assertThat(page.getByText("Notifications are **enabled**")).not().isVisible(WAIT_50_MS_MAX);
      // Wait for toggle input to be visible and click it
      page.locator("jt-checkbox .checkbox-visual").click(WAIT_1_SEC_MAX_CLICK);
      // "Enabled" message is now visible
      assertThat(page.getByText("Notifications are **enabled**")).isVisible(WAIT_1_SEC_MAX);
      // "Disabled" message is no longer visible
      assertThat(page.getByText("Notifications are **disabled**")).not().isVisible(WAIT_50_MS_MAX);
    });
  }

  @Test
  void testToggleWithDefaultValueTrue(TestInfo testInfo) {
    JtRunnable app = () -> {
      boolean toggle = Jt.checkbox("Auto-save").value(true).use();
      if (toggle) {
        Jt.text("Notifications are **enabled**").use();
      } else {
        Jt.text("Notifications are **disabled**").use();
      }
    };

    // Toggle component exists
    // Initial state shows "enabled" message
    // "disabled" message is not visible initially
    // Wait for toggle input to be visible and click it
    // "Disabled" message is now visible
    // "Enabled" message is no longer visible
    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      // Toggle component exists
      assertThat(page.locator("jt-checkbox")).isVisible(WAIT_1_SEC_MAX);
      // Initial state shows "enabled" message
      assertThat(page.getByText("Notifications are **enabled**")).isVisible(WAIT_1_SEC_MAX);
      // "disabled" message is not visible initially
      assertThat(page.getByText("Notifications are **disabled**")).not().isVisible(WAIT_50_MS_MAX);
      // Wait for toggle input to be visible and click it
      page.locator("jt-checkbox .checkbox-visual").click(WAIT_1_SEC_MAX_CLICK);
      // "Disabled" message is now visible
      assertThat(page.getByText("Notifications are **disabled**")).isVisible(WAIT_1_SEC_MAX);
      // "Enabled" message is no longer visible
      assertThat(page.getByText("Notifications are **enabled**")).not().isVisible(WAIT_50_MS_MAX);
    });
  }

  @Test
  void testClickOnTheLabel(TestInfo testInfo) {
    JtRunnable app = () -> {
      boolean agreed = Jt.checkbox("I agree with the [rules](#rules)").use();
      Jt.text("Agreed: " + agreed).use();
      boolean locked = Jt.checkbox("Locked").disabled(true).use();
      Jt.text("Locked is on: " + locked).use();
    };

    // A click on the text is the same as a click on the box
    // A click on a link in the text only opens the link
    // A disabled component does not change
    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      page.getByText("I agree").click(new Locator.ClickOptions().setTimeout(1000).setPosition(5, 5));
      assertThat(page.getByText("Agreed: true")).isVisible(WAIT_1_SEC_MAX);

      page.getByText("rules").click(WAIT_1_SEC_MAX_CLICK);
      page.getByText("Locked", new Page.GetByTextOptions().setExact(true)).click(new Locator.ClickOptions().setTimeout(1000).setForce(true));
      page.waitForTimeout(300);
      assertThat(page.getByText("Agreed: true")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.getByText("Locked is on: false")).isVisible(WAIT_1_SEC_MAX);
    });
  }

  @Test
  void testChangeWithTheKeyboard(TestInfo testInfo) {
    JtRunnable app = () -> Jt.text("Agreed: " + Jt.checkbox("I agree").use()).use();

    // Press the space bar twice: the component must keep the focus after the first one
    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      page.locator("jt-checkbox input").focus();
      page.keyboard().press("Space");
      assertThat(page.getByText("Agreed: true")).isVisible(WAIT_1_SEC_MAX);
      page.keyboard().press("Space");
      assertThat(page.getByText("Agreed: false")).isVisible(WAIT_1_SEC_MAX);
    });
  }
}
