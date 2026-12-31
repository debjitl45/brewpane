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
package io.javelit.e2e.core;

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
import static io.javelit.e2e.helpers.PlaywrightUtils.EXACT_MATCH;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX_CLICK;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_5_SEC_MAX;

/**
 * Checks that the elements that did not change stay as they are in the page. See PageUpdateTest for the same without a
 * browser.
 */
public class PageUpdateE2ETest {

  record Row(String name, int value) {
  }

  private static void count() {
    if (Jt.button("Add").use()) {
      Jt.sessionState().computeInt("count", (k, v) -> v == null ? 1 : v + 1);
    }
    Jt.text("Count: " + Jt.sessionState().getInt("count", 0)).use();
  }

  /** Puts a mark on the element. The mark is lost if the element is replaced by a new one, even if it looks the same. */
  private static void mark(final Page page, final String selector) {
    page.locator(selector).evaluate("el => { el.mark = true; }");
  }

  private static void assertStillThere(final Page page, final String selector) {
    org.junit.jupiter.api.Assertions.assertEquals(true, page.locator(selector).evaluate("el => el.mark === true"));
  }

  @Test
  void anUnchangedTableIsNotReplacedIfSomethingAboveChanged(TestInfo testInfo) {
    final JtRunnable app = () -> {
      count();
      if (Jt.sessionState().getInt("count", 0) == 2) {
        Jt.warning("Two").use();
      }
      Jt.table(List.of(new Row("a", 1), new Row("b", 2))).use();
      Jt.text("End").use(Jt.columns(2).use().col(1));
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      assertThat(page.getByText("Count: 0")).isVisible(WAIT_5_SEC_MAX);
      mark(page, "jt-table");
      mark(page, "jt-columns");
      for (int i = 1; i <= 3; i++) {
        page.getByText("Add", EXACT_MATCH).click(WAIT_1_SEC_MAX_CLICK);
        assertThat(page.getByText("Count: " + i)).isVisible(WAIT_1_SEC_MAX);
        assertThat(page.locator("jt-callout")).hasCount(i == 2 ? 1 : 0);
        assertThat(page.getByText(java.util.regex.Pattern.compile("Count: .*"))).hasCount(1);
        assertStillThere(page, "jt-table");
        assertStillThere(page, "jt-columns");
      }
      // the order is still correct
      final Object order = page.evaluate(
          "[...document.getElementById('main-container').children].map(e => e.tagName.toLowerCase()).join(' ')");
      org.junit.jupiter.api.Assertions.assertEquals("jt-button jt-text jt-table jt-columns", order);
    });
  }

  @Test
  void whatTheUserIsDoingIsNotLost(TestInfo testInfo) {
    final JtRunnable app = () -> {
      count();
      final JtContainer more = Jt.expander("More").use();
      Jt.text("Hidden text").use(more);
      Jt.textInput("Name").use();
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      final Locator name = page.locator("jt-text-input input");
      page.getByText("More", EXACT_MATCH).click(new Locator.ClickOptions().setTimeout(5000));
      assertThat(page.getByText("Hidden text")).isVisible(WAIT_1_SEC_MAX);
      // the user is typing: the app does not know this value yet
      name.pressSequentially("Ad");
      // the app runs because of something else
      page.locator("jt-button button").evaluate("b => b.click()");
      assertThat(page.getByText("Count: 1")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.getByText("Hidden text")).isVisible(WAIT_1_SEC_MAX);
      assertThat(name).isFocused();
      page.keyboard().type("a");
      assertThat(name).hasValue("Ada");
    });
  }

  @Test
  void theNextInputKeepsTheFocusWhenThePreviousOneIsSaved(TestInfo testInfo) {
    final JtRunnable app = () -> {
      final String first = Jt.textInput("First").use();
      final String second = Jt.textInput("Second").use();
      Jt.text("Saved: %s %s".formatted(first, second)).use();
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      final Locator inputs = page.locator("jt-text-input input");
      inputs.first().click(new Locator.ClickOptions().setTimeout(5000));
      page.keyboard().type("Ada");
      page.keyboard().press("Tab");
      assertThat(page.getByText("Saved: Ada")).isVisible(WAIT_1_SEC_MAX);
      page.keyboard().type("Lovelace");
      page.keyboard().press("Tab");
      assertThat(page.getByText("Saved: Ada Lovelace")).isVisible(WAIT_1_SEC_MAX);
    });
  }

  @Test
  void oldElementsFadeDuringALongRun(TestInfo testInfo) {
    final JtRunnable app = () -> {
      count();
      final int count = Jt.sessionState().getInt("count", 0);
      final JtContainer box = Jt.container().border(true).use();
      Jt.text("In the box").use(box);
      if (count > 0) {
        Thread.sleep(2500);
      }
      Jt.text("Slow: " + count).use(box);
      Jt.text("Last").use();
    };

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      assertThat(page.getByText("Slow: 0")).isVisible(WAIT_5_SEC_MAX);
      page.getByText("Add", EXACT_MATCH).click(WAIT_1_SEC_MAX_CLICK);
      assertThat(page.getByText("Count: 1")).isVisible(WAIT_1_SEC_MAX);
      // the old values stay in the page, but they fade
      assertThat(page.getByText("Slow: 0")).isVisible(WAIT_1_SEC_MAX);
      assertThat(page.locator("jt-text[data-outdated]")).hasCount(2);
      assertThat(page.locator("jt-text[data-outdated]").first()).hasCSS("opacity", "0.33");
      assertThat(page.locator("jt-container[data-outdated]")).hasCount(0);
      // then they are replaced
      assertThat(page.getByText("Slow: 1")).isVisible(WAIT_5_SEC_MAX);
      assertThat(page.locator("[data-outdated]")).hasCount(0);
      assertThat(page.getByText("Slow: 0")).hasCount(0);
      assertThat(page.getByText("Last", EXACT_MATCH)).isVisible(WAIT_1_SEC_MAX);
    });
  }
}
