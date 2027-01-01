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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.annotation.Nonnull;

/**
 * Compares the elements of one container with the elements that this container had in the previous run, to only send
 * what changed.
 * <p>
 * The app runs from top to bottom, so elements arrive one by one, and the elements that come next are not known yet. At
 * any time, the page shows the elements of this run that were already added, followed by the elements of the previous run
 * that were not reached yet:
 * <pre>
 *   shown in the page = current + previous[next, end]
 * </pre>
 * How a new element finds its previous version:
 * <ol>
 *   <li>The same key, anywhere in the elements that were not reached. The elements in between are removed. If the
 *   developer did not provide a key, the key generated from the parameters is used: it only matches the same element
 *   with the same parameters.</li>
 *   <li>If there is none: the next element that was not reached, if it is of the same type and if none of them has a key
 *   provided by the developer. For instance, a text {@code count: 2} takes the place of the text {@code count: 1}.</li>
 *   <li>Else the element is new: it is inserted, and nothing is removed.</li>
 * </ol>
 * The page always ends up correct, but it is not always the smallest possible change. For instance, if two elements are
 * swapped, one of them is sent again.
 */
final class ContainerDiff {

  /**
   * A change in the list of children of a container, like {@code Array.splice} in JavaScript: at the position
   * {@code index}, remove {@code remove} elements, then insert the new element if {@code insert} is {@code true}.
   * If {@code insert} is {@code false}, the element that is at the position {@code index} after the removal stays as is.
   */
  record Splice(int index, int remove, boolean insert) {
    boolean changesNothing() {
      return remove == 0 && !insert;
    }
  }

  private List<JtComponent<?>> previous;
  // {key: positions in previous, in order}
  private final Map<String, Deque<Integer>> previousPositions = new HashMap<>();
  // position in previous of the first element that was not reached yet
  private int next = 0;
  private final List<JtComponent<?>> current = new ArrayList<>();

  /**
   * @param previous the elements that the page shows in this container before the run
   */
  ContainerDiff(final @Nonnull List<JtComponent<?>> previous) {
    this.previous = previous;
    for (int i = 0; i < previous.size(); i++) {
      previousPositions.computeIfAbsent(key(previous.get(i)), k -> new ArrayDeque<>()).add(i);
    }
  }

  /**
   * Adds an element after the elements that were already added in this run.
   *
   * @param refresh if {@code true}, the element is sent again even if it did not change
   */
  Splice add(final @Nonnull JtComponent<?> component, final boolean refresh) {
    final int index = current.size();
    current.add(component);

    int match = findSameKey(component);
    if (match == -1 && canTakeThePlaceOfNext(component)) {
      match = next;
    }
    if (match == -1) {
      return new Splice(index, 0, true);
    }
    final int skipped = match - next;
    final boolean same = !refresh && previous.get(match).contentEquals(component);
    next = match + 1;
    return same ? new Splice(index, skipped, false) : new Splice(index, skipped + 1, true);
  }

  /**
   * Same as {@link #add}, for a container that only shows the last element that was added, see {@link Jt#empty()}.
   */
  Splice addAlone(final @Nonnull JtComponent<?> component, final boolean refresh) {
    final int shown = current.size() + previous.size() - next;
    final boolean same = !refresh
                         && current.isEmpty()
                         && shown == 1
                         && previous.get(next).contentEquals(component);
    next = previous.size();
    current.clear();
    current.add(component);
    return same ? new Splice(0, 0, false) : new Splice(0, shown, true);
  }

  /**
   * To call at the end of the run. The elements that were not reached are not in the app anymore.
   */
  Splice finish() {
    final Splice splice = new Splice(current.size(), previous.size() - next, false);
    // not necessary anymore - do not keep the elements of old runs in memory
    previous = List.of();
    previousPositions.clear();
    next = 0;
    return splice;
  }

  /**
   * The elements of this run, in the order of the page.
   */
  List<JtComponent<?>> current() {
    return Collections.unmodifiableList(current);
  }

  private int findSameKey(final @Nonnull JtComponent<?> component) {
    final Deque<Integer> positions = previousPositions.get(key(component));
    if (positions == null) {
      return -1;
    }
    // the elements before next were already used or removed
    while (!positions.isEmpty() && positions.getFirst() < next) {
      positions.removeFirst();
    }
    return positions.isEmpty() ? -1 : positions.getFirst();
  }

  private boolean canTakeThePlaceOfNext(final @Nonnull JtComponent<?> component) {
    if (next >= previous.size()) {
      return false;
    }
    final JtComponent<?> candidate = previous.get(next);
    return component.getUserKey() == null
           && candidate.getUserKey() == null
           && candidate.getClass().equals(component.getClass());
  }

  private static @Nonnull String key(final @Nonnull JtComponent<?> component) {
    final String internalKey = component.getInternalKey();
    if (component.getUserKey() == null) {
      return internalKey;
    }
    // With a key provided by the developer, the other parameters can change. They are in the hash, at the end of the
    // internal key. The page and the type of the component stay. See JtComponentBuilder#generateInternalKey.
    final int hashStart = internalKey.lastIndexOf('_');
    return hashStart == -1 ? internalKey : internalKey.substring(0, hashStart);
  }
}
