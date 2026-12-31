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
package io.javelit.e2e.components.input;

import java.util.List;

import com.microsoft.playwright.Locator;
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
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_5_SEC_MAX;

/**
 * End-to-end tests for MultiSelectComponent.
 */
public class MultiSelectComponentE2ETest {

  private static final List<String> COLORS = List.of("Red", "Green", "Blue");

  record Product(String name, double price) {
  }

  private static Locator option(final Page page, final String text) {
    return page.locator("jt-multiselect .multiselect-option", new Page.LocatorOptions().setHasText(text));
  }

  @Test
  void optionsCanBeAddedAndRemoved(TestInfo testInfo) {
    final JtRunnable app = () -> {
      final List<String> colors = Jt.multiselect("Colors", COLORS).value(List.of("Green")).use();
      Jt.text("Selected: " + colors).use();
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      assertThat(page.getByText("Selected: [Green]")).isVisible(WAIT_5_SEC_MAX);

      page.locator("jt-multiselect input").click(WAIT_1_SEC_MAX_CLICK);
      // a selected option is not proposed anymore
      assertThat(page.locator("jt-multiselect .multiselect-option")).hasText(new String[]{"Red", "Blue"});
      option(page, "Red").click(WAIT_1_SEC_MAX_CLICK);
      assertThat(page.getByText("Selected: [Green, Red]")).isVisible(WAIT_1_SEC_MAX);
      // the list stays open, so that several options can be selected in a row
      option(page, "Blue").click(WAIT_1_SEC_MAX_CLICK);
      assertThat(page.getByText("Selected: [Green, Red, Blue]")).isVisible(WAIT_1_SEC_MAX);

      page.getByLabel("Remove Green").click(WAIT_1_SEC_MAX_CLICK);
      assertThat(page.getByText("Selected: [Red, Blue]")).isVisible(WAIT_1_SEC_MAX);
      page.getByLabel("Clear all").click(WAIT_1_SEC_MAX_CLICK);
      assertThat(page.getByText("Selected: []")).isVisible(WAIT_1_SEC_MAX);
    });
  }

  @Test
  void theKeyboardIsEnough(TestInfo testInfo) {
    final JtRunnable app = () -> {
      final List<String> colors = Jt.multiselect("Colors", COLORS).use();
      Jt.text("Selected: " + colors).use();
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      final Locator input = page.locator("jt-multiselect input");
      input.pressSequentially("gre");
      assertThat(page.locator("jt-multiselect .multiselect-option")).hasText(new String[]{"Green"});
      input.press("Enter");
      assertThat(page.getByText("Selected: [Green]")).isVisible(WAIT_1_SEC_MAX);
      input.press("ArrowDown");
      input.press("Enter");
      assertThat(page.getByText("Selected: [Green, Blue]")).isVisible(WAIT_1_SEC_MAX);
      input.press("Backspace");
      assertThat(page.getByText("Selected: [Green]")).isVisible(WAIT_1_SEC_MAX);
      input.press("Escape");
      assertThat(page.locator("jt-multiselect .multiselect-options")).isHidden();
    });
  }

  @Test
  void theAppGetsItsOwnObjectsAndTheLimitIsRespected(TestInfo testInfo) {
    final List<Product> products = List.of(new Product("Tea", 2.5), new Product("Coffee", 3), new Product("Cake", 4.5));
    final JtRunnable app = () -> {
      final List<Product> order = Jt.multiselect("Order", products)
                                    .formatFunction(p -> p.name() + " at " + p.price())
                                    .maxSelections(2)
                                    .use();
      Jt.text("Total: " + order.stream().mapToDouble(Product::price).sum()).use();
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      page.locator("jt-multiselect input").click(WAIT_1_SEC_MAX_CLICK);
      option(page, "Tea at 2.5").click(WAIT_1_SEC_MAX_CLICK);
      option(page, "Cake at 4.5").click(WAIT_1_SEC_MAX_CLICK);
      assertThat(page.getByText("Total: 7.0")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.getByText("You can only select up to 2 options")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.locator("jt-multiselect .multiselect-option")).hasCount(0);
    });
  }

  @Test
  void aNewOptionCanBeTyped(TestInfo testInfo) {
    final JtRunnable app = () -> {
      final List<String> tags = Jt.multiselect("Tags", List.of("java")).acceptNewOptions(true).use();
      Jt.text("Selected: " + tags).use();
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      page.locator("jt-multiselect input").pressSequentially("streamlit");
      assertThat(page.getByText("Add: streamlit")).isVisible(WAIT_1_SEC_MAX);
      page.locator("jt-multiselect input").press("Enter");
      assertThat(page.getByText("Selected: [streamlit]")).isVisible(WAIT_1_SEC_MAX);
    });
  }

  @Test
  void theAppCanChangeTheSelection(TestInfo testInfo) {
    final JtRunnable app = () -> {
      if (Jt.button("Reset").use()) {
        Jt.setComponentState("colors", List.of("Blue"));
      }
      final List<String> colors = Jt.multiselect("Colors", COLORS).key("colors").use();
      Jt.text("Selected: " + colors).use();
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      page.locator("jt-multiselect input").click(WAIT_1_SEC_MAX_CLICK);
      option(page, "Red").click(WAIT_1_SEC_MAX_CLICK);
      assertThat(page.getByText("Selected: [Red]")).isVisible(WAIT_1_SEC_MAX);
      page.getByText("Reset").click(WAIT_1_SEC_MAX_CLICK);
      assertThat(page.getByText("Selected: [Blue]")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.locator("jt-multiselect .multiselect-tag-text")).hasText(new String[]{"Blue"});
    });
  }

  @Test
  void aFormThatIsClearedShowsTheInitialValuesAgain(TestInfo testInfo) {
    final List<Product> products = List.of(new Product("Tea", 2.5), new Product("Cake", 4.5));
    final JtRunnable app = () -> {
      final JtContainer form = Jt.form().clearOnSubmit(true).use();
      final String name = Jt.textInput("Name").value("Asha").use(form);
      final Product main = Jt.selectbox("Main", products).formatFunction(Product::name).use(form);
      final List<Product> extras = Jt.multiselect("Extras", products)
                                     .value(List.of(products.get(1)))
                                     .formatFunction(Product::name)
                                     .use(form);
      Jt.formSubmitButton("Order").use(form);
      Jt.text("%s: %s + %s".formatted(name, main.name(), extras.stream().map(Product::name).toList())).use();
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      page.locator("jt-text-input input").fill("Ravi");
      page.locator("jt-text-input input").press("Tab");
      page.locator("jt-selectbox .selectbox-control").click(WAIT_1_SEC_MAX_CLICK);
      page.locator("jt-selectbox .selectbox-option", new Page.LocatorOptions().setHasText("Cake")).click(WAIT_1_SEC_MAX_CLICK);
      page.getByLabel("Remove Cake").click(WAIT_1_SEC_MAX_CLICK);
      page.locator("jt-multiselect input").click(WAIT_1_SEC_MAX_CLICK);
      option(page, "Tea").click(WAIT_1_SEC_MAX_CLICK);
      page.locator("jt-multiselect input").press("Escape"); // the open list covers the submit button
      page.locator("jt-form-submit-button button").click(WAIT_1_SEC_MAX_CLICK);

      assertThat(page.getByText("Ravi: Cake + [Tea]")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.locator("jt-text-input input")).hasValue("Asha");
      assertThat(page.locator("jt-selectbox .selectbox-value")).hasText("Tea");
      assertThat(page.locator("jt-multiselect .multiselect-tag-text")).hasText(new String[]{"Cake"});

      // the next run uses the initial values
      page.locator("jt-form-submit-button button").click(WAIT_1_SEC_MAX_CLICK);
      assertThat(page.getByText("Asha: Tea + [Cake]")).isVisible(WAIT_1_SEC_MAX);
    });
  }
}
