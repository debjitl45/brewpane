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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs an app and applies the messages of the backend to a page in memory. It follows the same rules as applyDelta in
 * index.html.mustache.
 */
final class FakeBrowser implements StateManager.RenderServer {

  private static final Pattern CONTAINER = Pattern.compile("data-container=\"([^\"]+)\"");

  final String sessionId = UUID.randomUUID().toString();
  // html of the elements that were sent since the beginning of the last run
  final List<String> sent = new ArrayList<>();
  // number of messages since the beginning of the last run, without the status messages
  int messages = 0;
  @Nullable Map<String, Integer> outdated;

  // {container: html of its elements}
  private final Map<String, List<String>> page = new HashMap<>(Map.of("main", new ArrayList<>(),
                                                                      "sidebar", new ArrayList<>()));
  private int finishedRuns = 0;

  /** Runs the app from top to bottom. */
  FakeBrowser run(final Runnable app) {
    return run(app, null);
  }

  private FakeBrowser run(final Runnable content, final @Nullable JtContainer fragment) {
    sent.clear();
    messages = 0;
    outdated = null;
    final int finishedRunsBefore = finishedRuns;
    StateManager.beginExecution(sessionId, this, fragment);
    try {
      content.run();
    } finally {
      StateManager.endExecution();
    }
    // endExecution only logs its errors
    assertThat(finishedRuns).as("the run did not finish correctly, see the logs").isEqualTo(finishedRunsBefore + 1);
    return this;
  }

  /** The user changes the value of an input, then the app runs, or only the fragment that contains the input. */
  FakeBrowser update(final String key, final Object value, final Runnable app) {
    final StateManager.Rerun rerun = StateManager.handleComponentUpdate(sessionId, key, value);
    if (rerun == null) {
      return this;
    }
    if (rerun.fragment() == null) {
      return run(app);
    }
    return runFragment(rerun.fragment());
  }

  /** Only runs a fragment. */
  FakeBrowser runFragment(final JtContainer fragment) {
    final JtRunnable content = StateManager.contentOf(sessionId, fragment);
    assertThat(content).as("content of the fragment %s", fragment).isNotNull();
    return run(() -> {
      try {
        content.run();
      } catch (RuntimeException e) {
        throw e;
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    }, fragment);
  }

  /** The key of the last element of this type that is in the page. */
  String key(final String tag) {
    final Matcher matcher = Pattern.compile("<" + tag + "\\s[^>]*?component-key=\"([^\"]+)\"").matcher(show());
    String key = null;
    while (matcher.find()) {
      key = matcher.group(1);
    }
    assertThat(key).as("key of %s in %s", tag, show()).isNotNull();
    return key;
  }

  /** The content of the page. The elements of a container are below the container, with an indentation. */
  String show() {
    return show("main", "") + "=====\n" + show("sidebar", "");
  }

  private String show(final String container, final String indent) {
    return page.get(container).stream().map(html -> {
      final String element = indent + html.replaceAll("\\s+", " ") + "\n";
      return element + containersIn(html).stream().map(c -> show(c, indent + "  ")).collect(Collectors.joining());
    }).collect(Collectors.joining());
  }

  void close() {
    StateManager.clearSession(sessionId);
  }

  @Override
  public void send(final @Nonnull String sessionId,
                   final @Nullable String renderHtml,
                   final @Nullable String registrationHtml,
                   final @Nonnull JtContainer container,
                   final int index,
                   final int remove) {
    messages++;
    final String name = container.frontendDataContainerField();
    final List<String> elements = page.get(name);
    assertThat(elements).as("container %s is not in the page", name).isNotNull();
    assertThat(index + remove).as("position in the container %s", name).isLessThanOrEqualTo(elements.size());
    for (int i = 0; i < remove; i++) {
      containersIn(elements.remove(index)).forEach(this::removeContainer);
    }
    if (renderHtml != null) {
      sent.add(renderHtml);
      elements.add(index, renderHtml.trim());
      for (final String newContainer : containersIn(renderHtml)) {
        assertThat(page.put(newContainer, new ArrayList<>())).as("%s is twice in the page", newContainer).isNull();
      }
    }
  }

  private void removeContainer(final String container) {
    page.remove(container).forEach(html -> containersIn(html).forEach(this::removeContainer));
  }

  private static List<String> containersIn(final String html) {
    return CONTAINER.matcher(html).results().map(m -> m.group(1)).toList();
  }

  @Override
  public void sendOutdated(final @Nonnull String sessionId,
                           final @Nonnull Map<JtContainer, Integer> containerToFirstIndex) {
    messages++;
    assertThat(outdated).as("should be sent once per run").isNull();
    outdated = new HashMap<>();
    containerToFirstIndex.forEach((container, index) -> {
      final String name = container.frontendDataContainerField();
      assertThat(page.get(name)).hasSizeGreaterThan(index);
      outdated.put(name, index);
    });
  }

  @Override
  public void sendStatus(final @Nonnull String sessionId,
                         final @Nonnull StateManager.ExecutionStatus executionStatus,
                         final @Nullable Map<String, Integer> unusedComponents) {
    if (executionStatus == StateManager.ExecutionStatus.END) {
      finishedRuns++;
    }
  }
}
