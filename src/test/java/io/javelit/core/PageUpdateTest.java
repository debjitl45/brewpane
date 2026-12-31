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
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import jakarta.annotation.Nullable;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks what is sent to the browser when an app runs again, without a real browser.
 */
class PageUpdateTest {

  record Row(String name, int value) {
  }

  private static final List<Row> ROWS = List.of(new Row("a", 1), new Row("b", 2));

  private final FakeBrowser browser = new FakeBrowser();

  @AfterEach
  void closeBrowser() {
    browser.close();
  }

  @Test
  void nothingIsSentIfNothingChanged() {
    final Runnable app = () -> {
      Jt.title("Title").use();
      Jt.table(ROWS).use(Jt.columns(2).use().col(1));
    };
    assertThat(browser.run(app).sent).hasSize(3);
    assertThat(browser.run(app).messages).isZero();
  }

  @Test
  void anUnchangedTableIsNotSentAgainIfSomethingAboveChanged() {
    final AtomicInteger count = new AtomicInteger();
    final Runnable app = () -> {
      Jt.text("Count: " + count.incrementAndGet()).use();
      Jt.table(ROWS).use();
    };
    browser.run(app);
    assertThat(browser.run(app).sent).singleElement().asString().contains("Count: 2");
    assertThat(browser.show()).contains("Count: 2").contains("jt-table").doesNotContain("Count: 1");
  }

  @Test
  void aMessageThatAppearsOrDisappearsDoesNotTouchTheRest() {
    final AtomicBoolean showError = new AtomicBoolean();
    final Runnable app = () -> {
      if (showError.get()) {
        Jt.error("Oops").use();
      }
      Jt.table(ROWS).use(Jt.container().use());
      Jt.text("End").use();
    };
    browser.run(app);
    final String withoutError = browser.show();
    showError.set(true);
    assertThat(browser.run(app).sent).singleElement().asString().contains("Oops");
    showError.set(false);
    assertThat(browser.run(app).sent).isEmpty();
    assertThat(browser.show()).isEqualTo(withoutError);
  }

  @Test
  void onlyTheContainersThatChangedAreUpdated() {
    final AtomicInteger count = new AtomicInteger();
    final Runnable app = () -> {
      final var columns = Jt.columns(2).use();
      Jt.text("Count: " + count.incrementAndGet()).use(columns.col(0));
      Jt.table(ROWS).use(columns.col(0));
      Jt.table(ROWS).use(columns.col(1));
    };
    browser.run(app);
    assertThat(browser.run(app).sent).hasSize(1);
  }

  @Test
  void theContentOfAContainerIsSentAgainIfTheContainerIsReplaced() {
    final AtomicBoolean border = new AtomicBoolean();
    final Runnable app = () -> Jt.table(ROWS).use(Jt.container().key("box").border(border.get()).use());
    browser.run(app);
    border.set(true);
    assertThat(browser.run(app).sent).hasSize(2);
    assertThat(browser.show()).contains("jt-table");
  }

  @Test
  void identicalElementsStayInThePage() {
    final AtomicBoolean more = new AtomicBoolean(true);
    final Runnable app = () -> {
      Jt.divider().use();
      Jt.divider().use();
      if (more.get()) {
        Jt.text("More").use();
      }
    };
    browser.run(app);
    more.set(false);
    browser.run(app);
    assertThat(browser.show().split("jt-markdown", -1)).as(browser.show()).hasSize(5); // 2 tags with a start and an end
    assertThat(browser.show()).doesNotContain("More");
  }

  @Test
  void aContainerThatIsNotFilledAnymoreIsEmptied() {
    final AtomicBoolean fill = new AtomicBoolean(true);
    final Runnable app = () -> {
      final JtContainer box = Jt.container().use();
      if (fill.get()) {
        Jt.text("Content").use(box);
      }
    };
    browser.run(app);
    fill.set(false);
    browser.run(app);
    assertThat(browser.show()).contains("jt-container").doesNotContain("Content");
  }

  @Test
  void anInPlaceContainerCanContainContainers() {
    final AtomicInteger count = new AtomicInteger();
    final Runnable app = () -> {
      final JtContainer placeholder = Jt.empty().use();
      for (int i = 0; i < 3; i++) {
        final JtContainer box = Jt.container().key("box" + i).use(placeholder);
        Jt.text("Step " + i).use(box);
      }
      Jt.text("Count: " + count.incrementAndGet()).use();
    };
    browser.run(app);
    browser.run(app);
    assertThat(browser.show()).contains("Step 2", "Count: 2").doesNotContain("Step 1", "Count: 1");
  }

  @Test
  void theFrontendKnowsWhichElementsAreOutdated() {
    final AtomicInteger count = new AtomicInteger();
    final Runnable app = () -> {
      Jt.title("Title").use();
      final JtContainer box = Jt.container().use();
      Jt.text("In box").use(box);
      Jt.text("In sidebar").use(Jt.SIDEBAR);
      Jt.text("Count: " + count.incrementAndGet()).use();
      Jt.table(ROWS).use(box);
      Jt.text("End").use();
    };
    assertThat(browser.run(app).outdated).isNull();
    browser.run(app);
    // the title, the text in the box and the text in the sidebar were reached before the first change
    assertThat(browser.outdated).hasSize(2).containsEntry("main", 2).containsValue(1);
    // then one message per element, to tell that it is up to date: Count, the table and End
    assertThat(browser.messages).isEqualTo(1 + 3);
  }

  @Test
  void aValueThatIsPutBackByTheAppIsShownInTheBrowser() {
    final Runnable app = () -> Jt.textInput("Name").key("name").value("first")
                                 .onChange(old -> Jt.setComponentState("name", "first")).use();
    browser.run(app);
    // the browser shows "second", but the state is still "first"
    browser.update(browser.key("jt-text-input"), "second", app);
    assertThat(browser.sent).singleElement().asString().contains("value=\"first\"");
    assertThat(browser.run(app).messages).isZero();
  }

  @Test
  void aFormIsClearedInAllItsColumns() {
    final Runnable app = () -> {
      final JtContainer form = Jt.form().clearOnSubmit(true).key("form").use();
      final var columns = Jt.columns(2).use(form);
      Jt.textInput("First name").key("first").use(columns.col(0));
      Jt.textInput("Last name").key("last").use(columns.col(1));
      Jt.formSubmitButton("Save").use(form);
      Jt.text("State: " + Jt.componentsState().get("first") + " " + Jt.componentsState().get("last")).use();
    };
    browser.run(app);
    final List<String> keys = List.of("first", "last").stream().map(k -> {
      final var m = Pattern.compile("component-key=\"(" + k + "_[^\"]+)\"").matcher(browser.show());
      assertThat(m.find()).isTrue();
      return m.group(1);
    }).toList();
    browser.update(keys.get(0), "Ada", app).update(keys.get(1), "Lovelace", app);
    browser.update(browser.key("jt-form-submit-button"), true, app);
    assertThat(browser.show()).contains("State: Ada Lovelace").doesNotContain("value=\"Ada\"", "value=\"Lovelace\"");
    browser.run(app);
    assertThat(browser.show()).doesNotContain("Lovelace");
  }

  /**
   * Generates an app, changes it again and again, and checks that the page is always the same as the page of a new user.
   */
  @ParameterizedTest
  @ValueSource(longs = {1, 2, 3, 4, 5, 6, 7, 8})
  void thePageIsAlwaysTheSameAsAFreshPage(long seed) {
    final Random random = new Random(seed);
    // what the app does - like a real app, a fragment that runs alone sees the latest version
    final AtomicReference<List<Step>> program = new AtomicReference<>(List.of());
    // {id of the step: container of the fragment}
    final Map<Integer, JtContainer> fragments = new HashMap<>();
    final Runnable app = () -> {
      fragments.clear();
      execute(program, fragments);
    };
    int fragmentRuns = 0;
    int deepPages = 0;
    for (int run = 0; run < 250; run++) {
      fragments.values().removeIf(f -> StateManager.contentOf(browser.sessionId, f) == null);
      if (random.nextBoolean() && !fragments.isEmpty()) {
        // only the content of one fragment changes, and only this fragment runs
        final int id = List.copyOf(fragments.keySet()).get(random.nextInt(fragments.size()));
        final Map<Boolean, List<Step>> steps = program.get()
                                                      .stream()
                                                      .collect(Collectors.partitioningBy(s -> isInside(s, id, program.get())));
        final List<Step> changed = new ArrayList<>(steps.get(false));
        changed.addAll(change(steps.get(true), random, List.of(id)));
        program.set(changed);
        browser.runFragment(fragments.get(id));
        fragmentRuns++;
      } else {
        program.set(change(program.get(), random, List.of(MAIN, SIDEBAR)));
        browser.run(app);
      }
      final FakeBrowser fresh = new FakeBrowser().run(() -> execute(program, new HashMap<>()));
      assertThat(browser.show()).as("seed %s, run %s, app %s", seed, run, program.get()).isEqualTo(fresh.show());
      fresh.close();
      // 6 spaces: an element in a container, in a container, in a container
      deepPages += browser.show().contains("\n      <") ? 1 : 0;
    }
    // makes sure that the generated apps are complex enough to find bugs
    assertThat(fragmentRuns).isGreaterThan(20);
    assertThat(deepPages).isGreaterThan(50);
  }

  private static final int MAIN = 0;
  private static final int SIDEBAR = 1;
  private int lastId = 1;

  private enum Kind {
    TEXT, KEYED_TEXT, TITLE, DIVIDER, TABLE, CONTAINER, COLUMNS, EMPTY, FRAGMENT
  }

  /**
   * One line of a generated app.
   *
   * @param id     unique in the app, used for keys
   * @param parent the id of the container to use, or MAIN or SIDEBAR
   */
  private record Step(int id, Kind kind, int parent, int content) {
  }

  private List<Step> change(final List<Step> program, final Random random, final List<Integer> rootContainers) {
    final List<Step> steps = new ArrayList<>(program);
    final int changes = random.nextInt(4);
    for (int i = 0; i <= changes; i++) {
      final int action = steps.isEmpty() ? 0 : steps.size() > 40 ? 3 : random.nextInt(6);
      final int position = steps.isEmpty() ? 0 : random.nextInt(steps.size());
      switch (action) {
        case 0, 1, 2 -> {
          // put the new step after the step that creates its container, or anywhere if it is a root container
          final List<Step> containers = steps.stream().filter(s -> s.kind().ordinal() >= Kind.CONTAINER.ordinal()).toList();
          final boolean useRoot = containers.isEmpty() || random.nextInt(4) == 0;
          final Step container = useRoot ? null : containers.get(random.nextInt(containers.size()));
          final int parent = useRoot ? rootContainers.get(random.nextInt(rootContainers.size())) : container.id();
          final int first = useRoot ? 0 : steps.indexOf(container) + 1;
          steps.add(first + random.nextInt(steps.size() - first + 1),
                    new Step(++lastId, Kind.values()[random.nextInt(Kind.values().length)], parent, random.nextInt(3)));
        }
        case 3 -> {
          // like a developer, also remove what is in the container
          final Step removed = steps.get(position);
          final List<Step> before = List.copyOf(steps);
          steps.removeIf(s -> s.equals(removed) || isInside(s, removed.id(), before));
        }
        case 4 -> {
          final Step s = steps.get(position);
          steps.set(position, new Step(s.id(), s.kind(), s.parent(), random.nextInt(3)));
        }
        default -> steps.add(random.nextInt(steps.size()), steps.remove(position));
      }
    }
    return steps;
  }

  private static @Nullable Step find(final int id, final List<Step> program) {
    return program.stream().filter(s -> s.id() == id).findAny().orElse(null);
  }

  private static boolean isInside(final Step step, final int container, final List<Step> program) {
    for (Step s = step; s != null; s = find(s.parent(), program)) {
      if (s.parent() == container) {
        return true;
      }
    }
    return false;
  }

  /** The id of the closest fragment that contains the step, or -1. */
  private static int fragmentOf(final Step step, final List<Step> program) {
    for (Step s = find(step.parent(), program); s != null; s = find(s.parent(), program)) {
      if (s.kind() == Kind.FRAGMENT) {
        return s.id();
      }
    }
    return -1;
  }

  private static void execute(final AtomicReference<List<Step>> program, final Map<Integer, JtContainer> fragments) {
    execute(program, fragments, -1, Map.of(MAIN, JtContainer.MAIN, SIDEBAR, JtContainer.SIDEBAR));
  }

  private static void execute(final AtomicReference<List<Step>> program,
                              final Map<Integer, JtContainer> fragments,
                              final int fragment,
                              final Map<Integer, JtContainer> rootContainers) {
    final Map<Integer, JtContainer> containers = new HashMap<>(rootContainers);
    for (final Step step : program.get()) {
      if (fragmentOf(step, program.get()) != fragment) {
        // it is added by its own fragment
        continue;
      }
      final JtContainer parent = containers.get(step.parent());
      if (parent == null) {
        // the parent is not a container, or it comes later, or it was replaced
        continue;
      }
      if (parent.isInPlace()) {
        containers.values().removeIf(c -> c.isInside(parent));
      }
      final boolean flag = step.content() == 0;
      switch (step.kind()) {
        case TEXT -> Jt.text("Text " + step.content()).use(parent);
        case KEYED_TEXT -> Jt.text("Text " + step.content()).key("k" + step.id()).use(parent);
        case TITLE -> Jt.title("Title " + step.content()).use(parent);
        case DIVIDER -> Jt.divider().use(parent);
        case TABLE -> Jt.table(List.of(new Row("row", step.content()))).use(parent);
        case CONTAINER -> containers.put(step.id(), Jt.container().key("k" + step.id()).border(flag).use(parent));
        case COLUMNS -> containers.put(step.id(), Jt.columns(2).key("k" + step.id()).border(flag).use(parent).col(step.content() % 2));
        case EMPTY -> containers.put(step.id(), Jt.empty().key("k" + step.id()).use(parent));
        case FRAGMENT -> {
          final int id = step.id();
          fragments.put(id, Jt.fragment(() -> {
            final JtContainer inside = Jt.container().key("in" + id).use();
            execute(program, fragments, id, Map.of(id, inside));
          }).key("k" + id).use(parent));
        }
      }
    }
  }
}
