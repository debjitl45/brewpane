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

import java.util.List;

import com.microsoft.playwright.Page;
import io.javelit.core.Jt;
import io.javelit.core.JtContainer;
import io.javelit.core.JtRunnable;
import io.javelit.e2e.helpers.PlaywrightUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX_CLICK;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX_TEXT_C;

/**
 * End-to-end tests for RadioComponent.
 */
public class RadioComponentE2ETest {

  @Test
  void testBasicRadioWithStrings(TestInfo testInfo) {
    JtRunnable app = () -> {
      String color = Jt.radio("Select color", List.of("Red", "Green", "Blue")).use();
      if (color != null) {
        Jt.text("Selected: " + color).use();
      }
    };

    // Radio component exists
    // First option is selected by default (index 0)
    // Click on Green radio button
    // Verify selection changed to Green
    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      // Radio component exists
      assertThat(page.locator("jt-radio")).isVisible(WAIT_1_SEC_MAX);
      // First option is selected by default (index 0)
      assertThat(page.getByText("Selected: Red")).isVisible(WAIT_1_SEC_MAX);
      // Click on Green radio button
      page.locator("jt-radio .radio-option:nth-child(2) .radio-visual").click(WAIT_1_SEC_MAX_CLICK);
      // Verify selection changed to Green
      assertThat(page.getByText("Selected: Green")).isVisible(WAIT_1_SEC_MAX);
    });
  }

  @Test
  void testRadioWithSecondValueSelected(TestInfo testInfo) {
    JtRunnable app = () -> {
      String size = Jt.radio("Select size", List.of("Small", "Medium", "Large"))
                      .index(1)// Select "Medium" (index 1)
                      .use();
      if (size != null) {
        Jt.text("Size: " + size).use();
      }
    };

    // Radio component exists
    // Second option (Medium) is selected by default
    // Click on Large radio button
    // Verify selection changed to Large
    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      // Radio component exists
      assertThat(page.locator("jt-radio")).isVisible(WAIT_1_SEC_MAX);
      // Second option (Medium) is selected by default
      assertThat(page.getByText("Size: Medium")).isVisible(WAIT_1_SEC_MAX);
      // Click on Large radio button
      page.locator("jt-radio .radio-option:nth-child(3) .radio-visual").click(WAIT_1_SEC_MAX_CLICK);
      // Verify selection changed to Large
      assertThat(page.getByText("Size: Large")).isVisible(WAIT_1_SEC_MAX);
    });
  }

  @Test
  void testRadioWithNullIndex(TestInfo testInfo) {
    JtRunnable app = () -> {
      String option = Jt.radio("Select option", List.of("Option A", "Option B", "Option C"))
                        .index(null)// No default selection
                        .use();
      if (option != null) {
        Jt.text("Selected: " + option).use();
      } else {
        Jt.text("No option selected").use();
      }
    };

    // Radio component exists
    // No option selected initially
    // Click on Option B radio button
    // Verify selection changed to Option B
    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      // Radio component exists
      assertThat(page.locator("jt-radio")).isVisible(WAIT_1_SEC_MAX);
      // No option selected initially
      assertThat(page.getByText("No option selected")).isVisible(WAIT_1_SEC_MAX);
      // Click on Option B radio button
      page.locator("jt-radio .radio-option:nth-child(2) .radio-visual").click(WAIT_1_SEC_MAX_CLICK);
      // Verify selection changed to Option B
      assertThat(page.getByText("Selected: Option B")).isVisible(WAIT_1_SEC_MAX);
    });
  }

  @Test
  void testRadioWithObjectsAndFormatFunction(TestInfo testInfo) {
    JtRunnable app = () -> {
      record Person(String name, int age) {
      }

      List<Person> people = List.of(
          new Person("Alice", 25),
          new Person("Bob", 30),
          new Person("Charlie", 35)
      );

      Person selected = Jt.radio("Select person", people)
                          .formatFunction(p -> p.name() + " (" + p.age() + " years)")
                          .use();

      if (selected != null) {
        Jt.text("Selected: " + selected.name()).use();
      }
    };

    // Radio component exists
    // Verify formatted options are displayed
    // First option is selected by default
    // Click on Bob radio button
    // Verify selection changed to Bob
    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      // Radio component exists
      assertThat(page.locator("jt-radio")).isVisible(WAIT_1_SEC_MAX);
      // Verify formatted options are displayed
      assertThat(page.locator("jt-radio .radio-option-label",
                              new Page.LocatorOptions().setHasText("Alice (25 years)"))).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.locator("jt-radio .radio-option-label",
                              new Page.LocatorOptions().setHasText("Bob (30 years)"))).isVisible(WAIT_1_SEC_MAX);
      // First option is selected by default
      assertThat(page.getByText("Selected: Alice")).isVisible(WAIT_1_SEC_MAX);
      // Click on Bob radio button
      page.locator("jt-radio .radio-option:nth-child(2) .radio-visual").click(WAIT_1_SEC_MAX_CLICK);
      // Verify selection changed to Bob
      assertThat(page.getByText("Selected: Bob")).isVisible(WAIT_1_SEC_MAX);
    });
  }

  @Test
  void testRadioWithCaptions(TestInfo testInfo) {
    JtRunnable app = () -> {
      String plan = Jt.radio("Select plan", List.of("Basic", "Pro", "Enterprise"))
                      .captions(List.of("$0/month", "$10/month", "$50/month"))
                      .use();
      if (plan != null) {
        Jt.text("Plan: " + plan).use();
      }
    };

    // Radio component exists
    // Verify captions are displayed
    // First option (Basic) is selected by default
    // Click on Pro radio button
    // Verify selection changed to Pro
    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      // Radio component exists
      assertThat(page.locator("jt-radio")).isVisible(WAIT_1_SEC_MAX);
      // Verify captions are displayed
      assertThat(page.locator("jt-radio .radio-option:first-child .caption")).containsText("$0/month",
                                                                                           WAIT_1_SEC_MAX_TEXT_C);
      assertThat(page.locator("jt-radio .radio-option:nth-child(2) .caption")).containsText("$10/month",
                                                                                            WAIT_1_SEC_MAX_TEXT_C);
      assertThat(page.locator("jt-radio .radio-option:nth-child(3) .caption")).containsText("$50/month",
                                                                                            WAIT_1_SEC_MAX_TEXT_C);
      // First option (Basic) is selected by default
      assertThat(page.getByText("Plan: Basic")).isVisible(WAIT_1_SEC_MAX);
      // Click on Pro radio button
      page.locator("jt-radio .radio-option:nth-child(2) .radio-visual").click(WAIT_1_SEC_MAX_CLICK);
      // Verify selection changed to Pro
      assertThat(page.getByText("Plan: Pro")).isVisible(WAIT_1_SEC_MAX);
    });
  }

  @Test
  void testChoiceIsKeptWhenTheRadioIsRedrawn(TestInfo testInfo) {
    JtRunnable app = () -> {
      boolean moved = Jt.button("Move it below").use();
      if (moved) {
        Jt.text("The component is below").use();
      }
      JtContainer above = Jt.container().key("above").use();
      JtContainer below = Jt.container().key("below").use();
      String size = Jt.radio("Size", List.of("Small", "Medium", "Large")).use(moved ? below : above);
      Jt.text("Selected: " + size).use();
    };

    // Choose the last option
    // Move the component: it is drawn again
    // The option is still chosen, in the app and in the page
    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      page.locator("jt-radio .radio-option:nth-child(3) .radio-visual").click(WAIT_1_SEC_MAX_CLICK);
      assertThat(page.getByText("Selected: Large")).isVisible(WAIT_1_SEC_MAX);

      page.getByText("Move it below").click(WAIT_1_SEC_MAX_CLICK);
      assertThat(page.getByText("The component is below")).isVisible(WAIT_1_SEC_MAX);

      assertThat(page.getByText("Selected: Large")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.locator("jt-radio input").nth(2)).isChecked();
    });
  }

  @Test
  void testChoiceWithTheKeyboard(TestInfo testInfo) {
    JtRunnable app = () -> {
      String size = Jt.radio("Size", List.of("Small", "Medium", "Large")).use();
      Jt.text("Selected: " + size).use();
    };

    // Press the down arrow twice: the radio must keep the focus after the first one
    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      page.locator("jt-radio input").first().focus();
      page.keyboard().press("ArrowDown");
      assertThat(page.getByText("Selected: Medium")).isVisible(WAIT_1_SEC_MAX);
      page.keyboard().press("ArrowDown");
      assertThat(page.getByText("Selected: Large")).isVisible(WAIT_1_SEC_MAX);
    });
  }
}
