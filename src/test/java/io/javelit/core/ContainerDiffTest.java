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
import java.util.List;

import io.javelit.core.ContainerDiff.Splice;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks the rules that decide which elements are kept, replaced, inserted or removed. See ContainerDiff.
 */
class ContainerDiffTest {

  private static final Splice NOTHING_AT_0 = new Splice(0, 0, false);
  private static final Splice NOTHING_AT_1 = new Splice(1, 0, false);
  private static final Splice NOTHING_AT_2 = new Splice(2, 0, false);

  private static JtComponent<?> text(final String text) {
    return Jt.text(text).build();
  }

  private static JtComponent<?> title(final String title) {
    return Jt.title(title).build();
  }

  private static JtComponent<?> table(final String... cells) {
    return Jt.table(List.of(cells).stream().map(Cell::new).toList()).build();
  }

  private static JtComponent<?> keyedText(final String key, final String text) {
    return Jt.text(text).key(key).build();
  }

  record Cell(String cell) {
  }

  /** Runs the comparison and returns one splice per new element, and one for the end of the run. */
  private static List<Splice> diff(final List<JtComponent<?>> before, final List<JtComponent<?>> after) {
    final ContainerDiff diff = new ContainerDiff(before);
    final List<Splice> splices = new ArrayList<>();
    after.forEach(c -> splices.add(diff.add(c, false)));
    splices.add(diff.finish());
    assertThat(diff.current()).isEqualTo(after);
    return splices;
  }

  @Test
  void nothingChanged() {
    assertThat(diff(List.of(text("a"), table("1")), List.of(text("a"), table("1"))))
        .containsExactly(NOTHING_AT_0, NOTHING_AT_1, NOTHING_AT_2);
  }

  @Test
  void aTextThatChangesDoesNotTouchTheTableBelow() {
    assertThat(diff(List.of(text("count: 1"), table("1")), List.of(text("count: 2"), table("1"))))
        .containsExactly(new Splice(0, 1, true), NOTHING_AT_1, NOTHING_AT_2);
  }

  @Test
  void aNewElementDoesNotTouchTheElementsBelow() {
    assertThat(diff(List.of(table("1"), text("a")), List.of(title("new"), table("1"), text("a"))))
        .containsExactly(new Splice(0, 0, true), NOTHING_AT_1, NOTHING_AT_2, new Splice(3, 0, false));
  }

  @Test
  void aRemovedElementDoesNotTouchTheElementsBelow() {
    assertThat(diff(List.of(title("old"), text("a"), table("1")), List.of(table("1"))))
        .containsExactly(new Splice(0, 2, false), NOTHING_AT_1);
  }

  @Test
  void elementsAtTheEndAreRemoved() {
    assertThat(diff(List.of(text("a"), text("b"), text("c")), List.of(text("a"))))
        .containsExactly(NOTHING_AT_0, new Splice(1, 2, false));
  }

  @Test
  void withoutKeysAllTheRowsAfterANewRowAreSentAgain() {
    assertThat(diff(List.of(text("b"), text("a")), List.of(text("c"), text("b"), text("a"))))
        // c takes the place of b, then b takes the place of a
        .containsExactly(new Splice(0, 1, true), new Splice(1, 1, true), new Splice(2, 0, true), new Splice(3, 0, false));
  }

  @Test
  void withKeysOnlyTheNewRowIsSent() {
    assertThat(diff(List.of(keyedText("2", "b"), keyedText("1", "a")),
                    List.of(keyedText("3", "c"), keyedText("2", "b"), keyedText("1", "a"))))
        .containsExactly(new Splice(0, 0, true), NOTHING_AT_1, NOTHING_AT_2, new Splice(3, 0, false));
  }

  @Test
  void anElementWithAKeyIsFoundEvenIfItsParametersChange() {
    assertThat(diff(List.of(keyedText("1", "a"), keyedText("2", "b"), table("1")),
                    List.of(keyedText("2", "changed"), table("1"))))
        .containsExactly(new Splice(0, 2, true), NOTHING_AT_1, NOTHING_AT_2);
  }

  @Test
  void aKeyIsOnlyValidForOneTypeOfElement() {
    assertThat(diff(List.of(keyedText("k", "a")), List.of(Jt.title("a").key("k").build())))
        .containsExactly(new Splice(0, 0, true), new Splice(1, 1, false));
  }

  @Test
  void anElementWithoutKeyDoesNotTakeThePlaceOfAnElementWithAKey() {
    assertThat(diff(List.of(keyedText("1", "a")), List.of(text("new"), keyedText("1", "a"))))
        .containsExactly(new Splice(0, 0, true), NOTHING_AT_1, NOTHING_AT_2);
  }

  @Test
  void identicalElementsAreCountedSeparately() {
    assertThat(diff(List.of(text("-"), text("a"), text("-")), List.of(text("-"), text("a"), text("-"), text("-"))))
        .containsExactly(NOTHING_AT_0, NOTHING_AT_1, NOTHING_AT_2, new Splice(3, 0, true), new Splice(4, 0, false));
  }

  @Test
  void twoElementsThatAreSwappedAreBothInThePage() {
    assertThat(diff(List.of(title("a"), table("1")), List.of(table("1"), title("a"))))
        // the title is removed, then inserted after the table
        .containsExactly(new Splice(0, 1, false), new Splice(1, 0, true), NOTHING_AT_2);
  }

  @Test
  void anElementCanBeSentAgainEvenIfItDidNotChange() {
    final ContainerDiff diff = new ContainerDiff(List.of(text("a"), text("b")));
    assertThat(diff.add(text("a"), true)).isEqualTo(new Splice(0, 1, true));
    assertThat(diff.add(text("b"), false)).isEqualTo(NOTHING_AT_1);
  }

  @Test
  void anInPlaceContainerOnlyShowsTheLastElement() {
    final ContainerDiff diff = new ContainerDiff(List.of(text("done")));
    assertThat(diff.addAlone(text("50%"), false)).isEqualTo(new Splice(0, 1, true));
    assertThat(diff.addAlone(text("done"), false)).isEqualTo(new Splice(0, 1, true));
    assertThat(diff.finish().changesNothing()).isTrue();
    assertThat(diff.current()).hasSize(1);
  }

  @Test
  void anInPlaceContainerIsNotSentAgainIfNothingChanged() {
    final ContainerDiff diff = new ContainerDiff(List.of(text("done")));
    assertThat(diff.addAlone(text("done"), false)).isEqualTo(NOTHING_AT_0);
    assertThat(diff.finish().changesNothing()).isTrue();
  }
}
