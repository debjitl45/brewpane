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
package io.javelit.e2e.components.layout;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import io.javelit.core.Jt;
import io.javelit.core.JtPage;
import io.javelit.core.JtRunnable;
import io.javelit.e2e.helpers.PlaywrightUtils;
import org.intellij.lang.annotations.Language;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static io.javelit.e2e.helpers.PlaywrightUtils.EXACT_MATCH;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX_CLICK;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_5_SEC_MAX;

/**
 * End-to-end tests for fragments. See FragmentTest for the rules that can be checked without a browser.
 */
public class FragmentE2ETest {

  /** Adds 1 to a counter that is saved in the session, and returns it. */
  private static int count(final String name) {
    return Jt.sessionState().computeInt(name, (k, v) -> v == null ? 1 : v + 1);
  }

  private static void click(final Page page, final String text) {
    page.getByText(text, EXACT_MATCH).click(WAIT_1_SEC_MAX_CLICK);
  }

  @Test
  void aClickInsideAFragmentOnlyRunsTheFragment(TestInfo testInfo) {
    final JtRunnable app = () -> {
      Jt.text("App runs: " + count("app")).use();
      Jt.fragment(() -> {
        Jt.button("Inside").use();
        Jt.text("Fragment runs: " + count("fragment")).use();
      }).use();
      Jt.button("Outside").use();
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      assertThat(page.getByText("Fragment runs: 1")).isVisible(WAIT_5_SEC_MAX);
      click(page, "Inside");
      assertThat(page.getByText("Fragment runs: 2")).isVisible(WAIT_1_SEC_MAX);
      click(page, "Inside");
      assertThat(page.getByText("Fragment runs: 3")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.getByText("App runs: 1")).isVisible(WAIT_1_SEC_MAX);
      click(page, "Outside");
      assertThat(page.getByText("App runs: 2")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.getByText("Fragment runs: 4")).isVisible(WAIT_1_SEC_MAX);
      click(page, "Inside");
      assertThat(page.getByText("Fragment runs: 5")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.getByText("App runs: 2")).isVisible(WAIT_1_SEC_MAX);
    });
  }

  @Test
  void aFragmentCanAskToRunTheWholeApp(TestInfo testInfo) {
    final JtRunnable app = () -> {
      Jt.text("Cart: " + Jt.sessionState().getInt("cart", 0)).use();
      final String name = Jt.textInput("Name").key("name").use();
      Jt.text("Name: " + name).use();
      Jt.fragment(() -> {
        if (Jt.button("Buy").use()) {
          count("cart");
          // the input is outside the fragment: its new value is used by the next run of the app
          Jt.setComponentState("name", "Client " + Jt.sessionState().getInt("cart"));
          Jt.rerun();
        }
      }).use();
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      assertThat(page.getByText("Cart: 0")).isVisible(WAIT_5_SEC_MAX);
      for (int i = 1; i <= 2; i++) {
        click(page, "Buy");
        assertThat(page.getByText("Cart: " + i)).isVisible(WAIT_1_SEC_MAX);
        assertThat(page.getByText("Name: Client " + i)).isVisible(WAIT_1_SEC_MAX);
        assertThat(page.locator("jt-text-input input")).hasValue("Client " + i);
      }
    });
  }

  @Test
  void anErrorInsideAFragmentIsShownInTheFragment(TestInfo testInfo) {
    final JtRunnable app = () -> {
      Jt.fragment(() -> {
        if (Jt.checkbox("Fail").use()) {
          throw new IllegalStateException("It failed");
        }
        Jt.text("It works").use();
      }).use();
      Jt.text("The rest of the app").use();
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      final Locator checkbox = page.locator("jt-checkbox .checkbox-visual");
      checkbox.click(new Locator.ClickOptions().setTimeout(5000));
      assertThat(page.locator("jt-fragment jt-callout")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.getByText("It works")).hasCount(0);
      assertThat(page.getByText("The rest of the app")).isVisible(WAIT_1_SEC_MAX);
      // the fragment can recover
      checkbox.click(WAIT_1_SEC_MAX_CLICK);
      assertThat(page.getByText("It works")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.locator("jt-callout")).hasCount(0);
    });
  }

  private static void pageWithFragment() {
    Jt.fragment(() -> {
      final String city = Jt.textInput("City").key("city").use();
      Jt.text("City: %s, saved: %s".formatted(city, Jt.componentsState().get("city"))).use();
    }).use();
  }

  @Test
  void fragmentsWorkInAppsWithSeveralPages(TestInfo testInfo) {
    final JtRunnable app = () -> {
      final JtPage currentPage = Jt.navigation(Jt.page("/first", FragmentE2ETest::pageWithFragment).title("First").home(),
                                               Jt.page("/second", () -> Jt.text("Page 2").use()).title("Second")).use();
      Jt.text("App runs: " + count("app")).use();
      currentPage.run();
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      final Locator city = page.locator("jt-text-input input");
      city.fill("Pune", new Locator.FillOptions().setTimeout(5000));
      city.press("Tab");
      assertThat(page.getByText("City: Pune, saved: Pune")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.getByText("App runs: 1")).isVisible(WAIT_1_SEC_MAX);

      page.locator("jt-navigation").getByText("Second").click(WAIT_1_SEC_MAX_CLICK);
      assertThat(page.getByText("Page 2")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.locator("jt-fragment")).hasCount(0);
      page.locator("jt-navigation").getByText("First").click(WAIT_1_SEC_MAX_CLICK);
      assertThat(page.getByText("City: Pune, saved: Pune")).isVisible(WAIT_1_SEC_MAX);
      city.fill("Delhi");
      city.press("Tab");
      assertThat(page.getByText("City: Delhi, saved: Delhi")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.getByText("App runs: 3")).isVisible(WAIT_1_SEC_MAX);
    });
  }

  @Test
  void fragmentsWorkInAnAppFile(TestInfo testInfo) {
    final @Language("java") String app = """
        import io.javelit.core.Jt;

        public class TestApp {
          record Item(String name) {}

          public static void main(String[] args) {
            Jt.text("App: " + Jt.sessionState().computeInt("app", (k, v) -> v == null ? 1 : v + 1)).use();
            Jt.fragment(() -> {
              var item = new Item(Jt.textInput("Item").use());
              Jt.text("Item: " + item.name()).use();
            }).use();
          }
        }
        """;

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      final Locator item = page.locator("jt-text-input input");
      item.fill("Tea", new Locator.FillOptions().setTimeout(20000));
      item.press("Tab");
      assertThat(page.getByText("Item: Tea")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.getByText("App: 1")).isVisible(WAIT_1_SEC_MAX);
    });
  }
}
