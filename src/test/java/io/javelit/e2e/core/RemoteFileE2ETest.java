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
package io.javelit.e2e.core;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.assertions.LocatorAssertions;
import io.javelit.cli.Cli;
import io.javelit.e2e.helpers.JavelitTestHelper;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static io.javelit.e2e.helpers.PlaywrightUtils.HEADLESS;
import static io.javelit.e2e.helpers.PortAllocator.getNextAvailablePort;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * End-to-end tests for running remote files via URL with the CLI.
 * NOTE: the classpath used by the command here is the test jvm classpath - this is not the behaviour when calling from the jar but this is ok to ignore for this test
 */
public class RemoteFileE2ETest {

  /**
   * Brewpane lists the files of a GitHub folder with the GitHub API, which limits the requests per IP address. The
   * machines that run the tests on GitHub share their addresses, so the limit can be reached before the test starts.
   * The CLI then stops, and would stop all the other tests too, because they run in the same process.
   */
  private static void assumeGitHubApiIsAvailable() throws Exception {
    try (final HttpClient client = HttpClient.newHttpClient()) {
      // this request does not count
      final HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.github.com/rate_limit")).build();
      final HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
      final long remaining = response.headers().firstValueAsLong("x-ratelimit-remaining").orElse(0);
      assumeTrue(remaining >= 10, "GitHub allows only " + remaining + " more requests from this address");
    }
  }

  @Test
  void testRunRemoteFileViaPlainTextUrl() {
    final int port = getNextAvailablePort();
    final String remoteUrl = "https://raw.githubusercontent.com/javelit/javelit/refs/heads/main/src/test/resources/RemoteUrlApp.java";

    // Execute javelit CLI in a separate thread
    final Thread cliThread = new Thread(() -> {
      // Use main method approach since subcommands are package-private
      String[] args = {"run", remoteUrl, "--port", String.valueOf(port), "--no-browser"};
      Cli.main(args);
    });
    cliThread.setDaemon(true);
    cliThread.start();

    JavelitTestHelper.waitForServerReady(port);

    // Verify with Playwright that the app is running
    try (final Playwright playwright = Playwright.create();
         final Browser browser = playwright.chromium().launch(HEADLESS);
         final Page page = browser.newPage()) {
      page.navigate("http://localhost:" + port, new Page.NavigateOptions().setTimeout(10000));

      // Verify the title from the remote app is visible
      final LocatorAssertions.IsVisibleOptions timeout = new LocatorAssertions.IsVisibleOptions().setTimeout(5000);
      assertThat(page.locator("h1:has-text('Hello World')")).isVisible(timeout);
    }
  }

  @Test
  void testRunRemoteFileViaGithubBlobUrl() {
    final int port = getNextAvailablePort();
    // also test without protocol
    final String remoteUrl = "https://github.com/javelit/javelit/blob/refs/heads/main/src/test/resources/RemoteUrlApp.java";

    // Execute javelit CLI in a separate thread
    final Thread cliThread = new Thread(() -> {
      // Use main method approach since subcommands are package-private
      String[] args = {"run", remoteUrl, "--port", String.valueOf(port), "--no-browser"};
      Cli.main(args);
    });
    cliThread.setDaemon(true);
    cliThread.start();

    JavelitTestHelper.waitForServerReady(port);

    // Verify with Playwright that the app is running
    try (final Playwright playwright = Playwright.create();
         final Browser browser = playwright.chromium().launch(HEADLESS);
         final Page page = browser.newPage()) {
      page.navigate("http://localhost:" + port, new Page.NavigateOptions().setTimeout(10000));

      // Verify the title from the remote app is visible
      final LocatorAssertions.IsVisibleOptions timeout = new LocatorAssertions.IsVisibleOptions().setTimeout(5000);
      assertThat(page.locator("h1:has-text('Hello World')")).isVisible(timeout);
    }
  }

  @Test
  void testRunRemoteGitHubFolder() throws Exception {
    assumeGitHubApiIsAvailable();
    final int port = getNextAvailablePort();
    final String remoteFolderUrl = "https://github.com/javelit/javelit/tree/main/src/test/resources/multipage-remote";

    // Execute javelit CLI in a separate thread
    final Thread cliThread = new Thread(() -> {
      // Use main method approach since subcommands are package-private
      String[] args = {"run", remoteFolderUrl, "--port", String.valueOf(port), "--no-browser"};
      Cli.main(args);
    });
    cliThread.setDaemon(true);
    cliThread.start();

    JavelitTestHelper.waitForServerReady(port);

    // Verify with Playwright that the app is running
    try (final Playwright playwright = Playwright.create();
         final Browser browser = playwright.chromium().launch(HEADLESS);
         final Page page = browser.newPage()) {
      page.navigate("http://localhost:" + port, new Page.NavigateOptions().setTimeout(10000));

      // Verify the multipage navigation is visible (checking for "Dashboard" link)
      final LocatorAssertions.IsVisibleOptions timeout = new LocatorAssertions.IsVisibleOptions().setTimeout(5000);
      assertThat(page.getByText("Users")).isVisible(timeout);
    }
  }

  @Test
  void testRunRemotePlainGitHubRepoUrl() throws Exception {
    assumeGitHubApiIsAvailable();
    final int port = getNextAvailablePort();
    final String repoUrl = "https://github.com/javelit/jeamlit-example-standalone-vanilla";

    // Execute javelit CLI in a separate thread
    final Thread cliThread = new Thread(() -> {
      // Use main method approach since subcommands are package-private
      String[] args = {"run", repoUrl, "--port", String.valueOf(port), "--no-browser"};
      Cli.main(args);
    });
    cliThread.setDaemon(true);
    cliThread.start();

    JavelitTestHelper.waitForServerReady(port);

    // Verify with Playwright that the app is running
    try (final Playwright playwright = Playwright.create();
         final Browser browser = playwright.chromium().launch(HEADLESS);
         final Page page = browser.newPage()) {
      page.navigate("http://localhost:" + port, new Page.NavigateOptions().setTimeout(10000));

      // Verify the app loaded (check for any visible content - adjust based on actual app)
      final LocatorAssertions.IsVisibleOptions timeout = new LocatorAssertions.IsVisibleOptions().setTimeout(5000);
      assertThat(page.locator("#app")).isVisible(timeout);
    }
  }

  @Test
  void testRunRemoteGitHubRepoRootWithTree() throws Exception {
    assumeGitHubApiIsAvailable();
    final int port = getNextAvailablePort();
    final String repoUrl = "https://github.com/javelit/jeamlit-example-standalone-vanilla/tree/main";

    // Execute javelit CLI in a separate thread
    final Thread cliThread = new Thread(() -> {
      // Use main method approach since subcommands are package-private
      String[] args = {"run", repoUrl, "--port", String.valueOf(port), "--no-browser"};
      Cli.main(args);
    });
    cliThread.setDaemon(true);
    cliThread.start();

    JavelitTestHelper.waitForServerReady(port);

    // Verify with Playwright that the app is running
    try (final Playwright playwright = Playwright.create();
         final Browser browser = playwright.chromium().launch(HEADLESS);
         final Page page = browser.newPage()) {
      page.navigate("http://localhost:" + port, new Page.NavigateOptions().setTimeout(10000));

      // Verify the app loaded (check for any visible content - adjust based on actual app)
      final LocatorAssertions.IsVisibleOptions timeout = new LocatorAssertions.IsVisibleOptions().setTimeout(5000);
      assertThat(page.locator("#app")).isVisible(timeout);
    }
  }
}
