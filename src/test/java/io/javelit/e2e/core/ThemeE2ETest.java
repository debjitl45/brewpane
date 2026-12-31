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

import java.nio.file.Files;
import java.nio.file.Path;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.ColorScheme;
import io.javelit.core.Jt;
import io.javelit.core.JtRunnable;
import io.javelit.core.Server;
import io.javelit.e2e.helpers.JavelitTestHelper;
import io.javelit.e2e.helpers.PlaywrightUtils;
import io.javelit.e2e.helpers.PortAllocator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.io.TempDir;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static io.javelit.e2e.helpers.PlaywrightUtils.EXACT_MATCH;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_1_SEC_MAX_CLICK;
import static io.javelit.e2e.helpers.PlaywrightUtils.WAIT_5_SEC_MAX;

/**
 * End-to-end tests for the theme setting. See DarkThemeTest for the colors.
 */
public class ThemeE2ETest {

  private static final String WHITE = "rgb(255, 255, 255)";
  private static final String DARK_GRAY = "rgb(30, 30, 30)";

  private static final JtRunnable APP = () -> {
    Jt.text("Hello").use();
    Jt.code("int a = 1;").use();
    Jt.numberInput("Age").use();
  };

  private static void chooseTheme(final Page page, final String name) {
    page.locator(".menu-button").click(WAIT_1_SEC_MAX_CLICK);
    page.locator("#toolbar-menu").getByText("Settings", new Locator.GetByTextOptions().setExact(true)).click(WAIT_1_SEC_MAX_CLICK);
    page.getByLabel("Theme").selectOption(name);
  }

  private static void assertBackground(final Page page, final String color) {
    assertThat(page.locator("body")).hasCSS("background-color", color);
  }

  @Test
  void theThemeIsAppliedAndRemembered(TestInfo testInfo) {
    PlaywrightUtils.runInBrowser(testInfo, APP, page -> {
      assertThat(page.getByText("Hello")).isVisible(WAIT_5_SEC_MAX);
      assertBackground(page, WHITE);

      chooseTheme(page, "Dark");
      assertBackground(page, DARK_GRAY);
      // components that had fixed colors
      assertThat(page.locator("jt-code .code-container, jt-internal-code .code-container").first())
          .hasCSS("background-color", "rgb(42, 42, 42)");
      assertThat(page.locator("jt-number-input .input-wrapper")).hasCSS("background-color", "rgb(42, 42, 42)");

      page.reload();
      assertThat(page.getByText("Hello")).isVisible(WAIT_5_SEC_MAX);
      assertBackground(page, DARK_GRAY);

      chooseTheme(page, "Light");
      assertBackground(page, WHITE);
    });
  }

  @Test
  void theThemeCanFollowTheSystem(TestInfo testInfo) {
    PlaywrightUtils.runInBrowser(testInfo, APP, page -> {
      page.emulateMedia(new Page.EmulateMediaOptions().setColorScheme(ColorScheme.DARK));
      assertThat(page.getByText("Hello")).isVisible(WAIT_5_SEC_MAX);
      // nothing changes for the apps that exist: the system is only followed if the user asks for it
      assertBackground(page, WHITE);

      chooseTheme(page, "Use system setting");
      assertBackground(page, DARK_GRAY);
      page.emulateMedia(new Page.EmulateMediaOptions().setColorScheme(ColorScheme.LIGHT));
      assertBackground(page, WHITE);
      page.emulateMedia(new Page.EmulateMediaOptions().setColorScheme(ColorScheme.DARK));
      assertBackground(page, DARK_GRAY);
    });
  }

  @Test
  void settingsSavedBeforeTheThemeExistedStillWork(TestInfo testInfo) {
    PlaywrightUtils.runInBrowser(testInfo, APP, page -> {
      page.evaluate("localStorage.setItem('javelit-settings', '{\"appearance\":{\"wideMode\":true}}')");
      page.reload();
      assertThat(page.getByText("Hello")).isVisible(WAIT_5_SEC_MAX);
      assertBackground(page, WHITE);

      chooseTheme(page, "Dark");
      assertBackground(page, DARK_GRAY);
      assertThat(page.locator(".main-layout")).hasCSS("max-width", "none");
    });
  }

  @Test
  void chartsFollowTheTheme(TestInfo testInfo) {
    final JtRunnable app = () -> Jt.echarts("""
        {"xAxis": {"type": "category", "data": ["a", "b"]}, "yAxis": {}, "series": [{"type": "bar", "data": [1, 2]}]}
        """).use();

    PlaywrightUtils.runInBrowser(testInfo, app, page -> {
      assertThat(page.locator("jt-echarts canvas")).isVisible(WAIT_5_SEC_MAX);
      final String usesDarkColors = "document.querySelector('jt-echarts').chart.getOption().darkMode === true";
      page.waitForFunction("!(" + usesDarkColors + ")");
      chooseTheme(page, "Dark");
      page.waitForFunction(usesDarkColors);
      chooseThemeAgain(page, "Light");
      page.waitForFunction("!(" + usesDarkColors + ")");
      assertThat(page.locator("jt-echarts canvas")).hasCount(1);
    });
  }

  // the settings panel is still open
  private static void chooseThemeAgain(final Page page, final String name) {
    page.getByLabel("Theme").selectOption(name);
  }

  @Test
  void theColorsOfTheAppAreKeptInTheDarkTheme(@TempDir Path dir) throws Exception {
    final Path headers = dir.resolve("headers.html");
    Files.writeString(headers, "<style>:root { --jt-theme-color: rgb(0, 0, 200); }</style>");
    final Server server = JavelitTestHelper.startServer(
        Server.builder(() -> Jt.button("Save").type("primary").use(), PortAllocator.getNextAvailablePort())
              .headersFile(headers.toString())
              .build());
    try (var playwright = com.microsoft.playwright.Playwright.create();
         var browser = playwright.chromium().launch(PlaywrightUtils.HEADLESS);
         var page = browser.newPage()) {
      page.navigate("http://localhost:" + server.port);
      assertThat(page.getByText("Save", EXACT_MATCH)).isVisible(WAIT_5_SEC_MAX);
      chooseTheme(page, "Dark");
      assertBackground(page, DARK_GRAY);
      assertThat(page.locator("jt-button button")).hasCSS("background-color", "rgb(0, 0, 200)");
    } finally {
      JavelitTestHelper.stopServer(server);
    }
  }
}
