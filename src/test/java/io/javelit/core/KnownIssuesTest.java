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
package io.javelit.core;

import java.lang.reflect.Field;
import java.net.InetAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javelit.e2e.helpers.JavelitTestHelper;
import io.javelit.e2e.helpers.PortAllocator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression tests for issues that were found by reading the code. Each test describes how Javelit should behave.
 * The tests talk to a real server over HTTP and WebSocket, so they need no browser.
 */
@Execution(ExecutionMode.SAME_THREAD)
@Timeout(value = 60, unit = TimeUnit.SECONDS)
class KnownIssuesTest {

  private static final ObjectMapper JSON = new ObjectMapper();
  private static final AtomicInteger ORDERS = new AtomicInteger();
  private static final AtomicInteger CACHE_MISSES = new AtomicInteger();

  @Test
  void widgetWithCapturingCallbackKeepsItsValue() throws Exception {
    final JtRunnable app = () -> {
      final long userId = System.nanoTime(); // captured below, so Java creates a new lambda object on every run
      final String name = Jt.textInput("Name").key("name").onChange(v -> assertThat(userId).isPositive()).use();
      Jt.text("name=" + name).use();
    };
    try (final TestApp server = new TestApp(app); final Tab tab = server.open("127.0.0.1")) {
      final String keyBefore = tab.key("jt-text-input");
      tab.update("jt-text-input", "\"Asha\"");
      assertThat(tab.key("jt-text-input")).as("identity of the text box after a rerun").isEqualTo(keyBefore);
      assertThat(tab.html()).contains("name=Asha");
    }
  }

  @Test
  void widgetWithSimpleCallbackKeepsItsValue() throws Exception {
    // the control for the test above: this lambda captures nothing, so Java reuses one object
    final JtRunnable app = () -> {
      final String name = Jt.textInput("Name").onChange(v -> assertThat(v).isNotNull()).use();
      Jt.text("name=" + name).use();
    };
    try (final TestApp server = new TestApp(app); final Tab tab = server.open("127.0.0.1")) {
      tab.update("jt-text-input", "\"Asha\"");
      assertThat(tab.html()).contains("name=Asha");
    }
  }

  @Test
  void sameLabelWithDifferentCallbacksIsAllowed() throws Exception {
    final JtRunnable app = () -> {
      Jt.button("Delete").onClick(v -> ORDERS.set(1)).use();
      Jt.button("Delete").onClick(v -> ORDERS.set(2)).use();
      Jt.text("page complete").use();
    };
    try (final TestApp server = new TestApp(app); final Tab tab = server.open("127.0.0.1")) {
      assertThat(tab.html()).contains("page complete");
    }
  }

  @Test
  void callbackRunsOncePerClick() throws Exception {
    ORDERS.set(0);
    // the counter is static so that the lambda captures nothing and the button keeps its identity
    try (final TestApp server = new TestApp(() -> Jt.button("Buy").onClick(v -> ORDERS.incrementAndGet()).use());
         final Tab tab = server.open("127.0.0.1")) {
      tab.update("jt-button", "true");
      assertThat(ORDERS).hasValue(1);
      tab.send("{\"type\":\"reload\"}"); // what the page sends when the user picks "Rerun" in the menu
      assertThat(ORDERS).as("orders after one click and one rerun").hasValue(1);
    }
  }

  @Test
  void callbackRunsOnceWhenTheAppReruns() throws Exception {
    ORDERS.set(0);
    final JtRunnable app = () -> {
      if (Jt.button("Buy").onClick(v -> ORDERS.incrementAndGet()).use()) {
        Jt.rerun();
      }
    };
    try (final TestApp server = new TestApp(app); final Tab tab = server.open("127.0.0.1")) {
      tab.update("jt-button", "true");
      assertThat(ORDERS).as("orders after one click").hasValue(1);
    }
  }

  @Test
  void componentsStateSupportsEmptyWidgets() throws Exception {
    final JtRunnable app = () -> {
      Jt.dateInput("Start").key("start").value(null).use();
      Jt.text("widgets=" + Jt.componentsState().size()).use();
    };
    try (final TestApp server = new TestApp(app); final Tab tab = server.open("127.0.0.1")) {
      assertThat(tab.html()).contains("widgets=1");
    }
  }

  @Test
  void errorsAreShownToTheDeveloper() throws Exception {
    final JtRunnable app = () -> {
      throw new AssertionError("a library was not initialised");
    };
    try (final TestApp server = new TestApp(app); final Tab tab = server.open("127.0.0.1")) {
      // the details of an error are sent after the end of the run
      waitUntil(() -> tab.html().contains("a library was not initialised"), 10);
      assertThat(tab.html()).contains("a library was not initialised");
    }
  }

  /** The control for the test above: in file mode the same error is wrapped in an exception on the way. */
  @Test
  void errorsAreShownWhenRunningFromAFile() throws Exception {
    final Path file = JavelitTestHelper.writeTestApp("""
        public class TestApp {
          public static void main(String[] args) {
            throw new AssertionError("a library was not initialised");
          }
        }
        """);
    final Server fromFile = Server.builder(file, PortAllocator.getNextAvailablePort()).host("127.0.0.1")
                                  .buildSystem(BuildSystem.RUNTIME).build();
    try (final TestApp server = new TestApp(fromFile); final Tab tab = server.open("127.0.0.1")) {
      // the details of an error are sent after the end of the run
      waitUntil(() -> tab.html().contains("a library was not initialised"), 10);
      assertThat(tab.html()).contains("a library was not initialised");
    } finally {
      JavelitTestHelper.cleanupTempDir(file.getParent());
    }
  }

  private static void noteAndForm() {
    Jt.cache().computeIfAbsentInt("KnownIssuesTest.rate", k -> CACHE_MISSES.incrementAndGet());
    final String note = Jt.textArea("Note").use();
    final JtContainer form = Jt.form().key("form").use();
    final String name = Jt.textInput("Name").value("nobody").use(form);
    final boolean sent = Jt.formSubmitButton("Send").use(form);
    Jt.text("note=%s, sent=%s".formatted(note, sent ? name : "nothing")).use();
  }

  @Test
  void clearingTheCacheKeepsWhatOtherVisitorsTyped() throws Exception {
    try (final TestApp server = new TestApp(KnownIssuesTest::noteAndForm);
         final Tab visitor = server.open("127.0.0.1");
         final Tab developer = server.open("127.0.0.1")) {
      // the name waits in the form. The note comes after it, so once the note is there, the server has both.
      visitor.sendAsync(visitor.updateMessage("jt-text-input", "\"Asha\""));
      visitor.update("jt-text-area", "\"hello\"");

      final int missesBefore = CACHE_MISSES.get();
      developer.send("{\"type\":\"clear_cache\"}");
      assertThat(CACHE_MISSES).as("the cache is cleared").hasValueGreaterThan(missesBefore);

      visitor.update("jt-form-submit-button", "true");
      assertThat(visitor.html()).contains("note=hello, sent=Asha").doesNotContain("sent=nobody");
      assertThat(visitor.messages).noneMatch(m -> m.path("type").asText().equals("modal_error"));
    }
  }

  @Test
  void clearingTheCacheResetsThePageOfTheDeveloper() throws Exception {
    try (final TestApp server = new TestApp(KnownIssuesTest::noteAndForm); final Tab developer = server.open("127.0.0.1")) {
      developer.sendAsync(developer.updateMessage("jt-text-input", "\"Asha\""));
      developer.update("jt-text-area", "\"hello\"");
      final String submit = developer.updateMessage("jt-form-submit-button", "true");

      developer.messages.clear();
      developer.send("{\"type\":\"clear_cache\"}");
      // the name was not submitted yet, but the browser shows it: the box must be sent again, to show what the server has
      assertThat(developer.html()).contains("note=, sent=nothing", "value=\"nobody\"");
      developer.send(submit);
      assertThat(developer.html()).contains("note=, sent=nobody");
    }
  }

  @Test
  void clearingAPageKeepsPagesBelowIt() throws Exception {
    // the text box needs a key: Javelit forgets widgets without a key as soon as they are not on the page
    final JtRunnable app = () -> Jt.navigation(
        Jt.page("/shop", () -> Jt.text("shop page").use()).home().noPersistWhenLeft(),
        Jt.page("/shop/cart", () -> Jt.text("coupon=" + Jt.textInput("Coupon").key("coupon").use()).use())).use().run();
    try (final TestApp server = new TestApp(app); final Tab tab = server.open("127.0.0.1")) {
      tab.send("{\"type\":\"path_update\",\"path\":\"/shop/cart\",\"queryParameters\":{}}");
      tab.update("jt-text-input", "\"SAVE10\"");
      assertThat(tab.html()).contains("coupon=SAVE10");
      tab.send("{\"type\":\"path_update\",\"path\":\"/shop\",\"queryParameters\":{}}");
      tab.messages.clear();
      tab.send("{\"type\":\"path_update\",\"path\":\"/shop/cart\",\"queryParameters\":{}}");
      assertThat(tab.html()).as("cart page after visiting /shop, the only page set to be cleared")
                            .contains("coupon=SAVE10");
    }
  }

  @Test
  void endlessRerunIsStopped() throws Exception {
    final AtomicInteger runs = new AtomicInteger();
    final JtRunnable app = () -> {
      runs.incrementAndGet();
      Jt.rerun();
    };
    try (final TestApp server = new TestApp(app); final Tab tab = server.open("127.0.0.1")) {
      Thread.sleep(3000);
      System.out.printf("ENDLESS_RERUN stopped after %d runs, text shown to the user: '%s'%n",
                        runs.get(), tab.html().strip());
      assertThat(runs.get()).as("runs before the app was stopped").isLessThan(1000);
      assertThat(tab.html()).as("message shown to the user").contains("rerun");
    }
  }

  @Test
  void regularRerunsAreNotStopped() throws Exception {
    final AtomicInteger runs = new AtomicInteger();
    final JtRunnable app = () -> {
      Jt.text("refresh " + runs.incrementAndGet()).use();
      if (runs.get() < 100) {
        Thread.sleep(15); // about 60 refreshes per second
        Jt.rerun();
      }
    };
    try (final TestApp server = new TestApp(app); final Tab tab = server.open("127.0.0.1")) {
      waitUntil(() -> tab.html().contains("refresh 100"), 20);
      assertThat(tab.html()).contains("refresh 100").doesNotContain("kept asking for a rerun");
    }
  }

  @Test
  void uploadsDoNotRunTheAppTwiceAtOnce() throws Exception {
    final AtomicInteger running = new AtomicInteger();
    final AtomicInteger mostAtOnce = new AtomicInteger();
    final Set<String> threads = ConcurrentHashMap.newKeySet();
    final JtRunnable app = () -> {
      threads.add(Thread.currentThread().getName().replaceAll("[0-9a-f-]{36}", "<session>"));
      mostAtOnce.accumulateAndGet(running.incrementAndGet(), Math::max);
      try {
        final List<JtUploadedFile> files = Jt.fileUploader("Files").use();
        if (files != null && !files.isEmpty()) {
          Jt.text("received=" + new String(files.getFirst().content(), StandardCharsets.UTF_8)).use();
        }
        Thread.sleep(700);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      } finally {
        running.decrementAndGet();
      }
    };
    try (final TestApp server = new TestApp(app); final Tab tab = server.open("127.0.0.1")) {
      final String key = tab.key("jt-file-uploader");
      tab.sendAsync("{\"type\":\"reload\"}");
      Thread.sleep(200);
      final HttpResponse<String> response = tab.upload(key, "hello.txt", "hello");
      assertThat(response.statusCode()).isEqualTo(200);
      waitUntil(() -> tab.html().contains("received=hello"), 10);
      assertThat(tab.html()).contains("received=hello");
      assertThat(mostAtOnce.get()).as("runs at the same time for one tab, on threads %s", threads).isEqualTo(1);
    }
  }

  @Test
  void lostConnectionStartsTheExpiryTimer() throws Exception {
    try (final TestApp server = new TestApp(() -> Jt.text("hi").use()); final Tab tab = server.open("127.0.0.1")) {
      tab.socket.abort(); // laptop closed or network lost: TCP ends without a WebSocket close message
      waitUntil(() -> server.disconnectTime(tab.sessionId) != null, 5);
      assertThat(server.disconnectTime(tab.sessionId)).as("disconnect time of the lost session").isNotNull();
    }
  }

  @Test
  void stopEndsSessionThreads() throws Exception {
    final String sessionId;
    try (final TestApp server = new TestApp(() -> Jt.text("hi").use()); final Tab tab = server.open("127.0.0.1")) {
      sessionId = tab.sessionId;
      server.server.stop();
      Thread.sleep(500);
    }
    assertThat(Thread.getAllStackTraces().keySet().stream().map(Thread::getName).filter(n -> n.contains(sessionId)))
        .as("threads left after stop()").isEmpty();
  }

  @Test
  void visitorsDoNotSeeStackTraces() throws Exception {
    final JtRunnable app = () -> {
      throw new IllegalStateException("cannot reach the database");
    };
    // 127.0.0.2 is this machine too, but Javelit only treats 127.0.0.1 and ::1 as the developer
    try (final TestApp server = new TestApp(app); final Tab tab = server.open("127.0.0.2")) {
      assertThat(StateManager.isDeveloperSession(tab.sessionId)).isFalse();
      assertThat(tab.html()).contains("Something went wrong")
                            .doesNotContain("KnownIssuesTest.java", "cannot reach the database");
    }
  }

  @Test
  void developersSeeStackTraces() throws Exception {
    final JtRunnable app = () -> {
      throw new IllegalStateException("cannot reach the database");
    };
    try (final TestApp server = new TestApp(app); final Tab tab = server.open("127.0.0.1")) {
      assertThat(StateManager.isDeveloperSession(tab.sessionId)).isTrue();
      assertThat(tab.html()).contains("KnownIssuesTest.java", "cannot reach the database");
    }
  }

  @Test
  void devModeCanBeTurnedOff() throws Exception {
    final Server withoutDevMode = Server.builder(() -> Jt.text("hi").use(), PortAllocator.getNextAvailablePort())
                                        .host("127.0.0.1").devMode(false).build();
    try (final TestApp server = new TestApp(withoutDevMode); final Tab tab = server.open("127.0.0.1")) {
      assertThat(StateManager.isDeveloperSession(tab.sessionId)).isFalse();
    }
  }

  @Test
  void visitorsBehindALocalProxyAreNotDevelopers() throws Exception {
    try (final TestApp server = new TestApp(() -> Jt.text("hi").use());
         final Tab tab = server.open("127.0.0.1", "X-Forwarded-For", "203.0.113.9")) {
      assertThat(StateManager.isDeveloperSession(tab.sessionId)).isFalse();
    }
  }

  @Test
  void oembedReturnsValidJson() throws Exception {
    try (final TestApp server = new TestApp(() -> Jt.text("hi").use())) {
      final String body = server.get("/_/oembed?url=" + encode("https://example.com/app"));
      assertThat(JSON.readTree(body).get("type").asText()).isEqualTo("rich");
      assertThat(JSON.readTree(body).get("html").asText())
          .contains("<iframe src='https://example.com/app?embed=true'");
    }
  }

  @Test
  void oembedRejectsUrlsThatRunCode() throws Exception {
    try (final TestApp server = new TestApp(() -> Jt.text("hi").use())) {
      assertThat(server.get("/_/oembed?url=" + encode("javascript:alert(1)"))).contains("error")
                                                                               .doesNotContain("iframe");
    }
  }

  @Test
  void oembedEscapesTheUrl() throws Exception {
    try (final TestApp server = new TestApp(() -> Jt.text("hi").use())) {
      final String body = server.get("/_/oembed?url=" + encode("https://example.com/' onload=alert(1) x='"));
      assertThat(body).doesNotContain("' onload=alert(1)");
    }
  }

  /** Not a pass or fail check: prints how run time grows with the number of components. */
  @Test
  void printRunTimeByPageSize() throws Exception {
    for (final boolean keyed : List.of(false, true)) {
      for (final int size : List.of(1000, 1000, 2000, 4000, 8000)) {
        final AtomicReference<Duration> last = new AtomicReference<>();
        final JtRunnable app = () -> {
          final long start = System.nanoTime();
          for (int i = 0; i < size; i++) {
            final var row = Jt.checkbox("Row " + i);
            (keyed ? row.key("row" + i) : row).use();
          }
          last.set(Duration.ofNanos(System.nanoTime() - start));
        };
        try (final TestApp server = new TestApp(app); final Tab tab = server.open("127.0.0.1")) {
          for (int i = 0; i < 4; i++) {
            tab.send("{\"type\":\"reload\"}");
          }
          System.out.printf("PAGE_SIZE %d checkboxes, keyed=%s: %d ms per rerun with nothing changed%n",
                            size, keyed, last.get().toMillis());
        }
      }
    }
  }

  // ---- Test client ----

  private static String encode(final String text) {
    return URLEncoder.encode(text, StandardCharsets.UTF_8);
  }

  private static void waitUntil(final BooleanSupplier condition, final int seconds) throws InterruptedException {
    final long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
    while (!condition.getAsBoolean() && System.nanoTime() < end) {
      Thread.sleep(20);
    }
  }

  private static final class TestApp implements AutoCloseable {
    private final Server server;

    TestApp(final JtRunnable app) throws InterruptedException {
      this(Server.builder(app, PortAllocator.getNextAvailablePort()).host("127.0.0.1").build());
    }

    TestApp(final Server server) throws InterruptedException {
      this.server = server;
      // Start on a plain thread. On a JUnit fork-join thread, waiting for the file watcher can make
      // this thread run the endless watch loop itself. Thread.join() does not have that problem.
      final AtomicReference<Throwable> failure = new AtomicReference<>();
      final Thread starter = new Thread(server::start, "test-server-starter");
      starter.setUncaughtExceptionHandler((thread, error) -> failure.set(error));
      starter.start();
      starter.join(20_000);
      assertThat(starter.isAlive()).as("server still starting after 20 seconds").isFalse();
      assertThat(failure.get()).as("error while starting the server").isNull();
    }

    Tab open(final String clientAddress, final String... headers) throws Exception {
      return new Tab("127.0.0.1:" + server.port, clientAddress, headers);
    }

    String get(final String path) throws Exception {
      return HttpClient.newHttpClient().send(
          HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port + path)).build(),
          HttpResponse.BodyHandlers.ofString()).body();
    }

    Object disconnectTime(final String sessionId) {
      try {
        final Field sessions = Server.class.getDeclaredField("sessions");
        sessions.setAccessible(true);
        final Object session = ((Map<?, ?>) sessions.get(server)).get(sessionId);
        final Field time = session.getClass().getDeclaredField("disconnectTime");
        time.setAccessible(true);
        return time.get(session);
      } catch (ReflectiveOperationException e) {
        throw new AssertionError(e);
      }
    }

    @Override
    public void close() {
      server.stop();
    }
  }

  /** Behaves like one browser tab. */
  private static final class Tab implements WebSocket.Listener, AutoCloseable {
    private final String address;
    private final HttpClient http;
    private final String cookies;
    private final String xsrf;
    private final WebSocket socket;
    private final List<JsonNode> messages = new CopyOnWriteArrayList<>();
    private final StringBuilder partial = new StringBuilder();
    private volatile String sessionId;

    Tab(final String address, final String clientAddress, final String... headers) throws Exception {
      this.address = address;
      http = HttpClient.newBuilder().localAddress(InetAddress.getByName(clientAddress)).build();
      final HttpResponse<String> page = http.send(HttpRequest.newBuilder(URI.create("http://" + address + "/")).build(),
                                                  HttpResponse.BodyHandlers.ofString());
      cookies = page.headers().allValues("set-cookie").stream().map(c -> c.substring(0, c.indexOf(';')))
                    .collect(Collectors.joining("; "));
      final Matcher token = Pattern.compile("javelit-xsrf=([^;]+)").matcher(cookies);
      assertThat(token.find()).isTrue();
      xsrf = token.group(1);
      final WebSocket.Builder builder = http.newWebSocketBuilder().header("Cookie", cookies);
      for (int i = 0; i < headers.length; i += 2) {
        builder.header(headers[i], headers[i + 1]);
      }
      socket = builder.buildAsync(URI.create("ws://" + address + "/_/ws"), this).get(5, TimeUnit.SECONDS);
      waitUntil(() -> sessionId != null, 5);
      send("{\"type\":\"path_update\",\"path\":\"/\",\"queryParameters\":{}}");
    }

    @Override
    public CompletionStage<?> onText(final WebSocket webSocket, final CharSequence data, final boolean last) {
      partial.append(data);
      if (last) {
        try {
          final JsonNode message = JSON.readTree(partial.toString());
          if (message.path("type").asText().equals("session_init")) {
            sessionId = message.path("sessionId").asText();
          }
          messages.add(message);
        } catch (Exception e) {
          throw new AssertionError(e);
        }
        partial.setLength(0);
      }
      webSocket.request(1);
      return null;
    }

    private long finishedRuns() {
      return messages.stream().filter(m -> m.path("status").asText().equals("END")).count();
    }

    void sendAsync(final String message) {
      socket.sendText(message, true);
    }

    /** Sends a message, then waits until the app has run and gone quiet. */
    void send(final String message) throws InterruptedException {
      final long before = finishedRuns();
      sendAsync(message);
      waitUntil(() -> finishedRuns() > before, 20);
      Thread.sleep(150);
    }

    /** All text sent to the page so far, with HTML escapes such as &#61; turned back into characters. */
    String html() {
      final String sent = messages.stream().map(m -> m.path("html").asText("") + "\n" + m.path("error").asText(""))
                                  .collect(Collectors.joining("\n"));
      return Pattern.compile("&#(\\d+);").matcher(sent)
                    .replaceAll(m -> Matcher.quoteReplacement(Character.toString(Integer.parseInt(m.group(1)))))
                    .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&amp;", "&");
    }

    String key(final String tag) {
      final Matcher key = Pattern.compile("<" + tag + "[^>]*?\\scomponent-key=\"([^\"]+)\"").matcher(html());
      String latest = null;
      while (key.find()) {
        latest = key.group(1);
      }
      assertThat(latest).as("key of <%s> in %s", tag, html()).isNotNull();
      return latest;
    }

    String updateMessage(final String tag, final String json) {
      return "{\"type\":\"component_update\",\"componentKey\":\"" + key(tag) + "\",\"value\":" + json + "}";
    }

    void update(final String tag, final String json) throws InterruptedException {
      send(updateMessage(tag, json));
    }

    HttpResponse<String> upload(final String key, final String name, final String content) throws Exception {
      final String body = "--b\r\nContent-Disposition: form-data; name=\"file0\"; filename=\"" + name
                          + "\"\r\nContent-Type: text/plain\r\n\r\n" + content + "\r\n--b--\r\n";
      return http.send(HttpRequest.newBuilder(URI.create("http://" + address + "/_/upload"))
                                  .header("Cookie", cookies).header("X-XSRF-TOKEN", xsrf)
                                  .header("X-Session-ID", sessionId).header("X-Component-Key", key)
                                  .header("Content-Type", "multipart/form-data; boundary=b")
                                  .PUT(HttpRequest.BodyPublishers.ofString(body)).build(),
                       HttpResponse.BodyHandlers.ofString());
    }

    @Override
    public void close() {
      socket.abort();
    }
  }
}
