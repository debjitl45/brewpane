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
package io.javelit.e2e.helpers;

import java.lang.reflect.Method;
import java.net.URI;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.function.Consumer;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.TimeoutError;
import com.microsoft.playwright.Tracing;
import com.microsoft.playwright.assertions.LocatorAssertions;
import io.javelit.core.JtRunnable;
import io.javelit.core.Server;
import io.undertow.Undertow;
import io.undertow.attribute.ExchangeAttributes;
import io.undertow.server.HttpHandler;
import io.undertow.server.handlers.PathHandler;
import io.undertow.server.handlers.proxy.LoadBalancingProxyClient;
import io.undertow.server.handlers.proxy.ProxyHandler;
import io.undertow.util.HttpString;
import jakarta.annotation.Nonnull;
import org.junit.jupiter.api.TestInfo;

public final class PlaywrightUtils {

  // The names below give the time that is enough on a fast computer. A slow one, such as a laptop on battery or a busy
  // CI machine, needs more. This does not make the tests slower: they continue as soon as the condition is true.
  private static final int ONE_SEC = 5_000;
  private static final int FIVE_SEC = 15_000;
  private static final int TEN_SEC = 30_000;

  public static final LocatorAssertions.IsVisibleOptions WAIT_1_SEC_MAX = new LocatorAssertions.IsVisibleOptions().setTimeout(ONE_SEC);
  public static final LocatorAssertions.IsVisibleOptions WAIT_5_SEC_MAX = new LocatorAssertions.IsVisibleOptions().setTimeout(FIVE_SEC);
  public static final LocatorAssertions.IsVisibleOptions WAIT_10_SEC_MAX = new LocatorAssertions.IsVisibleOptions().setTimeout(TEN_SEC);
  public static final LocatorAssertions.IsVisibleOptions WAIT_100_MS_MAX = new LocatorAssertions.IsVisibleOptions().setTimeout(
      100);
  public static final LocatorAssertions.IsVisibleOptions WAIT_50_MS_MAX = new LocatorAssertions.IsVisibleOptions().setTimeout(
      50);
  public static final LocatorAssertions.IsVisibleOptions WAIT_10_MS_MAX = new LocatorAssertions.IsVisibleOptions().setTimeout(
      10);

  public static final LocatorAssertions.HasTextOptions WAIT_1_SEC_MAX_TEXT = new LocatorAssertions.HasTextOptions().setTimeout(ONE_SEC);
  public static final LocatorAssertions.ContainsTextOptions WAIT_1_SEC_MAX_TEXT_C = new LocatorAssertions.ContainsTextOptions().setTimeout(ONE_SEC);
  public static final LocatorAssertions.HasAttributeOptions WAIT_1_SEC_MAX_ATTRIBUTE = new LocatorAssertions.HasAttributeOptions().setTimeout(ONE_SEC);
  public static final LocatorAssertions.IsHiddenOptions WAIT_1_SEC_MAX_HIDDEN = new LocatorAssertions.IsHiddenOptions().setTimeout(ONE_SEC);
  public static final LocatorAssertions.IsHiddenOptions WAIT_5_SEC_MAX_HIDDEN = new LocatorAssertions.IsHiddenOptions().setTimeout(FIVE_SEC);
  public static final LocatorAssertions.IsHiddenOptions WAIT_10_MS_MAX_HIDDEN = new LocatorAssertions.IsHiddenOptions().setTimeout(
      10);
  public static final LocatorAssertions.HasClassOptions WAIT_1_SEC_MAX_CLASS = new LocatorAssertions.HasClassOptions().setTimeout(ONE_SEC);
  public static final Locator.FillOptions WAIT_1_SEC_MAX_FILL = new Locator.FillOptions().setTimeout(ONE_SEC);
  public static final Locator.PressOptions WAIT_1_SEC_MAX_PRESS = new Locator.PressOptions().setTimeout(ONE_SEC);
  public static final LocatorAssertions.HasValueOptions WAIT_1_SEC_MAX_VALUE = new LocatorAssertions.HasValueOptions().setTimeout(ONE_SEC);

  public static final Locator.ClickOptions WAIT_1_SEC_MAX_CLICK = new Locator.ClickOptions().setTimeout(ONE_SEC);

  public static final LocatorAssertions.HasCountOptions WAIT_1_SEC_MAX_COUNT = new LocatorAssertions.HasCountOptions().setTimeout(ONE_SEC);

  public static final Page.GetByTextOptions EXACT_MATCH = new Page.GetByTextOptions().setExact(true);
  public static final String TEST_PROXY_PREFIX = "/test_proxy";

  // set this to true in dev to remove HEADLESS browser and add traces
  private static final boolean DEBUG = false;
  // The browser plays a sound of its own as the microphone: the tests do not need a real one, and do not record anybody.
  private static final List<String> FAKE_MICROPHONE = List.of("--use-fake-device-for-media-stream",
                                                              "--use-fake-ui-for-media-stream");
  public static final BrowserType.LaunchOptions HEADLESS = new BrowserType.LaunchOptions().setHeadless(!DEBUG)
                                                                                          .setArgs(FAKE_MICROPHONE);
  public static final BrowserType.LaunchOptions NOT_HEADLESS = new BrowserType.LaunchOptions().setHeadless(false)
                                                                                              .setArgs(FAKE_MICROPHONE);

  public static void runInBrowser(final @Nonnull TestInfo testInfo,
                                  final @Nonnull Path appFile,
                                  final @Nonnull Consumer<Page> run) {
    runInBrowser(testInfo, appFile, true, false, run);
  }

  public static void runInBrowser(final @Nonnull TestInfo testInfo,
                                  final @Nonnull Path appFile,
                                  final boolean headless,
                                  final boolean proxied,
                                  final @Nonnull Consumer<Page> run) {
    Server server = null;
    BrowserContext context = null;
    Undertow proxyServer = null;
    try (final Playwright playwright = Playwright.create();
         final Browser browser = playwright.chromium().launch(headless ? HEADLESS : NOT_HEADLESS);
         final Page page = browser.newPage()) {
      if (DEBUG) {
        // Enable tracing for screenshots and snapshots
        context = browser.newContext();
        context.tracing().start(new Tracing.StartOptions().setScreenshots(true).setSnapshots(true));
      }

      server = JavelitTestHelper.startServer(appFile);
      final String url;
      if (proxied) {
        final int proxyPort = PortAllocator.getNextAvailablePort();
        proxyServer = startProxy(proxyPort, server.port, true);
        url = "http://localhost:" + proxyPort + TEST_PROXY_PREFIX;
      } else {
        url = "http://localhost:" + server.port;
      }
      page.navigate(url);
      waitForFirstCompilation(page);
      run.accept(page);
    } finally {
      if (context != null) {
        try {
          final String testMethodName = testInfo.getTestMethod().map(Method::getName).orElse("unknown");
          final String sanitizedTestName = testMethodName.replaceAll("[^a-zA-Z0-9._-]", "_");
          context
              .tracing()
              .stop(new Tracing.StopOptions().setPath(Paths.get("target/playwright-traces/trace-" + sanitizedTestName + ".zip")));
        } catch (Exception e) {
          // Ignore trace save errors
        }
        context.close();
      }
      if (proxyServer != null) {
        proxyServer.stop();
      }
      JavelitTestHelper.stopServer(server);
      JavelitTestHelper.cleanupTempDir(appFile.getParent());
    }
  }

  /**
   * An app that is a file is compiled when the server starts. Waits until the page shows the app, or an error.
   */
  private static void waitForFirstCompilation(final @Nonnull Page page) {
    try {
      page.waitForFunction("""
          () => !document.querySelector('.loading-text') || document.getElementById('other-error-modal')?.show
          """, null, new Page.WaitForFunctionOptions().setTimeout(30_000));
    } catch (TimeoutError e) {
      // continue: the test fails on its first check, with a message that says what is missing in the page
    }
  }

  public static void runInBrowser(final @Nonnull TestInfo testInfo,
                                  final @Nonnull String app,
                                  final @Nonnull Consumer<Page> run) {
    runInBrowser(testInfo, app, true, false, run);
  }

  public static void runInBrowser(final @Nonnull TestInfo testInfo,
                                  final @Nonnull String app,
                                  final boolean headless,
                                  final boolean proxied,
                                  final @Nonnull Consumer<Page> run) {
    final Path appFile = JavelitTestHelper.writeTestApp(app);
    runInBrowser(testInfo, appFile, headless, proxied, run);
  }

  // run an embedded javelit server
  // uses Class run - will be removed, use JtRunnable instead
  @Deprecated
  public static void runInBrowser(final @Nonnull TestInfo testInfo,
                                  final @Nonnull Class<?> appClass,
                                  final @Nonnull Consumer<Page> run) {
    Server server = null;
    BrowserContext context = null;
    try (final Playwright playwright = Playwright.create();
         final Browser browser = playwright.chromium().launch(HEADLESS);
         final Page page = browser.newPage()) {
      if (DEBUG) {
        // Enable tracing for screenshots and snapshots
        context = browser.newContext();
        context.tracing().start(new Tracing.StartOptions().setScreenshots(true).setSnapshots(true));
      }
      server = JavelitTestHelper.startEmbeddedServer(appClass);
      page.navigate("http://localhost:" + server.port);
      run.accept(page);
    } finally {
      if (context != null) {
        try {
          final String testMethodName = testInfo.getTestMethod().map(Method::getName).orElse("unknown");
          final String sanitizedTestName = testMethodName.replaceAll("[^a-zA-Z0-9._-]", "_");
          context
              .tracing()
              .stop(new Tracing.StopOptions().setPath(Paths.get("target/playwright-traces/trace-" + sanitizedTestName + ".zip")));
        } catch (Exception e) {
          // Ignore trace save errors
        }
        context.close();
      }
      JavelitTestHelper.stopServer(server);
    }
  }

  public static void runInBrowser(final @Nonnull TestInfo testInfo,
                                  final @Nonnull JtRunnable appMethod,
                                  final @Nonnull Consumer<Page> run) {
    runInBrowser(testInfo, appMethod, true, false, run);
  }

  public static void runInBrowser(final @Nonnull TestInfo testInfo,
                                  final @Nonnull JtRunnable appMethod,
                                  final boolean headless,
                                  final boolean proxied,
                                  final @Nonnull Consumer<Page> run) {
    Server server = null;
    BrowserContext context = null;
    Undertow proxyServer = null;
    try (final Playwright playwright = Playwright.create();
         final Browser browser = playwright.chromium().launch(headless ? HEADLESS : NOT_HEADLESS);
         final Page page = browser.newPage()) {
      if (DEBUG) {
        // Enable tracing for screenshots and snapshots
        context = browser.newContext();
        context.tracing().start(new Tracing.StartOptions().setScreenshots(true).setSnapshots(true));
      }
      server = JavelitTestHelper.startEmbeddedServer(appMethod);
      final String url;
      if (proxied) {
        final int proxyPort = PortAllocator.getNextAvailablePort();
        proxyServer = startProxy(proxyPort, server.port, true);
        url = "http://localhost:" + proxyPort + TEST_PROXY_PREFIX;
      } else {
        url = "http://localhost:" + server.port;
      }
      page.navigate(url);
      run.accept(page);
    } finally {
      if (context != null) {
        try {
          final String testMethodName = testInfo.getTestMethod().map(Method::getName).orElse("unknown");
          final String sanitizedTestName = testMethodName.replaceAll("[^a-zA-Z0-9._-]", "_");
          context
              .tracing()
              .stop(new Tracing.StopOptions().setPath(Paths.get("target/playwright-traces/trace-" + sanitizedTestName + ".zip")));
        } catch (Exception e) {
          // Ignore trace save errors
        }
        context.close();
      }
      if (proxyServer != null) {
        proxyServer.stop();
      }
      JavelitTestHelper.stopServer(server);
    }
  }

  // claude code generated - not reviewed
  public static Undertow startProxy(final int proxyPort, final int backendPort, final boolean setForwardedPrefix) {
    try {
      final URI backend = new URI("http://localhost:" + backendPort);

      final LoadBalancingProxyClient client = new LoadBalancingProxyClient().addHost(backend);

      final HttpHandler handler = exchange -> {
        final String originalPath = exchange.getRequestPath();

        // Strip prefix from requestPath
        String newPath = originalPath.substring(PlaywrightUtils.TEST_PROXY_PREFIX.length());
        if (newPath.isEmpty()) {
          newPath = "/";
        }

        // Update all path fields to maintain consistent exchange state
        exchange.setRequestPath(newPath);
        exchange.setRelativePath(newPath);
        // exchange.setRequestURI(newPath + (query == null || query.isEmpty() ? "" : "?" + query));
        exchange.setRequestURI(newPath);

        var ph = ProxyHandler
            .builder()
            .setProxyClient(client)
            .setMaxRequestTime(30000);
        if (setForwardedPrefix) {
          ph.addRequestHeader(new HttpString("X-Forwarded-Prefix"),
                              ExchangeAttributes.constant(PlaywrightUtils.TEST_PROXY_PREFIX));
        }
        ph.build().handleRequest(exchange);
      };

      final PathHandler root = new PathHandler().addPrefixPath(PlaywrightUtils.TEST_PROXY_PREFIX, handler);

      final Undertow proxyServer = Undertow.builder().addHttpListener(proxyPort, "0.0.0.0").setHandler(root).build();

      proxyServer.start();
      return proxyServer;
    } catch (Exception e) {
      throw new RuntimeException("Failed to start proxy server", e);
    }
  }

  private PlaywrightUtils() {
  }
}
