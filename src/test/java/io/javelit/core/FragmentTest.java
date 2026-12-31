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

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Checks the rules of fragments without a browser. See FragmentE2ETest for complete apps.
 */
class FragmentTest {

  private final FakeBrowser browser = new FakeBrowser();
  private final AtomicInteger appRuns = new AtomicInteger();
  private final AtomicInteger fragmentRuns = new AtomicInteger();

  @AfterEach
  void closeBrowser() {
    browser.close();
  }

  /** The key of the input with this key in the code. */
  private String key(final String userKey) {
    final Matcher m = Pattern.compile("component-key=\"(" + userKey + "_[^\"]+)\"").matcher(browser.show());
    assertThat(m.find()).as("%s in %s", userKey, browser.show()).isTrue();
    return m.group(1);
  }

  @Test
  void anInputInsideAFragmentOnlyRunsTheFragment() {
    final Runnable app = () -> {
      Jt.text("App runs: " + appRuns.incrementAndGet()).use();
      Jt.fragment(() -> {
        final String name = Jt.textInput("Name").key("name").use();
        Jt.text("Hello " + name + ", fragment runs: " + fragmentRuns.incrementAndGet()).use();
      }).use();
      Jt.textInput("Outside").key("outside").use();
    };
    browser.run(app);
    browser.update(key("name"), "Ada", app);
    assertThat(browser.show()).contains("App runs: 1", "Hello Ada, fragment runs: 2");
    // the input and the text
    assertThat(browser.sent).hasSize(2);

    // an input outside runs everything, and the value of the input in the fragment is not lost
    browser.update(key("outside"), "x", app);
    assertThat(browser.show()).contains("App runs: 2", "Hello Ada, fragment runs: 3", "value=\"x\"");

    // the fragment can still run alone, and the value of the input outside is not lost
    browser.update(key("name"), "Bob", app);
    browser.run(app);
    assertThat(browser.show()).contains("App runs: 3", "Hello Bob, fragment runs: 5", "value=\"x\"");
  }

  @Test
  void onlyTheInnerFragmentRuns() {
    final Runnable app = () -> Jt.fragment(() -> {
      Jt.text("Outer runs: " + appRuns.incrementAndGet()).use();
      Jt.fragment(() -> {
        Jt.textInput("Inner").key("inner").use();
        Jt.text("Inner runs: " + fragmentRuns.incrementAndGet()).use();
      }).use();
      Jt.textInput("Outer").key("outer").use();
    }).use();
    browser.run(app);
    browser.update(key("inner"), "a", app);
    assertThat(browser.show()).contains("Outer runs: 1", "Inner runs: 2");
    browser.update(key("outer"), "b", app);
    assertThat(browser.show()).contains("Outer runs: 2", "Inner runs: 3");
    browser.update(key("inner"), "c", app);
    assertThat(browser.show()).contains("Outer runs: 2", "Inner runs: 4", "value=\"b\"", "value=\"c\"");
  }

  @Test
  void aFormInsideAFragmentOnlyRunsTheFragment() {
    final Runnable app = () -> {
      Jt.text("App runs: " + appRuns.incrementAndGet()).use();
      Jt.fragment(() -> {
        final JtContainer form = Jt.form().key("form").use();
        final String name = Jt.textInput("Name").key("name").use(form);
        final boolean saved = Jt.formSubmitButton("Save").use(form);
        Jt.text("Saved: " + (saved ? name : "nothing")).use();
      }).use();
    };
    browser.run(app);
    browser.update(key("name"), "Ada", app);
    assertThat(browser.show()).contains("Saved: nothing");
    browser.update(browser.key("jt-form-submit-button"), true, app);
    assertThat(browser.show()).contains("App runs: 1", "Saved: Ada");
  }

  @Test
  void anInputThatDisappearsFromTheFragmentIsForgotten() {
    final Runnable app = () -> {
      Jt.textInput("Outside").use();
      Jt.fragment(() -> {
        if (Jt.checkbox("Details").key("details").value(true).use()) {
          Jt.textInput("Inside").use();
        }
      }).use();
    };
    browser.run(app);
    final List<String> inputs = Pattern.compile("<jt-text-input[^>]*?component-key=\"([^\"]+)\"").matcher(browser.show())
                                       .results().map(m -> m.group(1)).toList();
    browser.update(inputs.get(0), "outside", app).update(inputs.get(1), "inside", app);
    assertThat(browser.show()).contains("value=\"outside\"", "value=\"inside\"");
    browser.update(key("details"), false, app);
    browser.update(key("details"), true, app);
    // same rule as in an app without fragments - and the inputs outside are not concerned
    assertThat(browser.show()).contains("value=\"outside\"").doesNotContain("value=\"inside\"");
    browser.run(app);
    assertThat(browser.show()).contains("value=\"outside\"");
  }

  @Test
  void aKeyIsUniqueInTheWholeApp() {
    final AtomicInteger useSameKey = new AtomicInteger();
    final Runnable app = () -> {
      Jt.textInput("Outside").key("name").use();
      Jt.fragment(() -> {
        if (Jt.checkbox("Same key").key("box").use()) {
          useSameKey.incrementAndGet();
          Jt.textInput("Inside").key("name").use();
        }
      }).use();
    };
    browser.run(app);
    assertThatThrownBy(() -> browser.update(key("box"), true, app)).isInstanceOf(DuplicateWidgetIDException.class);
    assertThat(useSameKey).hasValue(1);
  }

  @Test
  void theCallbackOfAnInputCanAddElementsToTheFragment() {
    final Runnable app = () -> {
      Jt.title("Title").use();
      Jt.fragment(() -> Jt.textInput("Name").key("name").onChange(old -> Jt.text("Changed").use()).use()).use();
    };
    browser.run(app);
    browser.update(key("name"), "a", app);
    assertThat(browser.sent).anyMatch(html -> html.contains("Changed"));
    assertThat(browser.show().indexOf("Changed")).isGreaterThan(browser.show().indexOf("jt-fragment"));
  }

  @Test
  void imagesOutsideTheFragmentStayAvailable() {
    final Runnable app = () -> {
      Jt.image("outside".getBytes(StandardCharsets.UTF_8)).use();
      Jt.fragment(() -> {
        final String text = Jt.textInput("Image").key("name").value("inside").use();
        Jt.image(text.getBytes(StandardCharsets.UTF_8)).use();
      }).use();
    };
    browser.run(app);
    final List<String> before = images();
    assertThat(before).hasSize(2);
    browser.update(key("name"), "changed", app);
    final List<String> after = images();
    assertThat(after).hasSize(2).startsWith(before.get(0)).doesNotContain(before.get(1));
    assertThat(StateManager.getMedia(browser.sessionId, after.get(0))).isNotNull();
    assertThat(StateManager.getMedia(browser.sessionId, after.get(1))).isNotNull();
    // old images do not stay in memory
    assertThat(StateManager.getMedia(browser.sessionId, before.get(1))).isNull();
  }

  private List<String> images() {
    return Pattern.compile(Pattern.quote(Server.MEDIA_PATH) + "([0-9a-f]+)").matcher(browser.show())
                  .results().map(m -> m.group(1)).distinct().toList();
  }

  @Test
  void aFragmentCannotAddElementsOutside() {
    assertThatThrownBy(() -> browser.run(() -> Jt.fragment(() -> Jt.text("a").use(Jt.SIDEBAR)).use()))
        .hasMessageContaining("The code of a fragment can only add elements to its own fragment");
    assertThatThrownBy(() -> browser.run(() -> {
      final JtContainer box = Jt.container().use();
      Jt.fragment(() -> Jt.text("a").use(box)).use();
    })).hasMessageContaining("The code of a fragment can only add elements to its own fragment");
  }

  @Test
  void theRestOfTheAppCannotAddElementsToAFragment() {
    assertThatThrownBy(() -> browser.run(() -> {
      final JtContainer fragment = Jt.fragment(() -> Jt.text("a").use()).use();
      Jt.text("b").use(fragment);
    })).hasMessageContaining("Only the code of a fragment can add elements to this fragment");
  }

  @Test
  void aFragmentCannotBeInAForm() {
    assertThatThrownBy(() -> browser.run(() -> Jt.fragment(() -> Jt.text("a").use()).use(Jt.form().use())))
        .hasMessageContaining("A fragment cannot be used inside a form");
  }

  @Test
  void fragmentsInALoopNeedAKey() {
    assertThatThrownBy(() -> browser.run(() -> {
      for (int i = 0; i < 2; i++) {
        Jt.fragment(() -> Jt.text("a").use()).use();
      }
    })).isInstanceOf(DuplicateWidgetIDException.class);
    browser.run(() -> {
      for (int i = 0; i < 2; i++) {
        final int row = i;
        Jt.fragment(() -> Jt.text("Row " + row).use()).key("row" + i).use();
      }
    });
    assertThat(browser.show()).contains("Row 0", "Row 1");
  }

  @Test
  void aFragmentCanBeInAContainer() {
    final Runnable app = () -> {
      Jt.fragment(() -> Jt.text("In the sidebar").use()).use(Jt.SIDEBAR);
      Jt.fragment(() -> {
        final var columns = Jt.columns(2).use();
        final String name = Jt.textInput("Name").key("name").use(columns.col(0));
        Jt.text("Hello " + name).use(columns.col(1));
      }).use(Jt.container().use());
    };
    browser.run(app);
    assertThat(browser.show().split("=====")[1]).contains("In the sidebar");
    browser.update(key("name"), "Ada", app);
    assertThat(browser.show()).contains("Hello Ada");
    assertThat(browser.sent).hasSize(2);
  }
}
